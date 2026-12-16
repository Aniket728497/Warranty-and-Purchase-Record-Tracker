package com.purchasevault.app.holidays;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.purchasevault.app.database.entities.PublicHolidayEntity;
import com.purchasevault.app.utils.DateCalcUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java RFC 5545 iCalendar (.ics) parser for extracting public holidays
 * and observances from VEVENT blocks.
 */
public final class IcsHolidayParser {

    public static final String CATEGORY_PUBLIC_HOLIDAY = "Public holiday";
    public static final String CATEGORY_OBSERVANCE = "Observance";

    private IcsHolidayParser() {
    }

    @NonNull
    public static List<PublicHolidayEntity> parse(
            @Nullable String icsContent,
            @NonNull String region,
            @NonNull String source,
            long updatedAtMillis
    ) {
        if (icsContent == null || icsContent.trim().isEmpty()) {
            return new ArrayList<>();
        }

        List<String> lines = unfoldLines(icsContent);
        Map<String, PublicHolidayEntity> deduplicated = new LinkedHashMap<>();

        boolean inEvent = false;
        String uid = "";
        String summary = "";
        String dtStart = "";
        String description = "";

        for (String line : lines) {
            if ("BEGIN:VEVENT".equals(line)) {
                inEvent = true;
                uid = "";
                summary = "";
                dtStart = "";
                description = "";
            } else if ("END:VEVENT".equals(line)) {
                if (inEvent) {
                    PublicHolidayEntity entity = buildEntity(
                            uid, summary, dtStart, description, region, source, updatedAtMillis
                    );
                    if (entity != null) {
                        deduplicated.put(entity.id, entity);
                    }
                }
                inEvent = false;
            } else if (inEvent) {
                int colonIdx = line.indexOf(':');
                if (colonIdx <= 0) {
                    continue;
                }
                String keyPart = line.substring(0, colonIdx).toUpperCase(Locale.ROOT);
                String valuePart = line.substring(colonIdx + 1).trim();

                if ("UID".equals(keyPart) || keyPart.startsWith("UID;")) {
                    uid = valuePart;
                } else if ("SUMMARY".equals(keyPart) || keyPart.startsWith("SUMMARY;")) {
                    summary = unescapeText(valuePart);
                } else if ("DTSTART".equals(keyPart) || keyPart.startsWith("DTSTART;")) {
                    dtStart = valuePart;
                } else if ("DESCRIPTION".equals(keyPart) || keyPart.startsWith("DESCRIPTION;")) {
                    description = unescapeText(valuePart);
                }
            }
        }

        return new ArrayList<>(deduplicated.values());
    }

    @Nullable
    private static PublicHolidayEntity buildEntity(
            @NonNull String uid,
            @NonNull String summary,
            @NonNull String dtStart,
            @NonNull String description,
            @NonNull String region,
            @NonNull String source,
            long updatedAtMillis
    ) {
        if (summary.isEmpty()) {
            return null;
        }
        String storageDate = parseIcsDateToStorage(dtStart);
        if (storageDate == null) {
            return null;
        }

        String id = !uid.isEmpty()
                ? uid
                : (storageDate + "|" + summary.toLowerCase(Locale.ROOT));

        String category = description.toLowerCase(Locale.ROOT).startsWith("observance")
                ? CATEGORY_OBSERVANCE
                : CATEGORY_PUBLIC_HOLIDAY;

        PublicHolidayEntity entity = new PublicHolidayEntity();
        entity.id = id;
        entity.title = summary;
        entity.storageDate = storageDate;
        entity.category = category;
        entity.region = region;
        entity.source = source;
        entity.updatedAt = updatedAtMillis;
        return entity;
    }

    @Nullable
    static String parseIcsDateToStorage(@NonNull String dtStart) {
        String digitsOnly = dtStart.trim();
        if (digitsOnly.length() < 8) {
            return null;
        }
        String yyyymmdd = digitsOnly.substring(0, 8);
        for (int i = 0; i < 8; i++) {
            if (!Character.isDigit(yyyymmdd.charAt(i))) {
                return null;
            }
        }
        try {
            int year = Integer.parseInt(yyyymmdd.substring(0, 4));
            int month = Integer.parseInt(yyyymmdd.substring(4, 6));
            int day = Integer.parseInt(yyyymmdd.substring(6, 8));
            if (month < 1 || month > 12 || day < 1 || day > 31) {
                return null;
            }
            return DateCalcUtils.formatStorageDate(year, month - 1, day);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @NonNull
    private static List<String> unfoldLines(@NonNull String raw) {
        String normalized = raw.replace("\r\n", "\n").replace("\r", "\n");
        String[] rawLines = normalized.split("\n");
        List<String> unfolded = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            if ((line.startsWith(" ") || line.startsWith("\t")) && !unfolded.isEmpty()) {
                int lastIdx = unfolded.size() - 1;
                unfolded.set(lastIdx, unfolded.get(lastIdx) + line.substring(1));
            } else {
                unfolded.add(line);
            }
        }
        return unfolded;
    }

    @NonNull
    private static String unescapeText(@NonNull String text) {
        return text.replace("\\,", ",")
                .replace("\\;", ";")
                .replace("\\n", "\n")
                .replace("\\\\", "\\")
                .trim();
    }
}
