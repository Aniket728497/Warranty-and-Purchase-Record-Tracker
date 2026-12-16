package com.purchasevault.app.models;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;

/**
 * UI model for an upcoming deadline row on the Home Dashboard.
 */
public class DashboardDeadlineItem {

    private final String purchaseId;
    private final String productName;
    private final String subtitle;
    private final String badgeText;
    @DrawableRes
    private final int iconRes;
    private final boolean isReturnDeadline;

    public DashboardDeadlineItem(
            @NonNull String purchaseId,
            @NonNull String productName,
            @NonNull String subtitle,
            @NonNull String badgeText,
            @DrawableRes int iconRes,
            boolean isReturnDeadline
    ) {
        this.purchaseId = purchaseId;
        this.productName = productName;
        this.subtitle = subtitle;
        this.badgeText = badgeText;
        this.iconRes = iconRes;
        this.isReturnDeadline = isReturnDeadline;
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
    public String getSubtitle() {
        return subtitle;
    }

    @NonNull
    public String getBadgeText() {
        return badgeText;
    }

    @DrawableRes
    public int getIconRes() {
        return iconRes;
    }

    public boolean isReturnDeadline() {
        return isReturnDeadline;
    }
}
