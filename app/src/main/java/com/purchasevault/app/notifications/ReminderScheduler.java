package com.purchasevault.app.notifications;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.preferences.AppPreferences;

import java.util.concurrent.TimeUnit;

/**
 * Coordinates WorkManager scheduling and notification cleanup for local deadline reminders.
 */
public final class ReminderScheduler {

    private static final String WORK_NAME = "purchasevault_deadline_reminders";

    private ReminderScheduler() {
    }

    public static void syncSchedule(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        AppPreferences prefs = new AppPreferences(appContext);
        WorkManager workManager = WorkManager.getInstance(appContext);

        if (!prefs.isNotificationsEnabled()) {
            workManager.cancelUniqueWork(WORK_NAME);
            NotificationManagerCompat.from(appContext).cancelAll();
            return;
        }

        DeadlineReminderWorker.createNotificationChannel(appContext);
        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                DeadlineReminderWorker.class,
                1,
                TimeUnit.DAYS
        ).build();

        workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
        );
    }

    public static void cancelNotificationsForPurchase(
            @NonNull Context context,
            @NonNull String purchaseId
    ) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(context.getApplicationContext());
        manager.cancel(DeadlineReminderWorker.computeNotificationId(purchaseId, DeadlineEvent.TYPE_WARRANTY));
        manager.cancel(DeadlineReminderWorker.computeNotificationId(purchaseId, DeadlineEvent.TYPE_RETURN));
    }
}
