package com.purchasevault.app.utils;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.pdf.PdfRenderer;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.purchasevault.app.models.ImportedReceiptFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Helper for managing receipt images and PDFs in app-specific internal storage,
 * rendering PDF pages via PdfRenderer, and decoding orientation-corrected bitmaps.
 */
public final class ReceiptImageUtils {

    private static final String RECEIPTS_DIR = "receipts";
    private static final ExecutorService THUMBNAIL_EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private ReceiptImageUtils() {
    }

    /**
     * Decodes a receipt or PDF thumbnail off the main thread and safely binds it
     * to the target ImageView, guarding against view recycling and detachment.
     */
    public static void loadThumbnailAsync(
            @NonNull ImageView imageView,
            @Nullable String filePath,
            int maxDimension
    ) {
        imageView.setTag(filePath);
        if (filePath == null || filePath.isEmpty()) {
            return;
        }
        final WeakReference<ImageView> viewRef = new WeakReference<>(imageView);
        final boolean isPdf = filePath.toLowerCase(Locale.ROOT).endsWith(".pdf");

        THUMBNAIL_EXECUTOR.execute(() -> {
            Bitmap bitmap = decodeReceiptPreviewBitmap(filePath, isPdf, maxDimension, maxDimension);
            if (bitmap == null) {
                return;
            }
            MAIN_HANDLER.post(() -> {
                ImageView target = viewRef.get();
                if (target == null || !target.isAttachedToWindow()) {
                    bitmap.recycle();
                    return;
                }
                Object currentTag = target.getTag();
                if (!filePath.equals(currentTag)) {
                    bitmap.recycle();
                    return;
                }
                target.setImageTintList(null);
                target.setImageBitmap(bitmap);
            });
        });
    }

    @NonNull
    public static File createTempReceiptFile(@NonNull Context context) throws IOException {
        return createTempReceiptFile(context, "jpg");
    }

    @NonNull
    public static File createTempReceiptFile(@NonNull Context context, @NonNull String extension)
            throws IOException {
        File dir = new File(context.getFilesDir(), RECEIPTS_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Failed to create receipts directory");
        }
        return new File(dir, "receipt_" + System.currentTimeMillis() + "." + extension);
    }

    @Nullable
    public static File copyUriToInternalStorage(@NonNull Context context, @NonNull Uri sourceUri) {
        String mimeType = context.getContentResolver().getType(sourceUri);
        String ext = resolveExtension(mimeType);
        if (ext == null) {
            return null;
        }
        return copyUriToInternalStorage(context, sourceUri, ext);
    }

    @Nullable
    public static ImportedReceiptFile importUriToInternalStorage(
            @NonNull Context context,
            @NonNull Uri sourceUri
    ) {
        ContentResolver resolver = context.getContentResolver();
        String mimeType = resolver.getType(sourceUri);
        String ext = resolveExtension(mimeType);
        if (ext == null) {
            return null;
        }

        File copied = copyUriToInternalStorage(context, sourceUri, ext);
        if (copied == null) {
            return null;
        }

        String displayName = queryDisplayName(resolver, sourceUri, copied.getName());
        long sizeBytes = queryFileSize(resolver, sourceUri, copied.length());
        String formattedSize = formatFileSize(sizeBytes);
        boolean isPdf = "pdf".equals(ext);
        String typeLabel = resolveTypeLabel(ext);

        return new ImportedReceiptFile(
                copied.getAbsolutePath(),
                displayName,
                formattedSize,
                typeLabel,
                isPdf
        );
    }

    @Nullable
    private static File copyUriToInternalStorage(
            @NonNull Context context,
            @NonNull Uri sourceUri,
            @NonNull String extension
    ) {
        ContentResolver resolver = context.getContentResolver();
        try (InputStream inputStream = resolver.openInputStream(sourceUri)) {
            if (inputStream == null) {
                return null;
            }
            File destFile = createTempReceiptFile(context, extension);
            try (OutputStream outputStream = new FileOutputStream(destFile)) {
                byte[] buffer = new byte[8192];
                int bytesRead;
                while ((bytesRead = inputStream.read(buffer)) != -1) {
                    outputStream.write(buffer, 0, bytesRead);
                }
                outputStream.flush();
            }
            return destFile;
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    @Nullable
    public static Bitmap decodeReceiptPreviewBitmap(
            @NonNull String filePath,
            boolean isPdf,
            int maxWidth,
            int maxHeight
    ) {
        if (isPdf) {
            return renderPdfFirstPageToBitmap(new File(filePath), maxWidth, maxHeight);
        }
        return decodeSampledOrientedBitmap(filePath, maxWidth, maxHeight);
    }

    @Nullable
    public static Bitmap renderPdfFirstPageToBitmap(
            @NonNull File pdfFile,
            int maxWidth,
            int maxHeight
    ) {
        return renderPdfPageToBitmap(pdfFile, 0, maxWidth, maxHeight);
    }

    public static int getPdfPageCount(@NonNull File pdfFile) {
        if (!pdfFile.exists()) {
            return 0;
        }
        try (ParcelFileDescriptor pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(pfd)) {
            return Math.max(0, renderer.getPageCount());
        } catch (IOException | SecurityException | IllegalArgumentException e) {
            return 0;
        }
    }

    @Nullable
    public static Bitmap renderPdfPageToBitmap(
            @NonNull File pdfFile,
            int pageIndex,
            int maxWidth,
            int maxHeight
    ) {
        if (!pdfFile.exists() || pageIndex < 0) {
            return null;
        }
        ParcelFileDescriptor pfd = null;
        PdfRenderer renderer = null;
        PdfRenderer.Page page = null;
        try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY);
            renderer = new PdfRenderer(pfd);
            if (pageIndex >= renderer.getPageCount()) {
                return null;
            }
            page = renderer.openPage(pageIndex);

            int pageWidth = Math.max(1, page.getWidth());
            int pageHeight = Math.max(1, page.getHeight());
            float scale = Math.min(
                    (float) maxWidth / pageWidth,
                    (float) maxHeight / pageHeight
            );
            // Ensure crisp resolution for OCR while staying within memory bounds
            if (scale < 1.5f) {
                scale = Math.min(2.0f, Math.max(1.0f, scale));
            }
            int targetWidth = Math.max(1, Math.round(pageWidth * scale));
            int targetHeight = Math.max(1, Math.round(pageHeight * scale));

            Bitmap bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(Color.WHITE);
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            return bitmap;
        } catch (IOException | SecurityException | IllegalArgumentException e) {
            return null;
        } finally {
            if (page != null) {
                page.close();
            }
            if (renderer != null) {
                renderer.close();
            }
            if (pfd != null) {
                try {
                    pfd.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    @Nullable
    public static Bitmap decodeSampledOrientedBitmap(
            @NonNull String filePath,
            int maxWidth,
            int maxHeight
    ) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(filePath, bounds);

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
        decodeOptions.inSampleSize = calculateInSampleSize(bounds, maxWidth, maxHeight);
        Bitmap bitmap = BitmapFactory.decodeFile(filePath, decodeOptions);
        if (bitmap == null) {
            return null;
        }

        int rotationDegrees = readExifRotationDegrees(filePath);
        if (rotationDegrees == 0) {
            return bitmap;
        }

        Matrix matrix = new Matrix();
        matrix.postRotate(rotationDegrees);
        Bitmap rotated = Bitmap.createBitmap(
                bitmap,
                0,
                0,
                bitmap.getWidth(),
                bitmap.getHeight(),
                matrix,
                true
        );
        if (rotated != bitmap) {
            bitmap.recycle();
        }
        return rotated;
    }

    public static void deleteFileQuietly(@Nullable String filePath) {
        if (filePath == null || filePath.isEmpty()) {
            return;
        }
        File file = new File(filePath);
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    @Nullable
    private static String resolveExtension(@Nullable String mimeType) {
        if (mimeType == null) {
            return "jpg";
        }
        String lower = mimeType.toLowerCase(Locale.ROOT);
        if ("image/jpeg".equals(lower) || "image/jpg".equals(lower)) {
            return "jpg";
        }
        if ("image/png".equals(lower)) {
            return "png";
        }
        if ("application/pdf".equals(lower)) {
            return "pdf";
        }
        if (lower.startsWith("image/")) {
            return "jpg";
        }
        return null;
    }

    @NonNull
    private static String resolveTypeLabel(@NonNull String ext) {
        if ("pdf".equals(ext)) {
            return "PDF";
        }
        if ("png".equals(ext)) {
            return "PNG Image";
        }
        return "JPEG Image";
    }

    @NonNull
    private static String queryDisplayName(
            @NonNull ContentResolver resolver,
            @NonNull Uri uri,
            @NonNull String fallback
    ) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String name = cursor.getString(idx);
                    if (name != null && !name.trim().isEmpty()) {
                        return name;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallback;
    }

    private static long queryFileSize(
            @NonNull ContentResolver resolver,
            @NonNull Uri uri,
            long fallbackBytes
    ) {
        try (Cursor cursor = resolver.query(uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int idx = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (idx >= 0 && !cursor.isNull(idx)) {
                    long size = cursor.getLong(idx);
                    if (size > 0) {
                        return size;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return fallbackBytes;
    }

    @NonNull
    public static String formatFileSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.US, "%.0f KB", kb);
        }
        double mb = kb / 1024.0;
        return String.format(Locale.US, "%.1f MB", mb);
    }

    private static int calculateInSampleSize(
            @NonNull BitmapFactory.Options options,
            int reqWidth,
            int reqHeight
    ) {
        int height = options.outHeight;
        int width = options.outWidth;
        int inSampleSize = 1;

        if (height > reqHeight || width > reqWidth) {
            int halfHeight = height / 2;
            int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight
                    && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private static int readExifRotationDegrees(@NonNull String filePath) {
        try {
            ExifInterface exif = new ExifInterface(filePath);
            int orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
            );
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (IOException e) {
            return 0;
        }
    }
}
