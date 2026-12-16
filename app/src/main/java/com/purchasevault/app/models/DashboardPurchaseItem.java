package com.purchasevault.app.models;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * UI model for a recent purchase row on the Home Dashboard.
 */
public class DashboardPurchaseItem {

    public static final int ACCENT_PRIMARY = 0;
    public static final int ACCENT_WARNING = 1;
    public static final int ACCENT_SUCCESS = 2;

    private final String purchaseId;
    private final String productName;
    private final String storeAndDate;
    private final String priceText;
    @Nullable
    private final String warrantyText;
    @DrawableRes
    private final int iconRes;
    private final int accentType;

    public DashboardPurchaseItem(
            @NonNull String purchaseId,
            @NonNull String productName,
            @NonNull String storeAndDate,
            @NonNull String priceText,
            @Nullable String warrantyText,
            @DrawableRes int iconRes,
            int accentType
    ) {
        this.purchaseId = purchaseId;
        this.productName = productName;
        this.storeAndDate = storeAndDate;
        this.priceText = priceText;
        this.warrantyText = warrantyText;
        this.iconRes = iconRes;
        this.accentType = accentType;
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
    public String getStoreAndDate() {
        return storeAndDate;
    }

    @NonNull
    public String getPriceText() {
        return priceText;
    }

    @Nullable
    public String getWarrantyText() {
        return warrantyText;
    }

    @DrawableRes
    public int getIconRes() {
        return iconRes;
    }

    public int getAccentType() {
        return accentType;
    }
}
