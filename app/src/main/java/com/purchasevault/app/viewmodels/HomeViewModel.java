package com.purchasevault.app.viewmodels;

import android.app.Application;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.purchasevault.app.R;
import com.purchasevault.app.models.DashboardPurchaseItem;
import com.purchasevault.app.models.DashboardSummary;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.utils.PriceFormatUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * ViewModel for the Home Dashboard, observing the Room-backed {@link PurchaseRepository}.
 */
public class HomeViewModel extends AndroidViewModel {

    private static final int MAX_RECENT_PURCHASES = 3;

    private final PurchaseRepository repository = PurchaseRepository.getInstance();
    private final MutableLiveData<Boolean> emptyState = new MutableLiveData<>(true);
    private final MutableLiveData<String> contextualSubtitle = new MutableLiveData<>();
    private final MutableLiveData<DashboardSummary> summary = new MutableLiveData<>(new DashboardSummary(0, 0, 0));
    private final MutableLiveData<List<DeadlineEvent>> radarDeadlines = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<DashboardPurchaseItem>> recentPurchases = new MutableLiveData<>(Collections.emptyList());

    private final Set<String> knownPurchaseIds = new HashSet<>();
    private final Set<String> pendingNewPurchaseIds = new HashSet<>();
    private boolean hasCompletedInitialLoad = false;

    private final Observer<List<PurchaseDraft>> repositoryObserver = this::rebuildDashboard;

    public HomeViewModel(@NonNull Application application) {
        super(application);
        repository.getPurchasesLiveData().observeForever(repositoryObserver);
        List<PurchaseDraft> current = repository.getAll();
        rebuildDashboard(current);
    }

    private void rebuildDashboard(List<PurchaseDraft> purchases) {
        if (purchases == null || purchases.isEmpty()) {
            emptyState.setValue(true);
            updateSubtitleIfChanged(getApplication().getString(R.string.home_subtitle_empty));
            summary.setValue(new DashboardSummary(0, 0, 0));
            radarDeadlines.setValue(Collections.emptyList());
            recentPurchases.setValue(Collections.emptyList());
            knownPurchaseIds.clear();
            pendingNewPurchaseIds.clear();
            if (repository.isInitialLoadComplete()) {
                hasCompletedInitialLoad = true;
            }
            return;
        }

        emptyState.setValue(false);

        if (!hasCompletedInitialLoad) {
            for (PurchaseDraft p : purchases) {
                knownPurchaseIds.add(p.getId());
            }
            hasCompletedInitialLoad = true;
        } else {
            for (PurchaseDraft p : purchases) {
                if (!knownPurchaseIds.contains(p.getId())) {
                    pendingNewPurchaseIds.add(p.getId());
                    knownPurchaseIds.add(p.getId());
                }
            }
        }

        List<DeadlineEvent> upcoming20Days = repository.getUpcomingDeadlines();
        int activeWarrantyCount = countActiveWarranties(purchases);
        summary.setValue(new DashboardSummary(
                purchases.size(),
                activeWarrantyCount,
                upcoming20Days.size()
        ));
        radarDeadlines.setValue(upcoming20Days);

        updateSubtitleIfChanged(buildContextualMessage(purchases, upcoming20Days.size()));

        List<DashboardPurchaseItem> purchaseItems = new ArrayList<>();
        int purchaseLimit = Math.min(MAX_RECENT_PURCHASES, purchases.size());
        for (int i = 0; i < purchaseLimit; i++) {
            PurchaseDraft p = purchases.get(i);
            String store = p.getSeller().trim();
            String storeDisplay = store.isEmpty() ? "Unknown" : store;
            String storeAndDate = storeDisplay + " \u00b7 " + DateCalcUtils.formatForDisplay(p.getPurchaseDate());
            String formattedPrice = PriceFormatUtils.formatInr(p.getPurchasePrice());
            String priceText = formattedPrice.isEmpty() ? p.getPurchasePrice() : formattedPrice;

            purchaseItems.add(new DashboardPurchaseItem(
                    p.getId(),
                    p.getProductName(),
                    storeAndDate,
                    priceText,
                    null,
                    resolveCategoryIcon(p.getCategory()),
                    i % 3
            ));
        }
        recentPurchases.setValue(purchaseItems);
    }

    private void updateSubtitleIfChanged(@NonNull String next) {
        if (!next.equals(contextualSubtitle.getValue())) {
            contextualSubtitle.setValue(next);
        }
    }

    @NonNull
    private String buildContextualMessage(
            @NonNull List<PurchaseDraft> purchases,
            int upcomingCount
    ) {
        if (upcomingCount == 1) {
            return getApplication().getString(R.string.home_subtitle_deadlines_one);
        }
        if (upcomingCount > 1) {
            return getApplication().getString(R.string.home_subtitle_deadlines_many, upcomingCount);
        }
        boolean hasAnyCoverage = false;
        for (PurchaseDraft p : purchases) {
            if (p.isHasWarranty() || p.isHasReturn()) {
                hasAnyCoverage = true;
                break;
            }
        }
        return getApplication().getString(
                hasAnyCoverage ? R.string.home_subtitle_all_good : R.string.home_subtitle_organised
        );
    }

    @NonNull
    public Set<String> consumeNewPurchaseIds() {
        if (pendingNewPurchaseIds.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> copy = new HashSet<>(pendingNewPurchaseIds);
        pendingNewPurchaseIds.clear();
        return copy;
    }

    private int countActiveWarranties(@NonNull List<PurchaseDraft> purchases) {
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);

        int count = 0;
        for (PurchaseDraft p : purchases) {
            if (!p.isHasWarranty()) {
                continue;
            }
            Calendar expiry = DateCalcUtils.parseStorageDate(p.getWarrantyExpirationDate());
            if (expiry == null || !expiry.before(today)) {
                count++;
            }
        }
        return count;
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

    public LiveData<Boolean> isEmptyState() {
        return emptyState;
    }

    public LiveData<String> getContextualSubtitle() {
        return contextualSubtitle;
    }

    public LiveData<DashboardSummary> getSummary() {
        return summary;
    }

    public LiveData<List<DeadlineEvent>> getRadarDeadlines() {
        return radarDeadlines;
    }

    public LiveData<List<DashboardPurchaseItem>> getRecentPurchases() {
        return recentPurchases;
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        repository.getPurchasesLiveData().removeObserver(repositoryObserver);
    }
}
