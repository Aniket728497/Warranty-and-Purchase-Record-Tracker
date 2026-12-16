package com.purchasevault.app.models;

import androidx.annotation.NonNull;

/**
 * Result of an on-device OCR operation, retaining the complete extracted text
 * and source file path for the next purchase registration step.
 */
public class OcrResult {

    private final String extractedText;
    private final String sourceFilePath;

    public OcrResult(@NonNull String extractedText, @NonNull String sourceFilePath) {
        this.extractedText = extractedText;
        this.sourceFilePath = sourceFilePath;
    }

    @NonNull
    public String getExtractedText() {
        return extractedText;
    }

    @NonNull
    public String getSourceFilePath() {
        return sourceFilePath;
    }
}
