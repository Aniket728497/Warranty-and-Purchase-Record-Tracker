package com.purchasevault.app.models;

/**
 * In-memory summary statistics displayed on the Home Dashboard.
 */
public class DashboardSummary {

    private final int totalPurchases;
    private final int activeWarranties;
    private final int upcomingDeadlines;

    public DashboardSummary(int totalPurchases, int activeWarranties, int upcomingDeadlines) {
        this.totalPurchases = totalPurchases;
        this.activeWarranties = activeWarranties;
        this.upcomingDeadlines = upcomingDeadlines;
    }

    public int getTotalPurchases() {
        return totalPurchases;
    }

    public int getActiveWarranties() {
        return activeWarranties;
    }

    public int getUpcomingDeadlines() {
        return upcomingDeadlines;
    }
}
