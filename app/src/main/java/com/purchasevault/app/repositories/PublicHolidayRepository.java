package com.purchasevault.app.repositories;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.purchasevault.app.database.PurchaseDatabase;
import com.purchasevault.app.database.dao.PublicHolidayDao;
import com.purchasevault.app.database.entities.PublicHolidayEntity;
import com.purchasevault.app.holidays.PublicHolidayClient;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Room-backed repository for locally cached real-world public holidays.
 * Failed or empty network refreshes never erase previously cached holidays.
 */
public class PublicHolidayRepository {

    private static volatile PublicHolidayRepository instance;

    private final PublicHolidayDao holidayDao;
    private final ExecutorService syncExecutor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean syncInFlight = new AtomicBoolean(false);

    private PublicHolidayRepository(@NonNull Context context) {
        this.holidayDao = PurchaseDatabase.getInstance(context.getApplicationContext()).publicHolidayDao();
    }

    @NonNull
    public static PublicHolidayRepository getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (PublicHolidayRepository.class) {
                if (instance == null) {
                    instance = new PublicHolidayRepository(context);
                }
            }
        }
        return instance;
    }

    @NonNull
    public LiveData<List<PublicHolidayEntity>> getHolidaysLiveData() {
        return holidayDao.observeAll();
    }

    /**
     * Triggers a background sync only if no cached holidays exist locally.
     * Avoids redundant network calls on every Calendar screen open.
     */
    public void triggerSyncIfCacheEmpty() {
        if (!syncInFlight.compareAndSet(false, true)) {
            return;
        }
        syncExecutor.execute(() -> {
            try {
                if (holidayDao.getCount() == 0) {
                    syncNowInternal();
                }
            } finally {
                syncInFlight.set(false);
            }
        });
    }

    /**
     * Synchronizes holidays synchronously (must be called off the main thread).
     * Returns true only when valid non-empty data was fetched and persisted.
     */
    public boolean syncNowBlocking() {
        if (!syncInFlight.compareAndSet(false, true)) {
            return true;
        }
        try {
            return syncNowInternal();
        } finally {
            syncInFlight.set(false);
        }
    }

    private boolean syncNowInternal() {
        try {
            List<PublicHolidayEntity> fetched = PublicHolidayClient.fetchIndiaHolidays();
            if (fetched.isEmpty()) {
                return false;
            }
            holidayDao.replaceSourceHolidays(PublicHolidayClient.SOURCE_ID, fetched);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
