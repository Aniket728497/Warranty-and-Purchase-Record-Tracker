package com.purchasevault.app.viewmodels;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.scanner.ReceiptParser;
import com.purchasevault.app.utils.DateCalcUtils;

import java.util.List;

/**
 * Shared ViewModel preserving purchase state across PurchaseDetails,
 * WarrantyReturns, PurchaseSummary, PurchaseSaved, and EditPurchase.
 */
public class PurchaseFlowViewModel extends ViewModel {

    private final PurchaseRepository repository = PurchaseRepository.getInstance();
    private final MutableLiveData<PurchaseDraft> draftLiveData = new MutableLiveData<>();
    private boolean initialized = false;
    private boolean isSaving = false;
    @Nullable
    private String pendingEditPurchaseId;
    @Nullable
    private Observer<List<PurchaseDraft>> pendingEditObserver;

    public void initNewDraft(@Nullable String ocrText, @Nullable String receiptPath) {
        if (initialized) {
            return;
        }
        initialized = true;
        PurchaseDraft draft = new PurchaseDraft();
        draft.setReceiptImagePath(receiptPath);
        if (ocrText != null && !ocrText.trim().isEmpty()) {
            ReceiptParser.populateFromOcrText(draft, ocrText);
        }
        if (draft.getPurchaseDate().isEmpty()) {
            draft.setPurchaseDate(DateCalcUtils.todayStorageDate());
        }
        syncDefaultCoverageDates(draft);
        draftLiveData.setValue(draft);
    }

    public void initForEdit(@NonNull String purchaseId) {
        if (initialized) {
            return;
        }
        initialized = true;
        PurchaseDraft existing = repository.findById(purchaseId);
        if (existing != null) {
            draftLiveData.setValue(existing);
            return;
        }
        if (!repository.isInitialLoadComplete()) {
            pendingEditPurchaseId = purchaseId;
            pendingEditObserver = purchases -> {
                if (pendingEditPurchaseId != null) {
                    PurchaseDraft loaded = repository.findById(pendingEditPurchaseId);
                    if (loaded != null) {
                        draftLiveData.setValue(loaded);
                        clearPendingEditObserver();
                    } else if (repository.isInitialLoadComplete()) {
                        clearPendingEditObserver();
                    }
                }
            };
            repository.getPurchasesLiveData().observeForever(pendingEditObserver);
        }
        // Provide a placeholder draft until async Room load completes
        PurchaseDraft placeholder = new PurchaseDraft();
        placeholder.setId(purchaseId);
        draftLiveData.setValue(placeholder);
    }

    private void clearPendingEditObserver() {
        if (pendingEditObserver != null) {
            repository.getPurchasesLiveData().removeObserver(pendingEditObserver);
            pendingEditObserver = null;
        }
        pendingEditPurchaseId = null;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        clearPendingEditObserver();
    }

    @NonNull
    public PurchaseDraft getDraft() {
        PurchaseDraft current = draftLiveData.getValue();
        if (current == null) {
            current = new PurchaseDraft();
            draftLiveData.setValue(current);
        }
        return current;
    }

    public LiveData<PurchaseDraft> getDraftLiveData() {
        return draftLiveData;
    }

    public void notifyDraftUpdated() {
        draftLiveData.setValue(getDraft());
    }

    public void syncDefaultCoverageDates(@NonNull PurchaseDraft draft) {
        String purchaseDate = draft.getPurchaseDate();
        if (purchaseDate.isEmpty()) {
            return;
        }
        if (draft.getWarrantyStartDate().isEmpty()) {
            draft.setWarrantyStartDate(purchaseDate);
            int months = DateCalcUtils.parseWarrantyMonths(draft.getWarrantyDuration());
            draft.setWarrantyExpirationDate(DateCalcUtils.addMonths(purchaseDate, months));
        }
        if (draft.getReturnStartDate().isEmpty()) {
            draft.setReturnStartDate(purchaseDate);
            int days = DateCalcUtils.parseReturnDays(draft.getReturnPeriod());
            draft.setReturnDeadline(DateCalcUtils.addDays(purchaseDate, days));
        }
    }

    public boolean savePurchase() {
        if (isSaving) {
            return false;
        }
        isSaving = true;
        try {
            PurchaseDraft saved = repository.saveOrUpdate(getDraft());
            draftLiveData.setValue(saved);
            return true;
        } finally {
            isSaving = false;
        }
    }
}
