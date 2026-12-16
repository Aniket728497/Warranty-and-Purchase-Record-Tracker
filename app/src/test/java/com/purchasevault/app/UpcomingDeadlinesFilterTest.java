package com.purchasevault.app;

import static org.junit.Assert.assertEquals;

import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

public class UpcomingDeadlinesFilterTest {

    @Test
    public void filterUpcomingDeadlines_enforcesStrict20DayWindowAndExcludesCompleted() {
        List<DeadlineEvent> all = Arrays.asList(
                new DeadlineEvent("p_yesterday", "Yesterday Item", DeadlineEvent.TYPE_RETURN, "14-12-2026", false, -1),
                new DeadlineEvent("p_today", "Today Item", DeadlineEvent.TYPE_RETURN, "15-12-2026", false, 0),
                new DeadlineEvent("p_5days", "5 Days Item", DeadlineEvent.TYPE_WARRANTY, "20-12-2026", false, 5),
                new DeadlineEvent("p_19days", "19 Days Item", DeadlineEvent.TYPE_RETURN, "03-01-2027", false, 19),
                new DeadlineEvent("p_20days", "20 Days Item", DeadlineEvent.TYPE_WARRANTY, "04-01-2027", false, 20),
                new DeadlineEvent("p_21days", "21 Days Item", DeadlineEvent.TYPE_WARRANTY, "05-01-2027", false, 21),
                new DeadlineEvent("p_45days", "45 Days Item", DeadlineEvent.TYPE_WARRANTY, "29-01-2027", false, 45),
                new DeadlineEvent("p_completed", "Completed Item", DeadlineEvent.TYPE_RETURN, "17-12-2026", true, 2)
        );

        List<DeadlineEvent> filtered = PurchaseRepository.filterUpcomingDeadlines(
                all, PurchaseRepository.UPCOMING_WINDOW_DAYS
        );

        assertEquals(4, filtered.size());
        assertEquals("p_today", filtered.get(0).getPurchaseId());
        assertEquals("p_5days", filtered.get(1).getPurchaseId());
        assertEquals("p_19days", filtered.get(2).getPurchaseId());
        assertEquals("p_20days", filtered.get(3).getPurchaseId());
    }

    @Test
    public void daysBetweenCalendarDates_isAccurateAcrossDstSpringForward() {
        TimeZone ny = TimeZone.getTimeZone("America/New_York");
        Calendar beforeDst = Calendar.getInstance(ny);
        beforeDst.set(2026, Calendar.MARCH, 7, 0, 0, 0);
        beforeDst.set(Calendar.MILLISECOND, 0);

        // March 8, 2026 is spring-forward (23-hour day in America/New_York)
        Calendar afterDst = Calendar.getInstance(ny);
        afterDst.set(2026, Calendar.MARCH, 9, 0, 0, 0);
        afterDst.set(Calendar.MILLISECOND, 0);

        assertEquals(2, DateCalcUtils.daysBetweenCalendarDates(beforeDst, afterDst));
    }
}
