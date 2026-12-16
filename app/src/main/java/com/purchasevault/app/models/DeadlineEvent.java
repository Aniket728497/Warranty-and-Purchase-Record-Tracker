package com.purchasevault.app.models;

import androidx.annotation.NonNull;

/**
 * Shared deadline event derived from a {@link PurchaseDraft} record,
 * used by both Calendar and Upcoming Deadlines screens.
 */
public class DeadlineEvent {

    public static final int TYPE_WARRANTY = 0;
    public static final int TYPE_RETURN = 1;

    private final String purchaseId;
    private final String productName;
    private final String seller;
    private final int eventType;
    private final String storageDate; // dd-MM-yyyy
    private final boolean completed;
    private final int daysRemaining;

    public DeadlineEvent(
            @NonNull String purchaseId,
            @NonNull String productName,
            int eventType,
            @NonNull String storageDate,
            boolean completed,
            int daysRemaining
    ) {
        this(purchaseId, productName, "", eventType, storageDate, completed, daysRemaining);
    }

    public DeadlineEvent(
            @NonNull String purchaseId,
            @NonNull String productName,
            @NonNull String seller,
            int eventType,
            @NonNull String storageDate,
            boolean completed,
            int daysRemaining
    ) {
        this.purchaseId = purchaseId;
        this.productName = productName;
        this.seller = seller;
        this.eventType = eventType;
        this.storageDate = storageDate;
        this.completed = completed;
        this.daysRemaining = daysRemaining;
    }

    @NonNull
    public String getPurchaseId() {
        return purchaseId;
    }

    @NonNull
    public String getProductName() {
        return productName;
    }

    @NonNull
    public String getSeller() {
        return seller;
    }

    public int getEventType() {
        return eventType;
    }

    @NonNull
    public String getStorageDate() {
        return storageDate;
    }

    public boolean isCompleted() {
        return completed;
    }

    public int getDaysRemaining() {
        return daysRemaining;
    }
}
