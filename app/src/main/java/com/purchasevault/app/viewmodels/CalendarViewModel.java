package com.purchasevault.app.viewmodels;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.purchasevault.app.database.entities.PublicHolidayEntity;
import com.purchasevault.app.holidays.IcsHolidayParser;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.repositories.PublicHolidayRepository;
import com.purchasevault.app.repositories.PurchaseRepository;
import com.purchasevault.app.utils.DateCalcUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ViewModel for CalendarFragment, deriving all day indicators, selected-date events,
 * upcoming deadlines, and cached public holidays from Room-backed repositories.
 */
public class CalendarViewModel extends AndroidViewModel {

    public static class CalendarDayCell {
        public final int dayOfMonth; // 0 for leading blank cells
        public final String storageDate; // dd-MM-yyyy or ""
        public final boolean selected;
        public final boolean hasWarranty;
        public final boolean hasReturn;
        public final boolean hasCompleted;
        public final boolean hasHoliday;

        public CalendarDayCell(
                int dayOfMonth,
                @NonNull String storageDate,
                boolean selected,
                boolean hasWarranty,
                boolean hasReturn,
                boolean hasCompleted,
                boolean hasHoliday
        ) {
            this.dayOfMonth = dayOfMonth;
            this.storageDate = storageDate;
            this.selected = selected;
            this.hasWarranty = hasWarranty;
            this.hasReturn = hasReturn;
            this.hasCompleted = hasCompleted;
            this.hasHoliday = hasHoliday;
        }
    }

    public static class CalendarDayEventItem {
        public final boolean isHoliday;
        @Nullable
        public final DeadlineEvent deadlineEvent;
        @Nullable
        public final PublicHolidayEntity holidayEntity;

        private CalendarDayEventItem(
                boolean isHoliday,
                @Nullable DeadlineEvent deadlineEvent,
                @Nullable PublicHolidayEntity holidayEntity
        ) {
            this.isHoliday = isHoliday;
            this.deadlineEvent = deadlineEvent;
            this.holidayEntity = holidayEntity;
        }

        @NonNull
        public static CalendarDayEventItem fromDeadline(@NonNull DeadlineEvent event) {
            return new CalendarDayEventItem(false, event, null);
        }

        @NonNull
        public static CalendarDayEventItem fromHoliday(@NonNull PublicHolidayEntity holiday) {
            return new CalendarDayEventItem(true, null, holiday);
        }
    }

    private final PurchaseRepository purchaseRepository = PurchaseRepository.getInstance();
    private final PublicHolidayRepository holidayRepository;
    private final Calendar displayedMonth = Calendar.getInstance();
    private String selectedStorageDate = DateCalcUtils.todayStorageDate();

    private final MutableLiveData<String> monthYearTitle = new MutableLiveData<>();
    private final MutableLiveData<List<CalendarDayCell>> dayCells = new MutableLiveData<>();
    private final MutableLiveData<String> selectedDateLabel = new MutableLiveData<>();
    private final MutableLiveData<String> selectedStorageDateLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<CalendarDayEventItem>> selectedDayItems = new MutableLiveData<>();
    private final MutableLiveData<List<DeadlineEvent>> upcomingDeadlines = new MutableLiveData<>();

    private List<PublicHolidayEntity> cachedHolidays = new ArrayList<>();

    private final Observer<List<PurchaseDraft>> purchaseObserver = purchases -> rebuildCalendar();
    private final Observer<List<PublicHolidayEntity>> holidayObserver = holidays -> {
        cachedHolidays = holidays != null ? holidays : new ArrayList<>();
        rebuildCalendar();
    };

    public CalendarViewModel(@NonNull Application application) {
        super(application);
        holidayRepository = PublicHolidayRepository.getInstance(application);

        displayedMonth.set(Calendar.DAY_OF_MONTH, 1);
        displayedMonth.set(Calendar.HOUR_OF_DAY, 0);
        displayedMonth.set(Calendar.MINUTE, 0);
        displayedMonth.set(Calendar.SECOND, 0);
        displayedMonth.set(Calendar.MILLISECOND, 0);

        purchaseRepository.getPurchasesLiveData().observeForever(purchaseObserver);
        holidayRepository.getHolidaysLiveData().observeForever(holidayObserver);
        holidayRepository.triggerSyncIfCacheEmpty();
        rebuildCalendar();
    }

    public LiveData<String> getMonthYearTitle() {
        return monthYearTitle;
    }

    public LiveData<List<CalendarDayCell>> getDayCells() {
        return dayCells;
    }

    public LiveData<String> getSelectedDateLabel() {
        return selectedDateLabel;
    }

    public LiveData<String> getSelectedStorageDate() {
        return selectedStorageDateLiveData;
    }

    public LiveData<List<CalendarDayEventItem>> getSelectedDayItems() {
        return selectedDayItems;
    }

    public LiveData<List<DeadlineEvent>> getUpcomingDeadlines() {
        return upcomingDeadlines;
    }

    public void previousMonth() {
        displayedMonth.add(Calendar.MONTH, -1);
        rebuildCalendar();
    }

    public void nextMonth() {
        displayedMonth.add(Calendar.MONTH, 1);
        rebuildCalendar();
    }

    public void selectDate(@NonNull String storageDate) {
        if (storageDate.isEmpty() || storageDate.equals(selectedStorageDate)) {
            return;
        }
        selectedStorageDate = storageDate;
        rebuildCalendar();
    }

    /**
     * Navigates the calendar to the month containing {@code storageDate},
     * selects that date, and refreshes the day's events.
     */
    public void jumpToDate(@NonNull String storageDate) {
        Calendar target = DateCalcUtils.parseStorageDate(storageDate);
        if (target == null) {
            return;
        }
        displayedMonth.set(
                target.get(Calendar.YEAR),
                target.get(Calendar.MONTH),
                1,
                0,
                0,
                0
        );
        displayedMonth.set(Calendar.MILLISECOND, 0);
        selectedStorageDate = storageDate;
        rebuildCalendar();
    }

    private void rebuildCalendar() {
        SimpleDateFormat headerFormat = new SimpleDateFormat("MMMM yyyy", Locale.US);
        monthYearTitle.setValue(headerFormat.format(displayedMonth.getTime()));
        selectedDateLabel.setValue(DateCalcUtils.formatForDisplay(selectedStorageDate));
        selectedStorageDateLiveData.setValue(selectedStorageDate);

        List<DeadlineEvent> allDeadlines = purchaseRepository.getAllDeadlineEvents();
        Map<String, List<DeadlineEvent>> deadlinesByDate = new HashMap<>();
        for (DeadlineEvent event : allDeadlines) {
            deadlinesByDate
                    .computeIfAbsent(event.getStorageDate(), k -> new ArrayList<>())
                    .add(event);
        }

        Map<String, List<PublicHolidayEntity>> holidaysByDate = new HashMap<>();
        for (PublicHolidayEntity holiday : cachedHolidays) {
            holidaysByDate
                    .computeIfAbsent(holiday.storageDate, k -> new ArrayList<>())
                    .add(holiday);
        }

        List<CalendarDayCell> cells = new ArrayList<>();
        Calendar monthCal = (Calendar) displayedMonth.clone();
        monthCal.set(Calendar.DAY_OF_MONTH, 1);

        int firstDayOfWeek = monthCal.get(Calendar.DAY_OF_WEEK); // 1=Sun..7=Sat
        int leadingBlanks = firstDayOfWeek - Calendar.SUNDAY;
        for (int i = 0; i < leadingBlanks; i++) {
            cells.add(new CalendarDayCell(0, "", false, false, false, false, false));
        }

        int daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH);
        int year = monthCal.get(Calendar.YEAR);
        int month = monthCal.get(Calendar.MONTH);

        for (int day = 1; day <= daysInMonth; day++) {
            String dateKey = DateCalcUtils.formatStorageDate(year, month, day);
            List<DeadlineEvent> dayDeadlines = deadlinesByDate.get(dateKey);
            List<PublicHolidayEntity> dayHolidays = holidaysByDate.get(dateKey);

            boolean hasWarranty = false;
            boolean hasReturn = false;
            boolean hasCompleted = false;
            boolean hasHoliday = dayHolidays != null && !dayHolidays.isEmpty();

            if (dayDeadlines != null) {
                for (DeadlineEvent e : dayDeadlines) {
                    if (e.isCompleted()) {
                        hasCompleted = true;
                    } else if (e.getEventType() == DeadlineEvent.TYPE_WARRANTY) {
                        hasWarranty = true;
                    } else {
                        hasReturn = true;
                    }
                }
            }

            cells.add(new CalendarDayCell(
                    day,
                    dateKey,
                    dateKey.equals(selectedStorageDate),
                    hasWarranty,
                    hasReturn,
                    hasCompleted,
                    hasHoliday
            ));
        }

        dayCells.setValue(cells);

        List<CalendarDayEventItem> items = new ArrayList<>();
        List<DeadlineEvent> selectedDeadlines = deadlinesByDate.get(selectedStorageDate);
        if (selectedDeadlines != null) {
            for (DeadlineEvent e : selectedDeadlines) {
                items.add(CalendarDayEventItem.fromDeadline(e));
            }
        }
        List<PublicHolidayEntity> selectedHolidays = holidaysByDate.get(selectedStorageDate);
        if (selectedHolidays != null) {
            for (PublicHolidayEntity h : selectedHolidays) {
                items.add(CalendarDayEventItem.fromHoliday(h));
            }
        }
        selectedDayItems.setValue(items);

        List<DeadlineEvent> latestUpcoming = purchaseRepository.getUpcomingDeadlines();
        if (!areDeadlineListsEqual(upcomingDeadlines.getValue(), latestUpcoming)) {
            upcomingDeadlines.setValue(latestUpcoming);
        }
    }

    private boolean areDeadlineListsEqual(
            @Nullable List<DeadlineEvent> current,
            @NonNull List<DeadlineEvent> next
    ) {
        if (current == null || current.size() != next.size()) {
            return false;
        }
        for (int i = 0; i < current.size(); i++) {
            DeadlineEvent a = current.get(i);
            DeadlineEvent b = next.get(i);
            if (!a.getPurchaseId().equals(b.getPurchaseId())
                    || a.getEventType() != b.getEventType()
                    || !a.getStorageDate().equals(b.getStorageDate())
                    || !a.getProductName().equals(b.getProductName())
                    || !a.getSeller().equals(b.getSeller())) {
                return false;
            }
        }
        return true;
    }

    public static boolean isObservance(@NonNull PublicHolidayEntity holiday) {
        return IcsHolidayParser.CATEGORY_OBSERVANCE.equalsIgnoreCase(holiday.category);
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        purchaseRepository.getPurchasesLiveData().removeObserver(purchaseObserver);
        holidayRepository.getHolidaysLiveData().removeObserver(holidayObserver);
    }
}
