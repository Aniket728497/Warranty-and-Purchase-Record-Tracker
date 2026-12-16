package com.purchasevault.app.models;

import androidx.annotation.NonNull;

/**
 * Metadata and local storage reference for an imported receipt image or PDF.
 */
public class ImportedReceiptFile {

    private final String filePath;
    private final String displayName;
    private final String fileSizeFormatted;
    private final String fileTypeLabel;
    private final boolean pdf;

    public ImportedReceiptFile(
            @NonNull String filePath,
            @NonNull String displayName,
            @NonNull String fileSizeFormatted,
            @NonNull String fileTypeLabel,
            boolean pdf
    ) {
        this.filePath = filePath;
        this.displayName = displayName;
        this.fileSizeFormatted = fileSizeFormatted;
        this.fileTypeLabel = fileTypeLabel;
        this.pdf = pdf;
    }

    @NonNull
    public String getFilePath() {
        return filePath;
    }

    @NonNull
    public String getDisplayName() {
        return displayName;
    }

    @NonNull
    public String getFileSizeFormatted() {
        return fileSizeFormatted;
    }

    @NonNull
    public String getFileTypeLabel() {
        return fileTypeLabel;
    }

    public boolean isPdf() {
        return pdf;
    }
}
