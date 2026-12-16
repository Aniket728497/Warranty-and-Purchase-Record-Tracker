package com.purchasevault.app.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.TaskStackBuilder;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.purchasevault.app.R;
import com.purchasevault.app.activities.MainActivity;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.preferences.AppPreferences;
import com.purchasevault.app.repositories.PurchaseRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Periodic WorkManager worker that checks active Room-backed return and warranty
 * deadlines against user preferences, deduplicating already-delivered reminders.
 */
public class DeadlineReminderWorker extends Worker {

    public static final String CHANNEL_ID = "purchasevault_deadlines";

    public DeadlineReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        AppPreferences prefs = new AppPreferences(context);
        if (!prefs.isNotificationsEnabled()) {
            return Result.success();
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return Result.success();
        }

        createNotificationChannel(context);

        try {
            int returnThreshold = prefs.getReturnReminderDays();
            int warrantyThreshold = prefs.getWarrantyReminderDays();
            List<DeadlineEvent> upcoming = PurchaseRepository.getInstance(context).getUpcomingDeadlines();

            Set<String> validActiveKeys = new HashSet<>();

            for (DeadlineEvent event : upcoming) {
                int daysLeft = event.getDaysRemaining();
                boolean isReturn = event.getEventType() == DeadlineEvent.TYPE_RETURN;
                int threshold = isReturn ? returnThreshold : warrantyThreshold;

                if (daysLeft >= 0 && daysLeft <= threshold) {
                    String reminderKey = buildReminderKey(
                            event.getPurchaseId(),
                            event.getEventType(),
                            event.getStorageDate(),
                            threshold
                    );
                    validActiveKeys.add(reminderKey);

                    if (!prefs.isReminderDelivered(reminderKey)) {
                        postDeadlineNotification(context, event);
                        prefs.markReminderDelivered(reminderKey);
                    }
                }
            }

            prefs.pruneDeliveredReminders(validActiveKeys);
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }

    @NonNull
    public static String buildReminderKey(
            @NonNull String purchaseId,
            int eventType,
            @NonNull String storageDate,
            int thresholdDays
    ) {
        return purchaseId + "|" + eventType + "|" + storageDate + "|" + thresholdDays;
    }

    public static int computeNotificationId(@NonNull String purchaseId, int eventType) {
        return 1000 + Math.abs((purchaseId + "|" + eventType).hashCode() % 100000);
    }

    private void postDeadlineNotification(
            @NonNull Context context,
            @NonNull DeadlineEvent event
    ) {
        int notificationId = computeNotificationId(event.getPurchaseId(), event.getEventType());

        Intent detailIntent = PurchaseFlowActivity.createViewIntent(context, event.getPurchaseId());

        TaskStackBuilder stackBuilder = TaskStackBuilder.create(context);
        stackBuilder.addNextIntent(new Intent(context, MainActivity.class));
        stackBuilder.addNextIntent(detailIntent);

        PendingIntent pendingIntent = stackBuilder.getPendingIntent(
                notificationId,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        boolean isReturn = event.getEventType() == DeadlineEvent.TYPE_RETURN;
        String title = isReturn ? "Return deadline approaching" : "Warranty expiring soon";
        int daysLeft = event.getDaysRemaining();
        String timeText;
        if (daysLeft == 0) {
            timeText = "Due today";
        } else if (daysLeft == 1) {
            timeText = "1 day left";
        } else {
            timeText = daysLeft + " days left";
        }
        String body = event.getProductName() + " \u00b7 " + timeText;

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notifications)
                .setColor(ContextCompat.getColor(context, R.color.pv_dark_primary))
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        NotificationManagerCompat.from(context).notify(notificationId, builder.build());
    }

    public static void createNotificationChannel(@NonNull Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Purchase Deadlines",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            channel.setDescription("Local reminders for upcoming return deadlines and warranty expirations.");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}
