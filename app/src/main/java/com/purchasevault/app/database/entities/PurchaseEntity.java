package com.purchasevault.app.database.entities;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.purchasevault.app.models.ChecklistItem;
import com.purchasevault.app.models.PurchaseDraft;

/**
 * Room entity representing a persistent purchase record, including warranty,
 * return, attachment paths, and archive metadata.
 */
@Entity(
        tableName = "purchases",
        indices = {
                @Index(value = "product_name"),
                @Index(value = "seller"),
                @Index(value = "invoice_number"),
                @Index(value = "is_archived")
        }
)
public class PurchaseEntity {

    @PrimaryKey
    @NonNull
    @ColumnInfo(name = "id")
    public String id = "";

    @NonNull
    @ColumnInfo(name = "product_name")
    public String productName = "";

    @NonNull
    @ColumnInfo(name = "category")
    public String category = "Electronics";

    @NonNull
    @ColumnInfo(name = "seller")
    public String seller = "";

    @NonNull
    @ColumnInfo(name = "purchase_date")
    public String purchaseDate = "";

    @NonNull
    @ColumnInfo(name = "purchase_price")
    public String purchasePrice = "";

    @NonNull
    @ColumnInfo(name = "invoice_number")
    public String invoiceNumber = "";

    @NonNull
    @ColumnInfo(name = "notes")
    public String notes = "";

    @Nullable
    @ColumnInfo(name = "receipt_image_path")
    public String receiptImagePath;

    @Nullable
    @ColumnInfo(name = "product_image_path")
    public String productImagePath;

    @ColumnInfo(name = "has_warranty")
    public boolean hasWarranty;

    @NonNull
    @ColumnInfo(name = "warranty_provider")
    public String warrantyProvider = "";

    @NonNull
    @ColumnInfo(name = "warranty_duration")
    public String warrantyDuration = "12 months (1 year)";

    @NonNull
    @ColumnInfo(name = "warranty_start_date")
    public String warrantyStartDate = "";

    @NonNull
    @ColumnInfo(name = "warranty_expiration_date")
    public String warrantyExpirationDate = "";

    @ColumnInfo(name = "has_return")
    public boolean hasReturn;

    @ColumnInfo(name = "return_completed")
    public boolean returnCompleted;

    @NonNull
    @ColumnInfo(name = "return_period")
    public String returnPeriod = "30 days";

    @NonNull
    @ColumnInfo(name = "return_start_date")
    public String returnStartDate = "";

    @NonNull
    @ColumnInfo(name = "return_deadline")
    public String returnDeadline = "";

    @ColumnInfo(name = "is_archived")
    public boolean isArchived;

    @NonNull
    @ColumnInfo(name = "checklist_json")
    public String checklistJson = "";

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public PurchaseEntity() {
    }

    @NonNull
    public static PurchaseEntity fromDraft(@NonNull PurchaseDraft draft, long existingCreatedAt) {
        PurchaseEntity entity = new PurchaseEntity();
        entity.id = draft.getId();
        entity.productName = draft.getProductName();
        entity.category = draft.getCategory();
        entity.seller = draft.getSeller();
        entity.purchaseDate = draft.getPurchaseDate();
        entity.purchasePrice = draft.getPurchasePrice();
        entity.invoiceNumber = draft.getInvoiceNumber();
        entity.notes = draft.getNotes();
        entity.receiptImagePath = draft.getReceiptImagePath();
        entity.productImagePath = draft.getProductImagePath();
        entity.hasWarranty = draft.isHasWarranty();
        entity.warrantyProvider = draft.getWarrantyProvider();
        entity.warrantyDuration = draft.getWarrantyDuration();
        entity.warrantyStartDate = draft.getWarrantyStartDate();
        entity.warrantyExpirationDate = draft.getWarrantyExpirationDate();
        entity.hasReturn = draft.isHasReturn();
        entity.returnCompleted = draft.isReturnCompleted();
        entity.returnPeriod = draft.getReturnPeriod();
        entity.returnStartDate = draft.getReturnStartDate();
        entity.returnDeadline = draft.getReturnDeadline();
        entity.isArchived = draft.isArchived();
        entity.checklistJson = ChecklistItem.toJson(draft.getChecklistItems());

        long now = System.currentTimeMillis();
        entity.createdAt = existingCreatedAt > 0 ? existingCreatedAt : now;
        entity.updatedAt = now;
        return entity;
    }

    @NonNull
    public PurchaseDraft toDraft() {
        PurchaseDraft draft = new PurchaseDraft();
        draft.setId(id);
        draft.setSaved(true);
        draft.setProductName(productName);
        draft.setCategory(category);
        draft.setSeller(seller);
        draft.setPurchaseDate(purchaseDate);
        draft.setPurchasePrice(purchasePrice);
        draft.setInvoiceNumber(invoiceNumber);
        draft.setNotes(notes);
        draft.setReceiptImagePath(receiptImagePath);
        draft.setProductImagePath(productImagePath);
        draft.setHasWarranty(hasWarranty);
        draft.setWarrantyProvider(warrantyProvider);
        draft.setWarrantyDuration(warrantyDuration);
        draft.setWarrantyStartDate(warrantyStartDate);
        draft.setWarrantyExpirationDate(warrantyExpirationDate);
        draft.setHasReturn(hasReturn);
        draft.setReturnCompleted(returnCompleted);
        draft.setReturnPeriod(returnPeriod);
        draft.setReturnStartDate(returnStartDate);
        draft.setReturnDeadline(returnDeadline);
        draft.setArchived(isArchived);
        draft.setChecklistItems(ChecklistItem.fromJson(checklistJson));
        return draft;
    }
}
