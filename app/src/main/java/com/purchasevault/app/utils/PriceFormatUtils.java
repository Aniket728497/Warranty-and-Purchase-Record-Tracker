package com.purchasevault.app.utils;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Formats currency amounts in Indian Rupees (INR) using the Indian place value
 * system (e.g. ₹23,000, ₹1,09,990, ₹10,00,000.50).
 */
public final class PriceFormatUtils {

    public static final String INR_SYMBOL = "\u20B9";

    private PriceFormatUtils() {
    }

    /**
     * Formats a raw numeric or currency string into INR with Indian place value commas.
     * Returns an empty string if the input contains no digits.
     */
    @NonNull
    public static String formatInr(@Nullable String rawInput) {
        if (rawInput == null) {
            return "";
        }
        String sanitized = sanitizeNumericInput(rawInput);
        if (sanitized.isEmpty()) {
            return "";
        }

        int dotIndex = sanitized.indexOf('.');
        String intPart = dotIndex >= 0 ? sanitized.substring(0, dotIndex) : sanitized;
        String decPart = dotIndex >= 0 ? sanitized.substring(dotIndex) : "";

        if (intPart.isEmpty()) {
            intPart = "0";
        }
        // Strip unnecessary leading zeros while keeping single "0"
        int nonZero = 0;
        while (nonZero < intPart.length() - 1 && intPart.charAt(nonZero) == '0') {
            nonZero++;
        }
        intPart = intPart.substring(nonZero);

        String groupedInt = formatIndianInteger(intPart);
        return INR_SYMBOL + groupedInt + decPart;
    }

    /**
     * Attaches a TextWatcher to {@code editText} that automatically formats entered
     * digits into INR with Indian place value commas as the user types.
     */
    public static void attachInrFormatter(@NonNull EditText editText) {
        editText.addTextChangedListener(new TextWatcher() {
            private boolean isFormatting = false;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (isFormatting) {
                    return;
                }
                isFormatting = true;
                try {
                    String current = s.toString();
                    if (current.isEmpty()) {
                        return;
                    }
                    String sanitized = sanitizeNumericInput(current);
                    if (sanitized.isEmpty()) {
                        s.replace(0, s.length(), "");
                        return;
                    }

                    int selection = editText.getSelectionEnd();
                    int charsFromRight = Math.max(0, current.length() - Math.max(0, selection));

                    boolean trailingDot = sanitized.endsWith(".");
                    String formatted;
                    if (trailingDot) {
                        String withoutDot = sanitized.substring(0, sanitized.length() - 1);
                        formatted = formatInr(withoutDot) + ".";
                    } else {
                        formatted = formatInr(sanitized);
                    }

                    if (!formatted.equals(current)) {
                        s.replace(0, s.length(), formatted);
                        int newCursor = Math.max(1, formatted.length() - charsFromRight);
                        if (newCursor > formatted.length()) {
                            newCursor = formatted.length();
                        }
                        editText.setSelection(newCursor);
                    }
                } finally {
                    isFormatting = false;
                }
            }
        });
    }

    @NonNull
    static String sanitizeNumericInput(@NonNull String input) {
        String stripped = input.replaceAll("(?i)(rs\\.?|inr|\\u20B9)", "");
        StringBuilder sb = new StringBuilder();
        boolean seenDot = false;
        int decimalDigits = 0;
        for (int i = 0; i < stripped.length(); i++) {
            char c = stripped.charAt(i);
            if (c >= '0' && c <= '9') {
                if (seenDot) {
                    if (decimalDigits < 2) {
                        sb.append(c);
                        decimalDigits++;
                    }
                } else {
                    sb.append(c);
                }
            } else if (c == '.' && !seenDot) {
                seenDot = true;
                sb.append('.');
            }
        }
        return sb.toString();
    }

    @NonNull
    private static String formatIndianInteger(@NonNull String digits) {
        int len = digits.length();
        if (len <= 3) {
            return digits;
        }
        String lastThree = digits.substring(len - 3);
        String remaining = digits.substring(0, len - 3);

        StringBuilder prefix = new StringBuilder();
        int remLen = remaining.length();
        for (int i = 0; i < remLen; i++) {
            if (i > 0 && (remLen - i) % 2 == 0) {
                prefix.append(',');
            }
            prefix.append(remaining.charAt(i));
        }
        return prefix.append(',').append(lastThree).toString();
    }
}
