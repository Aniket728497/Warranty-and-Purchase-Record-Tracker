package com.purchasevault.app.holidays;

import androidx.annotation.NonNull;

import com.purchasevault.app.database.entities.PublicHolidayEntity;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Lightweight HTTPS client for downloading public Indian holiday iCalendar (.ics) data.
 * Transmits no user, device, or purchase data.
 */
public final class PublicHolidayClient {

    public static final String INDIA_ICS_URL =
            "https://calendar.google.com/calendar/ical/en.indian%23holiday%40group.v.calendar.google.com/public/basic.ics";
    public static final String SOURCE_ID = "google_calendar_in_ics";
    public static final String REGION_INDIA = "IN";

    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int READ_TIMEOUT_MS = 15_000;

    private PublicHolidayClient() {
    }

    @NonNull
    public static List<PublicHolidayEntity> fetchIndiaHolidays() throws IOException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(INDIA_ICS_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept", "text/calendar, text/plain");

            int status = conn.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Holiday feed returned HTTP " + status);
            }

            String body;
            try (InputStream in = conn.getInputStream();
                 ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    out.write(buffer, 0, read);
                }
                body = new String(out.toByteArray(), StandardCharsets.UTF_8);
            }

            return IcsHolidayParser.parse(
                    body,
                    REGION_INDIA,
                    SOURCE_ID,
                    System.currentTimeMillis()
            );
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
