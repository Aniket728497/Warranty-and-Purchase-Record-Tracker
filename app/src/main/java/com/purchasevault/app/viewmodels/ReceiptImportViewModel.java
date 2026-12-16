package com.purchasevault.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.purchasevault.app.models.ImportedReceiptFile;
import com.purchasevault.app.models.OcrResult;
import com.purchasevault.app.scanner.OcrProcessor;
import com.purchasevault.app.utils.ReceiptImageUtils;

/**
 * ViewModel for {@link com.purchasevault.app.activities.ReceiptImportActivity} that preserves
 * the selected receipt file, OCR state, and in-flight OCR execution across configuration changes.
 */
public class ReceiptImportViewModel extends ViewModel {

    public static final int STATE_FILE_PREVIEW = 0;
    public static final int STATE_OCR_READING = 1;
    public static final int STATE_OCR_SUCCESS = 2;
    public static final int STATE_OCR_ERROR = 3;

    private final OcrProcessor ocrProcessor = new OcrProcessor();
    private final MutableLiveData<Integer> stateLiveData = new MutableLiveData<>(STATE_FILE_PREVIEW);
    private final MutableLiveData<ImportedReceiptFile> fileLiveData = new MutableLiveData<>();

    @Nullable
    private OcrResult lastOcrResult;
    private boolean completedWithResult = false;

    public LiveData<Integer> getStateLiveData() {
        return stateLiveData;
    }

    public LiveData<ImportedReceiptFile> getFileLiveData() {
        return fileLiveData;
    }

    public int getCurrentState() {
        Integer state = stateLiveData.getValue();
        return state != null ? state : STATE_FILE_PREVIEW;
    }

    @Nullable
    public ImportedReceiptFile getCurrentFile() {
        return fileLiveData.getValue();
    }

    public boolean hasFile() {
        return fileLiveData.getValue() != null;
    }

    @Nullable
    public OcrResult getLastOcrResult() {
        return lastOcrResult;
    }

    public void setCurrentFile(@NonNull ImportedReceiptFile newFile) {
        ImportedReceiptFile previous = fileLiveData.getValue();
        if (previous != null && !previous.getFilePath().equals(newFile.getFilePath())) {
            ReceiptImageUtils.deleteFileQuietly(previous.getFilePath());
        }
        lastOcrResult = null;
        fileLiveData.setValue(newFile);
        stateLiveData.setValue(STATE_FILE_PREVIEW);
    }

    public void setState(int state) {
        stateLiveData.setValue(state);
    }

    public void startOcrProcessing() {
        ImportedReceiptFile file = fileLiveData.getValue();
        if (file == null || ocrProcessor.isProcessing()) {
            return;
        }
        lastOcrResult = null;
        stateLiveData.setValue(STATE_OCR_READING);

        ocrProcessor.processReceiptFile(
                file.getFilePath(),
                file.isPdf(),
                new OcrProcessor.OcrCallback() {
                    @Override
                    public void onSuccess(@NonNull OcrResult result) {
                        lastOcrResult = result;
                        stateLiveData.setValue(STATE_OCR_SUCCESS);
                    }

                    @Override
                    public void onError(@NonNull String reason) {
                        stateLiveData.setValue(STATE_OCR_ERROR);
                    }
                }
        );
    }

    public void cancelOcr() {
        ocrProcessor.cancelPending();
        stateLiveData.setValue(STATE_FILE_PREVIEW);
    }

    public void markCompletedWithResult() {
        this.completedWithResult = true;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        ocrProcessor.release();
        ImportedReceiptFile file = fileLiveData.getValue();
        if (!completedWithResult && file != null) {
            ReceiptImageUtils.deleteFileQuietly(file.getFilePath());
        }
    }
}
