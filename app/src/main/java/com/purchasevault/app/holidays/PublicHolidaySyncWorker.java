package com.purchasevault.app.holidays;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.purchasevault.app.repositories.PublicHolidayRepository;

/**
 * Periodic WorkManager worker that refreshes the local public holiday cache.
 */
public class PublicHolidaySyncWorker extends Worker {

    public PublicHolidaySyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        boolean ok = PublicHolidayRepository.getInstance(getApplicationContext()).syncNowBlocking();
        if (ok) {
            return Result.success();
        }
        // Bound retries to avoid battery-draining retry loops when provider is down
        return getRunAttemptCount() < 2 ? Result.retry() : Result.failure();
    }
}
