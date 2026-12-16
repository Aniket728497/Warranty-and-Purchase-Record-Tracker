package com.purchasevault.app.viewmodels;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModel;

import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PurchaseRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel for UpcomingDeadlinesActivity, deriving and filtering chronological
 * deadlines from the shared {@link PurchaseRepository}.
 */
public class UpcomingDeadlinesViewModel extends ViewModel {

    public static final int FILTER_ALL = 0;
    public static final int FILTER_RETURNS = 1;
    public static final int FILTER_WARRANTIES = 2;

    private final PurchaseRepository repository = PurchaseRepository.getInstance();
    private final MutableLiveData<Integer> selectedFilter = new MutableLiveData<>(FILTER_ALL);
    private final MutableLiveData<List<DeadlineEvent>> filteredDeadlines = new MutableLiveData<>();

    private final Observer<List<PurchaseDraft>> repositoryObserver = purchases -> refreshDeadlines();

    public UpcomingDeadlinesViewModel() {
        repository.getPurchasesLiveData().observeForever(repositoryObserver);
        refreshDeadlines();
    }

    public LiveData<Integer> getSelectedFilter() {
        return selectedFilter;
    }

    public LiveData<List<DeadlineEvent>> getFilteredDeadlines() {
        return filteredDeadlines;
    }

    public void setFilter(int filter) {
        selectedFilter.setValue(filter);
        refreshDeadlines();
    }

    private void refreshDeadlines() {
        Integer filter = selectedFilter.getValue();
        int activeFilter = filter != null ? filter : FILTER_ALL;

        List<DeadlineEvent> upcoming = repository.getUpcomingDeadlines();
        if (activeFilter == FILTER_ALL) {
            filteredDeadlines.setValue(upcoming);
            return;
        }

        List<DeadlineEvent> result = new ArrayList<>();
        for (DeadlineEvent event : upcoming) {
            if (activeFilter == FILTER_RETURNS && event.getEventType() == DeadlineEvent.TYPE_RETURN) {
                result.add(event);
            } else if (activeFilter == FILTER_WARRANTIES && event.getEventType() == DeadlineEvent.TYPE_WARRANTY) {
                result.add(event);
            }
        }
        filteredDeadlines.setValue(result);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        repository.getPurchasesLiveData().removeObserver(repositoryObserver);
    }
}
