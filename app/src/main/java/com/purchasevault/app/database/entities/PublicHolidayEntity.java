package com.purchasevault.app.database.entities;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Room entity caching downloaded real-world public holidays and observances locally.
 */
@Entity(
        tableName = "public_holidays",
        indices = {@Index("storage_date"), @Index("source")}
)
public class PublicHolidayEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "title")
    public String title = "";

    @NonNull
    @ColumnInfo(name = "storage_date")
    public String storageDate = "";

    @NonNull
    @ColumnInfo(name = "category")
    public String category = "Public holiday";

    @NonNull
    @ColumnInfo(name = "region")
    public String region = "IN";

    @NonNull
    @ColumnInfo(name = "source")
    public String source = "";

    @ColumnInfo(name = "updated_at")
    public long updatedAt;
}
