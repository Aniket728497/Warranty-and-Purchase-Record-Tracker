package com.purchasevault.app.database.converters;

import androidx.annotation.Nullable;
import androidx.room.TypeConverter;

import java.util.Date;

/**
 * Room TypeConverters for timestamp persistence.
 */
public final class DateConverters {

    private DateConverters() {
    }

    @TypeConverter
    @Nullable
    public static Date fromTimestamp(@Nullable Long value) {
        return value == null ? null : new Date(value);
    }

    @TypeConverter
    @Nullable
    public static Long dateToTimestamp(@Nullable Date date) {
        return date == null ? null : date.getTime();
    }
}
