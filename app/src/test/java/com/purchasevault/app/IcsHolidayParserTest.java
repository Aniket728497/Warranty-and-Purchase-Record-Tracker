package com.purchasevault.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.purchasevault.app.database.entities.PublicHolidayEntity;
import com.purchasevault.app.holidays.IcsHolidayParser;

import org.junit.Test;

import java.util.List;

public class IcsHolidayParserTest {

    @Test
    public void parse_extractsPublicHolidaysObservancesAndDeduplicates() {
        String ics = "BEGIN:VCALENDAR\r\n"
                + "VERSION:2.0\r\n"
                + "BEGIN:VEVENT\r\n"
                + "DTSTART;VALUE=DATE:20260126\r\n"
                + "UID:in-2026-republic\r\n"
                + "DESCRIPTION:Public holiday\r\n"
                + "SUMMARY:Republic Day\r\n"
                + "END:VEVENT\r\n"
                + "BEGIN:VEVENT\r\n"
                + "DTSTART;VALUE=DATE:20260126\r\n"
                + "UID:in-2026-republic\r\n"
                + "DESCRIPTION:Public holiday\r\n"
                + "SUMMARY:Republic Day\r\n"
                + "END:VEVENT\r\n"
                + "BEGIN:VEVENT\r\n"
                + "DTSTART;VALUE=DATE:20260114\r\n"
                + "UID:in-2026-makar\r\n"
                + "DESCRIPTION:Observance\\nTo hide observances\\, go to Google Calendar Setting\r\n"
                + " s > Holidays in India\r\n"
                + "SUMMARY:Makar Sankranti\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR\r\n";

        List<PublicHolidayEntity> result = IcsHolidayParser.parse(ics, "IN", "test_src", 12345L);
        assertEquals(2, result.size());

        PublicHolidayEntity republic = result.get(0);
        assertEquals("in-2026-republic", republic.id);
        assertEquals("Republic Day", republic.title);
        assertEquals("26-01-2026", republic.storageDate);
        assertEquals(IcsHolidayParser.CATEGORY_PUBLIC_HOLIDAY, republic.category);
        assertEquals("IN", republic.region);
        assertEquals("test_src", republic.source);
        assertEquals(12345L, republic.updatedAt);

        PublicHolidayEntity makar = result.get(1);
        assertEquals("Makar Sankranti", makar.title);
        assertEquals("14-01-2026", makar.storageDate);
        assertEquals(IcsHolidayParser.CATEGORY_OBSERVANCE, makar.category);
    }

    @Test
    public void parse_handlesEmptyOrInvalidInputGracefully() {
        assertTrue(IcsHolidayParser.parse(null, "IN", "src", 0L).isEmpty());
        assertTrue(IcsHolidayParser.parse("", "IN", "src", 0L).isEmpty());
        assertTrue(IcsHolidayParser.parse("NOT AN ICS FILE", "IN", "src", 0L).isEmpty());
    }
}
