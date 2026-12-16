package com.purchasevault.app.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;

import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.purchasevault.app.database.converters.DateConverters;
import com.purchasevault.app.database.dao.PublicHolidayDao;
import com.purchasevault.app.database.dao.PurchaseDao;
import com.purchasevault.app.database.entities.PublicHolidayEntity;
import com.purchasevault.app.database.entities.PurchaseEntity;

/**
 * Room database for PurchaseVault local structured persistence.
 */
@Database(
        entities = {PurchaseEntity.class, PublicHolidayEntity.class},
        version = 3,
        exportSchema = false
)
@TypeConverters({DateConverters.class})
public abstract class PurchaseDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "purchasevault.db";
    private static volatile PurchaseDatabase instance;

    private static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `public_holidays` ("
                    + "`id` TEXT NOT NULL, "
                    + "`title` TEXT NOT NULL, "
                    + "`storage_date` TEXT NOT NULL, "
                    + "`category` TEXT NOT NULL, "
                    + "`region` TEXT NOT NULL, "
                    + "`source` TEXT NOT NULL, "
                    + "`updated_at` INTEGER NOT NULL, "
                    + "PRIMARY KEY(`id`))");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_public_holidays_storage_date` "
                    + "ON `public_holidays` (`storage_date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_public_holidays_source` "
                    + "ON `public_holidays` (`source`)");
        }
    };

    private static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `purchases` ADD COLUMN `checklist_json` TEXT NOT NULL DEFAULT ''");
        }
    };

    @NonNull
    public abstract PurchaseDao purchaseDao();

    @NonNull
    public abstract PublicHolidayDao publicHolidayDao();

    @NonNull
    public static PurchaseDatabase getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (PurchaseDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    PurchaseDatabase.class,
                                    DATABASE_NAME
                            )
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                            .build();
                }
            }
        }
        return instance;
    }
}
