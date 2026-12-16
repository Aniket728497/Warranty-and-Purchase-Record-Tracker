package com.purchasevault.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.notifications.DeadlineReminderWorker;

import org.junit.Test;

public class DeadlineReminderKeyTest {

    @Test
    public void reminderKey_changesWhenDateOrThresholdChanges() {
        String key1 = DeadlineReminderWorker.buildReminderKey("p1", DeadlineEvent.TYPE_RETURN, "17-12-2026", 3);
        String key2 = DeadlineReminderWorker.buildReminderKey("p1", DeadlineEvent.TYPE_RETURN, "17-12-2026", 3);
        String keyChangedDate = DeadlineReminderWorker.buildReminderKey("p1", DeadlineEvent.TYPE_RETURN, "20-12-2026", 3);
        String keyChangedThreshold = DeadlineReminderWorker.buildReminderKey("p1", DeadlineEvent.TYPE_RETURN, "17-12-2026", 7);

        assertEquals(key1, key2);
        assertNotEquals(key1, keyChangedDate);
        assertNotEquals(key1, keyChangedThreshold);
    }

    @Test
    public void notificationId_isDeterministicAndDistinctPerType() {
        int idWarranty = DeadlineReminderWorker.computeNotificationId("p1", DeadlineEvent.TYPE_WARRANTY);
        int idReturn = DeadlineReminderWorker.computeNotificationId("p1", DeadlineEvent.TYPE_RETURN);
        assertEquals(idWarranty, DeadlineReminderWorker.computeNotificationId("p1", DeadlineEvent.TYPE_WARRANTY));
        assertNotEquals(idWarranty, idReturn);
    }
}
