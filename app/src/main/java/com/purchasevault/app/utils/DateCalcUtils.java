package com.purchasevault.app.utils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Date formatting and deadline calculation helpers using consistent dd-MM-yyyy storage
 * and human-readable display formatting.
 */
public final class DateCalcUtils {

    private static final String PATTERN_STORAGE = "dd-MM-yyyy";
    private static final String PATTERN_DISPLAY = "MMM d, yyyy";

    private DateCalcUtils() {
    }

    @NonNull
    public static String formatStorageDate(int year, int monthZeroBased, int dayOfMonth) {
        Calendar cal = Calendar.getInstance();
        cal.set(year, monthZeroBased, dayOfMonth, 0, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return new SimpleDateFormat(PATTERN_STORAGE, Locale.US).format(cal.getTime());
    }

    @NonNull
    public static String todayStorageDate() {
        return new SimpleDateFormat(PATTERN_STORAGE, Locale.US).format(new Date());
    }

    @Nullable
    public static Calendar parseStorageDate(@Nullable String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        SimpleDateFormat sdf = new SimpleDateFormat(PATTERN_STORAGE, Locale.US);
        sdf.setLenient(false);
        try {
            Date date = sdf.parse(dateStr.trim());
            if (date == null) {
                return null;
            }
            Calendar cal = Calendar.getInstance();
            cal.setTime(date);
            return cal;
        } catch (ParseException e) {
            return null;
        }
    }

    @NonNull
    public static String formatForDisplay(@Nullable String storageDate) {
        Calendar cal = parseStorageDate(storageDate);
        if (cal == null) {
            return storageDate != null ? storageDate : "";
        }
        return new SimpleDateFormat(PATTERN_DISPLAY, Locale.US).format(cal.getTime());
    }

    /**
     * Computes exact calendar-day difference ({@code toCal - fromCal}) using UTC
     * midnight normalization so DST and timezone transitions never cause off-by-one drift.
     */
    public static int daysBetweenCalendarDates(@NonNull Calendar fromCal, @NonNull Calendar toCal) {
        long fromUtc = toUtcMidnightMillis(fromCal);
        long toUtc = toUtcMidnightMillis(toCal);
        return (int) ((toUtc - fromUtc) / 86_400_000L);
    }

    public static int daysBetweenCalendarDates(@NonNull Calendar fromCal, @Nullable String targetStorageDate) {
        Calendar target = parseStorageDate(targetStorageDate);
        if (target == null) {
            return Integer.MAX_VALUE;
        }
        return daysBetweenCalendarDates(fromCal, target);
    }

    private static long toUtcMidnightMillis(@NonNull Calendar cal) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH), 0, 0, 0);
        utc.set(Calendar.MILLISECOND, 0);
        return utc.getTimeInMillis();
    }

    @NonNull
    public static String addMonths(@NonNull String startDateStr, int months) {
        Calendar cal = parseStorageDate(startDateStr);
        if (cal == null) {
            return "";
        }
        cal.add(Calendar.MONTH, months);
        return new SimpleDateFormat(PATTERN_STORAGE, Locale.US).format(cal.getTime());
    }

    @NonNull
    public static String addDays(@NonNull String startDateStr, int days) {
        Calendar cal = parseStorageDate(startDateStr);
        if (cal == null) {
            return "";
        }
        cal.add(Calendar.DAY_OF_YEAR, days);
        return new SimpleDateFormat(PATTERN_STORAGE, Locale.US).format(cal.getTime());
    }

    public static int parseWarrantyMonths(@NonNull String durationLabel) {
        String lower = durationLabel.toLowerCase(Locale.ROOT);
        if (lower.contains("6 month")) {
            return 6;
        }
        if (lower.contains("24 month") || lower.contains("2 year")) {
            return 24;
        }
        if (lower.contains("36 month") || lower.contains("3 year")) {
            return 36;
        }
        if (lower.contains("3 month")) {
            return 3;
        }
        return 12;
    }

    public static int parseReturnDays(@NonNull String periodLabel) {
        String lower = periodLabel.toLowerCase(Locale.ROOT);
        if (lower.contains("7 day")) {
            return 7;
        }
        if (lower.contains("14 day")) {
            return 14;
        }
        if (lower.contains("15 day")) {
            return 15;
        }
        if (lower.contains("60 day")) {
            return 60;
        }
        if (lower.contains("90 day")) {
            return 90;
        }
        return 30;
    }
}
