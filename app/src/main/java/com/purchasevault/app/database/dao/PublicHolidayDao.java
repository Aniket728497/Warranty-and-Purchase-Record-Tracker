package com.purchasevault.app.database.dao;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Transaction;

import com.purchasevault.app.database.entities.PublicHolidayEntity;

import java.util.List;

/**
 * DAO for locally cached public holiday and observance records.
 */
@Dao
public interface PublicHolidayDao {

    @Query("SELECT * FROM public_holidays ORDER BY storage_date ASC, title ASC")
    LiveData<List<PublicHolidayEntity>> observeAll();

    @Query("SELECT * FROM public_holidays ORDER BY storage_date ASC, title ASC")
    List<PublicHolidayEntity> getAllSync();

    @Query("SELECT COUNT(*) FROM public_holidays")
    int getCount();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(@NonNull List<PublicHolidayEntity> holidays);

    @Query("DELETE FROM public_holidays WHERE source = :source")
    void deleteBySource(@NonNull String source);

    @Transaction
    default void replaceSourceHolidays(@NonNull String source, @NonNull List<PublicHolidayEntity> holidays) {
        deleteBySource(source);
        if (!holidays.isEmpty()) {
            insertAll(holidays);
        }
    }
}
