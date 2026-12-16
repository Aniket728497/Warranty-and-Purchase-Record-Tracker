package com.purchasevault.app.scanner;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.purchasevault.app.models.PurchaseDraft;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight Java receipt text parser that extracts candidate purchase fields
 * from raw OCR text without inventing missing information.
 */
public final class ReceiptParser {

    private static final Pattern PRICE_PATTERN = Pattern.compile(
            "(?:₹|Rs\\.?|INR|\\$)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern DATE_PATTERN = Pattern.compile(
            "\\b(\\d{2}[-/]\\d{2}[-/]\\d{4})\\b"
    );

    private static final Pattern INVOICE_PATTERN = Pattern.compile(
            "(?:invoice|inv|order|bill|receipt)\\s*(?:no\\.?|#|id)?\\s*[:\\-]?\\s*([A-Z0-9\\-]{4,})",
            Pattern.CASE_INSENSITIVE
    );

    private ReceiptParser() {
    }

    public static void populateFromOcrText(@NonNull PurchaseDraft draft, @Nullable String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return;
        }

        String[] lines = rawText.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && draft.getSeller().isEmpty() && trimmed.length() >= 3) {
                // First non-empty line on receipts is commonly the store/seller name
                if (!trimmed.matches(".*\\d{4,}.*")) {
                    draft.setSeller(trimmed);
                    break;
                }
            }
        }

        Matcher priceMatcher = PRICE_PATTERN.matcher(rawText);
        String lastPrice = null;
        while (priceMatcher.find()) {
            lastPrice = priceMatcher.group(0);
        }
        if (lastPrice != null && draft.getPurchasePrice().isEmpty()) {
            draft.setPurchasePrice(lastPrice.trim());
        }

        Matcher dateMatcher = DATE_PATTERN.matcher(rawText);
        if (dateMatcher.find() && draft.getPurchaseDate().isEmpty()) {
            String matchedDate = dateMatcher.group(1);
            if (matchedDate != null) {
                draft.setPurchaseDate(matchedDate.replace('/', '-'));
            }
        }

        Matcher invoiceMatcher = INVOICE_PATTERN.matcher(rawText);
        if (invoiceMatcher.find() && draft.getInvoiceNumber().isEmpty()) {
            String matchedInvoice = invoiceMatcher.group(1);
            if (matchedInvoice != null) {
                draft.setInvoiceNumber(matchedInvoice.trim());
            }
        }
    }
}
