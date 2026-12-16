package com.purchasevault.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.purchasevault.app.utils.DateCalcUtils;

import org.junit.Test;

import java.util.Calendar;

public class DateCalcUtilsTest {

    @Test
    public void addMonths_handlesLeapYearAndMonthEnd() {
        assertEquals("28-02-2025", DateCalcUtils.addMonths("29-02-2024", 12));
        assertEquals("05-12-2027", DateCalcUtils.addMonths("05-12-2026", 12));
    }

    @Test
    public void addDays_calculatesReturnDeadlineAccurately() {
        assertEquals("04-01-2027", DateCalcUtils.addDays("05-12-2026", 30));
        assertEquals("17-12-2026", DateCalcUtils.addDays("03-12-2026", 14));
    }

    @Test
    public void parseStorageDate_rejectsInvalidDates() {
        assertNull(DateCalcUtils.parseStorageDate("31-02-2026"));
        assertNull(DateCalcUtils.parseStorageDate(""));
        assertNotNull(DateCalcUtils.parseStorageDate("14-12-2026"));
    }

    @Test
    public void parseDurations_mapsLabelsCorrectly() {
        assertEquals(12, DateCalcUtils.parseWarrantyMonths("12 months (1 year)"));
        assertEquals(24, DateCalcUtils.parseWarrantyMonths("24 months (2 years)"));
        assertEquals(6, DateCalcUtils.parseWarrantyMonths("6 months"));
        assertEquals(30, DateCalcUtils.parseReturnDays("30 days"));
        assertEquals(14, DateCalcUtils.parseReturnDays("14 days"));
    }

    @Test
    public void formatStorageDate_formatsZeroBasedMonthCorrectly() {
        assertEquals("14-12-2026", DateCalcUtils.formatStorageDate(2026, Calendar.DECEMBER, 14));
        assertEquals("Dec 14, 2026", DateCalcUtils.formatForDisplay("14-12-2026"));
    }
}
