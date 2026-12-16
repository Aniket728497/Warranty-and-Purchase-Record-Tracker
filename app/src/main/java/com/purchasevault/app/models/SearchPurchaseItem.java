package com.purchasevault.app.models;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

/**
 * UI model for a purchase item displayed in Search Results.
 */
public class SearchPurchaseItem {

    private final String purchaseId;
    private final String productName;
    private final String seller;
    private final String purchaseDate;
    private final String priceText;
    private final String invoiceNumber;
    private final String warrantyStatusText;
    private final boolean warrantyActive;
    @DrawableRes
    private final int iconRes;

    public SearchPurchaseItem(
            @NonNull String purchaseId,
            @NonNull String productName,
            @NonNull String seller,
            @NonNull String purchaseDate,
            @NonNull String priceText,
            @NonNull String invoiceNumber,
            @NonNull String warrantyStatusText,
            boolean warrantyActive,
            @DrawableRes int iconRes
    ) {
        this.purchaseId = purchaseId;
        this.productName = productName;
        this.seller = seller;
        this.purchaseDate = purchaseDate;
        this.priceText = priceText;
        this.invoiceNumber = invoiceNumber;
        this.warrantyStatusText = warrantyStatusText;
        this.warrantyActive = warrantyActive;
        this.iconRes = iconRes;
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

    @NonNull
    public String getPurchaseDate() {
        return purchaseDate;
    }

    @NonNull
    public String getPriceText() {
        return priceText;
    }

    @NonNull
    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    @NonNull
    public String getWarrantyStatusText() {
        return warrantyStatusText;
    }

    public boolean isWarrantyActive() {
        return warrantyActive;
    }

    @DrawableRes
    public int getIconRes() {
        return iconRes;
    }
}
