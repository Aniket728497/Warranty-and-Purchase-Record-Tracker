package com.purchasevault.app.viewmodels;

import android.app.Application;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.purchasevault.app.R;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.models.SearchPurchaseItem;
import com.purchasevault.app.preferences.AppPreferences;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * ViewModel managing repository-backed purchase search, recent searches, and result state.
 */
public class SearchViewModel extends AndroidViewModel {

    private final AppPreferences appPreferences;
    private final PurchaseRepository repository = PurchaseRepository.getInstance();

    private final MutableLiveData<List<String>> recentSearches = new MutableLiveData<>();
    private final MutableLiveData<List<SearchPurchaseItem>> searchResults = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Boolean> showingResults = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> hasSearchablePurchases = new MutableLiveData<>(false);
    private final MutableLiveData<String> currentQuery = new MutableLiveData<>("");

    private final Observer<List<PurchaseDraft>> repositoryObserver = purchases -> {
        boolean hasPurchases = purchases != null && !purchases.isEmpty();
        hasSearchablePurchases.setValue(hasPurchases);
        if (Boolean.TRUE.equals(showingResults.getValue())) {
            String query = currentQuery.getValue();
            if (query != null && !query.trim().isEmpty()) {
                filterPurchases(query);
            }
        }
    };

    public SearchViewModel(@NonNull Application application) {
        super(application);
        this.appPreferences = new AppPreferences(application);
        this.recentSearches.setValue(appPreferences.getRecentSearches());
        this.hasSearchablePurchases.setValue(!repository.getAll().isEmpty());
        this.repository.getPurchasesLiveData().observeForever(repositoryObserver);
    }

    public LiveData<Boolean> hasSearchablePurchases() {
        return hasSearchablePurchases;
    }

    public LiveData<List<String>> getRecentSearches() {
        return recentSearches;
    }

    public LiveData<List<SearchPurchaseItem>> getSearchResults() {
        return searchResults;
    }

    public LiveData<Boolean> isShowingResults() {
        return showingResults;
    }

    public LiveData<String> getCurrentQuery() {
        return currentQuery;
    }

    public void updateQuery(@NonNull String query) {
        currentQuery.setValue(query);
        if (Boolean.TRUE.equals(showingResults.getValue())) {
            filterPurchases(query);
        }
    }

    public void submitSearch(@NonNull String query) {
        String trimmed = query.trim();
        currentQuery.setValue(query);
        if (trimmed.isEmpty()) {
            showingResults.setValue(false);
            searchResults.setValue(Collections.emptyList());
            return;
        }
        appPreferences.addRecentSearch(trimmed);
        recentSearches.setValue(appPreferences.getRecentSearches());
        showingResults.setValue(true);
        filterPurchases(trimmed);
    }

    public void returnToRecentSearches() {
        showingResults.setValue(false);
    }

    public void clearQueryAndReturn() {
        currentQuery.setValue("");
        showingResults.setValue(false);
        searchResults.setValue(Collections.emptyList());
    }

    public void clearRecentSearches() {
        appPreferences.clearRecentSearches();
        recentSearches.setValue(Collections.emptyList());
    }

    private void filterPurchases(@NonNull String query) {
        String normalized = query.trim();
        if (normalized.isEmpty()) {
            searchResults.setValue(Collections.emptyList());
            return;
        }

        List<PurchaseDraft> matches = repository.search(normalized);
        List<SearchPurchaseItem> uiItems = new ArrayList<>();
        for (PurchaseDraft draft : matches) {
            uiItems.add(mapToSearchItem(draft));
        }
        searchResults.setValue(uiItems);
    }

    @NonNull
    private SearchPurchaseItem mapToSearchItem(@NonNull PurchaseDraft draft) {
        boolean isWarrantyActive = false;
        String warrantyStatusText;

        if (!draft.isHasWarranty()) {
            warrantyStatusText = "No warranty";
        } else {
            Calendar today = Calendar.getInstance();
            today.set(Calendar.HOUR_OF_DAY, 0);
            today.set(Calendar.MINUTE, 0);
            today.set(Calendar.SECOND, 0);
            today.set(Calendar.MILLISECOND, 0);

            Calendar expiry = DateCalcUtils.parseStorageDate(draft.getWarrantyExpirationDate());
            if (expiry != null && expiry.before(today)) {
                warrantyStatusText = "Warranty: Expired";
                isWarrantyActive = false;
            } else {
                warrantyStatusText = "Warranty: Active \u00b7 " + draft.getWarrantyDuration();
                isWarrantyActive = true;
            }
        }

        return new SearchPurchaseItem(
                draft.getId(),
                draft.getProductName(),
                draft.getSeller(),
                DateCalcUtils.formatForDisplay(draft.getPurchaseDate()),
                draft.getPurchasePrice(),
                draft.getInvoiceNumber(),
                warrantyStatusText,
                isWarrantyActive,
                resolveCategoryIcon(draft.getCategory())
        );
    }

    @DrawableRes
    private int resolveCategoryIcon(@NonNull String category) {
        String lower = category.toLowerCase(Locale.ROOT);
        if (lower.contains("computer") || lower.contains("laptop")) {
            return R.drawable.ic_laptop;
        }
        if (lower.contains("appliance")) {
            return R.drawable.ic_coffee_maker;
        }
        if (lower.contains("electronic") || lower.contains("audio")) {
            return R.drawable.ic_headphones;
        }
        return R.drawable.ic_shopping_bag;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        repository.getPurchasesLiveData().removeObserver(repositoryObserver);
    }
}
