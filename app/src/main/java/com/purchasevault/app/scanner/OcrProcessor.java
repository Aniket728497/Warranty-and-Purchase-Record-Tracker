package com.purchasevault.app.scanner;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.purchasevault.app.models.OcrResult;
import com.purchasevault.app.utils.ReceiptImageUtils;

import java.io.File;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Reusable on-device OCR processor powered by Google ML Kit Text Recognition
 * (bundled Latin model). Shared across both file-import and camera workflows.
 */
public class OcrProcessor {

    public interface OcrCallback {
        void onSuccess(@NonNull OcrResult result);
        void onError(@NonNull String reason);
    }

    private static final int OCR_MAX_DIMENSION = 2048;
    private static final int MAX_PDF_PAGES = 10;

    private final TextRecognizer textRecognizer;
    private final ExecutorService backgroundExecutor;
    private final Handler mainHandler;
    private final AtomicBoolean isProcessing = new AtomicBoolean(false);
    private final AtomicInteger requestGeneration = new AtomicInteger(0);

    public OcrProcessor() {
        this.textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        this.backgroundExecutor = Executors.newSingleThreadExecutor();
        this.mainHandler = new Handler(Looper.getMainLooper());
    }

    public boolean isProcessing() {
        return isProcessing.get();
    }

    public void processReceiptFile(
            @NonNull String filePath,
            boolean isPdf,
            @NonNull OcrCallback callback
    ) {
        if (!isProcessing.compareAndSet(false, true)) {
            return;
        }
        final int requestId = requestGeneration.incrementAndGet();

        backgroundExecutor.execute(() -> {
            if (isCancelled(requestId)) {
                return;
            }

            if (isPdf) {
                processMultiPagePdf(filePath, requestId, callback);
                return;
            }

            Bitmap bitmap = ReceiptImageUtils.decodeReceiptPreviewBitmap(
                    filePath,
                    false,
                    OCR_MAX_DIMENSION,
                    OCR_MAX_DIMENSION
            );

            if (bitmap == null) {
                isProcessing.set(false);
                if (!isCancelled(requestId)) {
                    mainHandler.post(() -> callback.onError("Unable to decode receipt file."));
                }
                return;
            }

            InputImage inputImage = InputImage.fromBitmap(bitmap, 0);
            textRecognizer.process(inputImage)
                    .addOnSuccessListener(visionText -> {
                        bitmap.recycle();
                        isProcessing.set(false);
                        if (isCancelled(requestId)) {
                            return;
                        }
                        String extracted = visionText != null ? visionText.getText() : "";
                        if (extracted == null || extracted.trim().isEmpty()) {
                            mainHandler.post(() -> callback.onError("No readable text found."));
                        } else {
                            OcrResult result = new OcrResult(extracted.trim(), filePath);
                            mainHandler.post(() -> callback.onSuccess(result));
                        }
                    })
                    .addOnFailureListener(e -> {
                        bitmap.recycle();
                        isProcessing.set(false);
                        if (!isCancelled(requestId)) {
                            String msg = e.getMessage() != null ? e.getMessage() : "OCR failed.";
                            mainHandler.post(() -> callback.onError(msg));
                        }
                    });
        });
    }

    private void processMultiPagePdf(
            @NonNull String filePath,
            int requestId,
            @NonNull OcrCallback callback
    ) {
        File pdfFile = new File(filePath);
        int pageCount = ReceiptImageUtils.getPdfPageCount(pdfFile);
        if (pageCount <= 0) {
            isProcessing.set(false);
            if (!isCancelled(requestId)) {
                mainHandler.post(() -> callback.onError("Unable to open PDF receipt."));
            }
            return;
        }

        int pagesToScan = Math.min(pageCount, MAX_PDF_PAGES);
        StringBuilder combinedText = new StringBuilder();
        boolean decodedAnyPage = false;

        for (int pageIndex = 0; pageIndex < pagesToScan; pageIndex++) {
            if (isCancelled(requestId)) {
                isProcessing.set(false);
                return;
            }
            Bitmap pageBitmap = ReceiptImageUtils.renderPdfPageToBitmap(
                    pdfFile, pageIndex, OCR_MAX_DIMENSION, OCR_MAX_DIMENSION
            );
            if (pageBitmap == null) {
                continue;
            }
            decodedAnyPage = true;
            try {
                Text visionText = Tasks.await(
                        textRecognizer.process(InputImage.fromBitmap(pageBitmap, 0))
                );
                String pageText = visionText != null ? visionText.getText() : "";
                if (pageText != null && !pageText.trim().isEmpty()) {
                    if (combinedText.length() > 0) {
                        combinedText.append("\n\n");
                    }
                    combinedText.append(pageText.trim());
                }
            } catch (ExecutionException | InterruptedException e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                    isProcessing.set(false);
                    return;
                }
            } finally {
                pageBitmap.recycle();
            }
        }

        isProcessing.set(false);
        if (isCancelled(requestId)) {
            return;
        }
        if (!decodedAnyPage) {
            mainHandler.post(() -> callback.onError("Unable to decode receipt file."));
        } else if (combinedText.length() == 0) {
            mainHandler.post(() -> callback.onError("No readable text found."));
        } else {
            OcrResult result = new OcrResult(combinedText.toString(), filePath);
            mainHandler.post(() -> callback.onSuccess(result));
        }
    }

    public void cancelPending() {
        requestGeneration.incrementAndGet();
        isProcessing.set(false);
    }

    public void release() {
        cancelPending();
        backgroundExecutor.shutdownNow();
        textRecognizer.close();
    }

    private boolean isCancelled(int requestId) {
        return requestGeneration.get() != requestId;
    }
}
