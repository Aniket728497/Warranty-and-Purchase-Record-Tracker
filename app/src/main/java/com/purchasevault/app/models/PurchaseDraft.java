package com.purchasevault.app.models;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Coherent in-memory model representing a purchase across the registration,
 * summary, saved, and edit workflows.
 */
public class PurchaseDraft {

    private String id;
    private boolean saved;

    // Purchase Details
    private String productName = "";
    private String category = "Electronics";
    private String seller = "";
    private String purchaseDate = "";
    private String purchasePrice = "";
    private String invoiceNumber = "";
    private String notes = "";
    @Nullable
    private String receiptImagePath;
    @Nullable
    private String productImagePath;

    // Warranty Configuration
    private boolean hasWarranty = true;
    private String warrantyProvider = "";
    private String warrantyDuration = "12 months (1 year)";
    private String warrantyStartDate = "";
    private String warrantyExpirationDate = "";

    // Returns Configuration
    private boolean hasReturn = true;
    private boolean returnCompleted = false;
    private String returnPeriod = "30 days";
    private String returnStartDate = "";
    private String returnDeadline = "";
    private boolean archived = false;
    private List<ChecklistItem> checklistItems = new ArrayList<>();

    public PurchaseDraft() {
        this.id = UUID.randomUUID().toString();
    }

    public PurchaseDraft(@NonNull PurchaseDraft other) {
        this.id = other.id;
        this.saved = other.saved;
        this.productName = other.productName;
        this.category = other.category;
        this.seller = other.seller;
        this.purchaseDate = other.purchaseDate;
        this.purchasePrice = other.purchasePrice;
        this.invoiceNumber = other.invoiceNumber;
        this.notes = other.notes;
        this.receiptImagePath = other.receiptImagePath;
        this.productImagePath = other.productImagePath;
        this.hasWarranty = other.hasWarranty;
        this.warrantyProvider = other.warrantyProvider;
        this.warrantyDuration = other.warrantyDuration;
        this.warrantyStartDate = other.warrantyStartDate;
        this.warrantyExpirationDate = other.warrantyExpirationDate;
        this.hasReturn = other.hasReturn;
        this.returnCompleted = other.returnCompleted;
        this.returnPeriod = other.returnPeriod;
        this.returnStartDate = other.returnStartDate;
        this.returnDeadline = other.returnDeadline;
        this.archived = other.archived;
        this.checklistItems = new ArrayList<>();
        for (ChecklistItem item : other.checklistItems) {
            this.checklistItems.add(new ChecklistItem(item.getLabel(), item.isChecked()));
        }
    }

    @NonNull
    public String getId() {
        return id;
    }

    public void setId(@NonNull String id) {
        this.id = id;
    }

    public boolean isSaved() {
        return saved;
    }

    public void setSaved(boolean saved) {
        this.saved = saved;
    }

    @NonNull
    public String getProductName() {
        return productName;
    }

    public void setProductName(@NonNull String productName) {
        this.productName = productName;
    }

    @NonNull
    public String getCategory() {
        return category;
    }

    public void setCategory(@NonNull String category) {
        this.category = category;
    }

    @NonNull
    public String getSeller() {
        return seller;
    }

    public void setSeller(@NonNull String seller) {
        this.seller = seller;
    }

    @NonNull
    public String getPurchaseDate() {
        return purchaseDate;
    }

    public void setPurchaseDate(@NonNull String purchaseDate) {
        this.purchaseDate = purchaseDate;
    }

    @NonNull
    public String getPurchasePrice() {
        return purchasePrice;
    }

    public void setPurchasePrice(@NonNull String purchasePrice) {
        this.purchasePrice = purchasePrice;
    }

    @NonNull
    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public void setInvoiceNumber(@NonNull String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }

    @NonNull
    public String getNotes() {
        return notes;
    }

    public void setNotes(@NonNull String notes) {
        this.notes = notes;
    }

    @Nullable
    public String getReceiptImagePath() {
        return receiptImagePath;
    }

    public void setReceiptImagePath(@Nullable String receiptImagePath) {
        this.receiptImagePath = receiptImagePath;
    }

    @Nullable
    public String getProductImagePath() {
        return productImagePath;
    }

    public void setProductImagePath(@Nullable String productImagePath) {
        this.productImagePath = productImagePath;
    }

    public boolean isHasWarranty() {
        return hasWarranty;
    }

    public void setHasWarranty(boolean hasWarranty) {
        this.hasWarranty = hasWarranty;
    }

    @NonNull
    public String getWarrantyProvider() {
        return warrantyProvider;
    }

    public void setWarrantyProvider(@NonNull String warrantyProvider) {
        this.warrantyProvider = warrantyProvider;
    }

    @NonNull
    public String getWarrantyDuration() {
        return warrantyDuration;
    }

    public void setWarrantyDuration(@NonNull String warrantyDuration) {
        this.warrantyDuration = warrantyDuration;
    }

    @NonNull
    public String getWarrantyStartDate() {
        return warrantyStartDate;
    }

    public void setWarrantyStartDate(@NonNull String warrantyStartDate) {
        this.warrantyStartDate = warrantyStartDate;
    }

    @NonNull
    public String getWarrantyExpirationDate() {
        return warrantyExpirationDate;
    }

    public void setWarrantyExpirationDate(@NonNull String warrantyExpirationDate) {
        this.warrantyExpirationDate = warrantyExpirationDate;
    }

    public boolean isHasReturn() {
        return hasReturn;
    }

    public void setHasReturn(boolean hasReturn) {
        this.hasReturn = hasReturn;
    }

    public boolean isReturnCompleted() {
        return returnCompleted;
    }

    public void setReturnCompleted(boolean returnCompleted) {
        this.returnCompleted = returnCompleted;
    }

    @NonNull
    public String getReturnPeriod() {
        return returnPeriod;
    }

    public void setReturnPeriod(@NonNull String returnPeriod) {
        this.returnPeriod = returnPeriod;
    }

    @NonNull
    public String getReturnStartDate() {
        return returnStartDate;
    }

    public void setReturnStartDate(@NonNull String returnStartDate) {
        this.returnStartDate = returnStartDate;
    }

    @NonNull
    public String getReturnDeadline() {
        return returnDeadline;
    }

    public void setReturnDeadline(@NonNull String returnDeadline) {
        this.returnDeadline = returnDeadline;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    @NonNull
    public List<ChecklistItem> getChecklistItems() {
        return checklistItems;
    }

    public void setChecklistItems(@Nullable List<ChecklistItem> items) {
        this.checklistItems = new ArrayList<>();
        if (items != null) {
            for (ChecklistItem item : items) {
                if (item != null && !item.getLabel().trim().isEmpty()) {
                    this.checklistItems.add(new ChecklistItem(item.getLabel().trim(), item.isChecked()));
                }
            }
        }
    }
}
