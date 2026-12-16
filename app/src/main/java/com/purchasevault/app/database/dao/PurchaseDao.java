package com.purchasevault.app.database.dao;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.purchasevault.app.database.entities.PurchaseEntity;

import java.util.List;

/**
 * Room Data Access Object for purchase records.
 */
@Dao
public interface PurchaseDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    void insert(@NonNull PurchaseEntity purchase);

    @Update
    void update(@NonNull PurchaseEntity purchase);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(@NonNull PurchaseEntity purchase);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(@NonNull List<PurchaseEntity> purchases);

    @Delete
    void delete(@NonNull PurchaseEntity purchase);

    @Query("DELETE FROM purchases WHERE id = :id")
    int deleteById(@NonNull String id);

    @Query("DELETE FROM purchases")
    void deleteAll();

    @Query("SELECT * FROM purchases WHERE id = :id LIMIT 1")
    @Nullable
    PurchaseEntity getById(@NonNull String id);

    @Query("SELECT * FROM purchases ORDER BY updated_at DESC")
    @NonNull
    List<PurchaseEntity> getAll();

    @Query("SELECT * FROM purchases ORDER BY updated_at DESC")
    @NonNull
    LiveData<List<PurchaseEntity>> observeAll();

    @Query("SELECT * FROM purchases WHERE is_archived = 0 ORDER BY updated_at DESC")
    @NonNull
    List<PurchaseEntity> getActivePurchases();

    @Query("SELECT * FROM purchases WHERE is_archived = 0 ORDER BY updated_at DESC")
    @NonNull
    LiveData<List<PurchaseEntity>> observeActivePurchases();

    @Query("SELECT * FROM purchases WHERE is_archived = 1 ORDER BY updated_at DESC")
    @NonNull
    List<PurchaseEntity> getArchivedPurchases();

    @Query("SELECT * FROM purchases WHERE is_archived = 1 ORDER BY updated_at DESC")
    @NonNull
    LiveData<List<PurchaseEntity>> observeArchivedPurchases();

    @Query("SELECT * FROM purchases WHERE is_archived = 0 AND ("
            + "product_name LIKE '%' || :query || '%' COLLATE NOCASE OR "
            + "seller LIKE '%' || :query || '%' COLLATE NOCASE OR "
            + "invoice_number LIKE '%' || :query || '%' COLLATE NOCASE) "
            + "ORDER BY updated_at DESC")
    @NonNull
    List<PurchaseEntity> search(@NonNull String query);

    @Query("SELECT * FROM purchases WHERE is_archived = 0 AND (has_warranty = 1 OR has_return = 1)")
    @NonNull
    List<PurchaseEntity> getPurchasesForDeadlines();

    @Query("SELECT COUNT(*) FROM purchases")
    int getCount();
}
