package com.purchasevault.app.repositories;

import android.content.Context;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Observer;

import com.purchasevault.app.database.PurchaseDatabase;
import com.purchasevault.app.database.dao.PurchaseDao;
import com.purchasevault.app.database.entities.PurchaseEntity;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.notifications.ReminderScheduler;
import com.purchasevault.app.preferences.AppPreferences;
import com.purchasevault.app.utils.DateCalcUtils;
import com.purchasevault.app.utils.ReceiptImageUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Room-backed single source of truth for purchase records and derived deadline events.
 * All Room database operations run off the main thread on a dedicated executor.
 */
public class PurchaseRepository {

    public static final int UPCOMING_WINDOW_DAYS = 20;

    private static volatile PurchaseRepository instance;

    private final Context appContext;
    private final PurchaseDatabase purchaseDatabase;
    private final PurchaseDao purchaseDao;
    private final AppPreferences appPreferences;
    private final ExecutorService dbExecutor;
    private final CountDownLatch initialLoadLatch = new CountDownLatch(1);

    private final List<PurchaseDraft> cachedPurchases = new ArrayList<>();
    private final List<PurchaseDraft> cachedArchivedPurchases = new ArrayList<>();
    private final MutableLiveData<List<PurchaseDraft>> purchasesLiveData = new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<List<PurchaseDraft>> archivedPurchasesLiveData = new MutableLiveData<>(Collections.emptyList());

    private final Observer<List<PurchaseEntity>> dbObserver = entities -> {
        List<PurchaseDraft> drafts = new ArrayList<>();
        if (entities != null) {
            for (PurchaseEntity entity : entities) {
                drafts.add(entity.toDraft());
            }
        }
        synchronized (cachedPurchases) {
            cachedPurchases.clear();
            cachedPurchases.addAll(drafts);
        }
        purchasesLiveData.setValue(Collections.unmodifiableList(new ArrayList<>(drafts)));
    };

    private final Observer<List<PurchaseEntity>> archivedDbObserver = entities -> {
        List<PurchaseDraft> drafts = new ArrayList<>();
        if (entities != null) {
            for (PurchaseEntity entity : entities) {
                drafts.add(entity.toDraft());
            }
        }
        synchronized (cachedArchivedPurchases) {
            cachedArchivedPurchases.clear();
            cachedArchivedPurchases.addAll(drafts);
        }
        archivedPurchasesLiveData.setValue(Collections.unmodifiableList(new ArrayList<>(drafts)));
    };

    private PurchaseRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.purchaseDatabase = PurchaseDatabase.getInstance(appContext);
        this.purchaseDao = purchaseDatabase.purchaseDao();
        this.appPreferences = new AppPreferences(appContext);
        this.dbExecutor = Executors.newSingleThreadExecutor();

        purchaseDao.observeActivePurchases().observeForever(dbObserver);
        purchaseDao.observeArchivedPurchases().observeForever(archivedDbObserver);
        initializeDatabaseAsync();
    }

    public static void init(@NonNull Context context) {
        if (instance == null) {
            synchronized (PurchaseRepository.class) {
                if (instance == null) {
                    instance = new PurchaseRepository(context);
                }
            }
        }
    }

    @NonNull
    public static PurchaseRepository getInstance() {
        if (instance == null) {
            throw new IllegalStateException(
                    "PurchaseRepository must be initialized in Application.onCreate() before calling getInstance()."
            );
        }
        return instance;
    }

    @NonNull
    public static PurchaseRepository getInstance(@NonNull Context context) {
        init(context);
        return instance;
    }

    private void initializeDatabaseAsync() {
        dbExecutor.execute(() -> {
            if (purchaseDao.getCount() == 0 && !appPreferences.isSampleDataSeeded()) {
                List<PurchaseEntity> seeds = createSeedEntities();
                purchaseDao.insertAll(seeds);
                appPreferences.setSampleDataSeeded(true);
            } else if (!appPreferences.isSampleDataSeeded()) {
                appPreferences.setSampleDataSeeded(true);
            }

            List<PurchaseEntity> active = purchaseDao.getActivePurchases();
            List<PurchaseDraft> drafts = new ArrayList<>();
            for (PurchaseEntity entity : active) {
                drafts.add(entity.toDraft());
            }
            synchronized (cachedPurchases) {
                cachedPurchases.clear();
                cachedPurchases.addAll(drafts);
            }
            purchasesLiveData.postValue(Collections.unmodifiableList(new ArrayList<>(drafts)));
            initialLoadLatch.countDown();
        });
    }

    public boolean isInitialLoadComplete() {
        return initialLoadLatch.getCount() == 0;
    }

    @NonNull
    private List<PurchaseEntity> createSeedEntities() {
        List<PurchaseDraft> seeds = new ArrayList<>();
        String today = DateCalcUtils.todayStorageDate();
        String oneYearAgo = DateCalcUtils.addMonths(today, -12);

        PurchaseDraft dyson = new PurchaseDraft();
        dyson.setId("sample-dyson-v15");
        dyson.setSaved(true);
        dyson.setProductName("Dyson V15 Detect");
        dyson.setCategory("Home Appliances");
        dyson.setSeller("Dyson Store");
        dyson.setPurchaseDate(oneYearAgo);
        dyson.setPurchasePrice("\u20b954,900");
        dyson.setHasWarranty(true);
        dyson.setWarrantyProvider("Dyson India");
        dyson.setWarrantyDuration("12 months (1 year)");
        dyson.setWarrantyStartDate(oneYearAgo);
        dyson.setWarrantyExpirationDate(today);
        dyson.setHasReturn(false);

        PurchaseDraft anker = new PurchaseDraft();
        anker.setId("sample-anker-maggo");
        anker.setSaved(true);
        anker.setProductName("Anker MagGo Charger");
        anker.setCategory("Accessories");
        anker.setSeller("Amazon");
        anker.setPurchaseDate(DateCalcUtils.addDays(today, -14));
        anker.setPurchasePrice("\u20b94,999");
        anker.setHasWarranty(false);
        anker.setHasReturn(true);
        anker.setReturnCompleted(true);
        anker.setReturnPeriod("14 days");
        anker.setReturnStartDate(DateCalcUtils.addDays(today, -14));
        anker.setReturnDeadline(today);

        PurchaseDraft sony = new PurchaseDraft();
        sony.setId("sample-sony-xm5");
        sony.setSaved(true);
        sony.setProductName("Sony WH-1000XM5");
        sony.setCategory("Electronics");
        sony.setSeller("Best Buy");
        sony.setPurchaseDate(DateCalcUtils.addDays(today, -10));
        sony.setPurchasePrice("\u20b929,999");
        sony.setInvoiceNumber("BBY-2026-88412");
        sony.setNotes("Midnight Black \u00b7 Paid via UPI");
        sony.setHasWarranty(false);
        sony.setHasReturn(true);
        sony.setReturnCompleted(false);
        sony.setReturnPeriod("14 days");
        sony.setReturnStartDate(DateCalcUtils.addDays(today, -10));
        sony.setReturnDeadline(DateCalcUtils.addDays(today, 4));

        PurchaseDraft breville = new PurchaseDraft();
        breville.setId("sample-breville-bambino");
        breville.setSaved(true);
        breville.setProductName("Breville Bambino Plus");
        breville.setCategory("Home Appliances");
        breville.setSeller("Williams Sonoma");
        breville.setPurchaseDate(DateCalcUtils.addDays(today, -16));
        breville.setPurchasePrice("\u20b941,500");
        breville.setHasWarranty(true);
        breville.setWarrantyProvider("Breville Care");
        breville.setWarrantyDuration("12 months (1 year)");
        breville.setWarrantyStartDate(DateCalcUtils.addDays(oneYearAgo, 12));
        breville.setWarrantyExpirationDate(DateCalcUtils.addDays(today, 12));
        breville.setHasReturn(false);

        PurchaseDraft macbook = new PurchaseDraft();
        macbook.setId("sample-macbook-air-m3");
        macbook.setSaved(true);
        macbook.setProductName("MacBook Air M3");
        macbook.setCategory("Computers & Laptops");
        macbook.setSeller("Apple Store");
        macbook.setPurchaseDate(DateCalcUtils.addDays(today, -7));
        macbook.setPurchasePrice("\u20b91,09,990");
        macbook.setHasWarranty(true);
        macbook.setWarrantyProvider("AppleCare");
        macbook.setWarrantyDuration("12 months (1 year)");
        macbook.setWarrantyStartDate(DateCalcUtils.addDays(oneYearAgo, 32));
        macbook.setWarrantyExpirationDate(DateCalcUtils.addDays(today, 32));
        macbook.setHasReturn(false);

        seeds.add(macbook);
        seeds.add(sony);
        seeds.add(breville);
        seeds.add(anker);
        seeds.add(dyson);

        List<PurchaseEntity> entities = new ArrayList<>();
        for (PurchaseDraft draft : seeds) {
            entities.add(PurchaseEntity.fromDraft(draft, 0));
        }
        return entities;
    }

    public LiveData<List<PurchaseDraft>> getPurchasesLiveData() {
        return purchasesLiveData;
    }

    public LiveData<List<PurchaseDraft>> getArchivedPurchasesLiveData() {
        return archivedPurchasesLiveData;
    }

    public void setArchived(@NonNull String purchaseId, boolean archived) {
        if (archived) {
            ReminderScheduler.cancelNotificationsForPurchase(appContext, purchaseId);
        }
        dbExecutor.execute(() -> {
            PurchaseEntity existing = purchaseDao.getById(purchaseId);
            if (existing != null) {
                existing.isArchived = archived;
                existing.updatedAt = System.currentTimeMillis();
                purchaseDao.update(existing);
            }
        });
    }

    @NonNull
    public PurchaseDraft saveOrUpdate(@NonNull PurchaseDraft draft) {
        PurchaseDraft copy = new PurchaseDraft(draft);
        copy.setSaved(true);

        synchronized (cachedPurchases) {
            boolean replaced = false;
            for (int i = 0; i < cachedPurchases.size(); i++) {
                if (cachedPurchases.get(i).getId().equals(copy.getId())) {
                    cachedPurchases.set(i, copy);
                    replaced = true;
                    break;
                }
            }
            if (!replaced) {
                cachedPurchases.add(0, copy);
            }
            purchasesLiveData.postValue(Collections.unmodifiableList(new ArrayList<>(cachedPurchases)));
        }

        dbExecutor.execute(() -> {
            PurchaseEntity existing = purchaseDao.getById(copy.getId());
            long createdAt = existing != null ? existing.createdAt : 0;
            purchaseDao.upsert(PurchaseEntity.fromDraft(copy, createdAt));
        });

        return copy;
    }

    public boolean deleteById(@NonNull String purchaseId) {
        ReminderScheduler.cancelNotificationsForPurchase(appContext, purchaseId);
        PurchaseDraft removed = null;
        synchronized (cachedPurchases) {
            for (int i = 0; i < cachedPurchases.size(); i++) {
                if (cachedPurchases.get(i).getId().equals(purchaseId)) {
                    removed = cachedPurchases.remove(i);
                    break;
                }
            }
            if (removed != null) {
                purchasesLiveData.postValue(Collections.unmodifiableList(new ArrayList<>(cachedPurchases)));
            }
        }

        final PurchaseDraft finalRemoved = removed;
        dbExecutor.execute(() -> {
            PurchaseEntity dbRecord = purchaseDao.getById(purchaseId);
            purchaseDao.deleteById(purchaseId);

            String receiptPath = dbRecord != null
                    ? dbRecord.receiptImagePath
                    : (finalRemoved != null ? finalRemoved.getReceiptImagePath() : null);
            String productPath = dbRecord != null
                    ? dbRecord.productImagePath
                    : (finalRemoved != null ? finalRemoved.getProductImagePath() : null);

            cleanupUnreferencedAttachmentInDb(receiptPath);
            cleanupUnreferencedAttachmentInDb(productPath);
        });

        return removed != null;
    }

    public void deleteAll() {
        synchronized (cachedPurchases) {
            cachedPurchases.clear();
            purchasesLiveData.postValue(Collections.emptyList());
        }

        dbExecutor.execute(() -> {
            List<PurchaseEntity> all = purchaseDao.getAll();
            for (PurchaseEntity entity : all) {
                ReceiptImageUtils.deleteFileQuietly(entity.receiptImagePath);
                ReceiptImageUtils.deleteFileQuietly(entity.productImagePath);
            }
            purchaseDao.deleteAll();
        });
    }

    /**
     * Atomically replaces all Room purchase records inside a database transaction.
     * Must be called from a background thread.
     */
    @NonNull
    public List<String> replaceAllAtomicallySync(@NonNull List<PurchaseEntity> entities) {
        List<String> previousAttachments = new ArrayList<>();
        List<PurchaseEntity> existing = purchaseDao.getAll();
        for (PurchaseEntity e : existing) {
            if (e.receiptImagePath != null && !e.receiptImagePath.isEmpty()) {
                previousAttachments.add(e.receiptImagePath);
            }
            if (e.productImagePath != null && !e.productImagePath.isEmpty()) {
                previousAttachments.add(e.productImagePath);
            }
        }

        purchaseDatabase.runInTransaction(() -> {
            purchaseDao.deleteAll();
            purchaseDao.insertAll(entities);
        });
        appPreferences.setSampleDataSeeded(true);

        List<PurchaseDraft> activeDrafts = new ArrayList<>();
        for (PurchaseEntity e : entities) {
            if (!e.isArchived) {
                activeDrafts.add(e.toDraft());
            }
        }
        synchronized (cachedPurchases) {
            cachedPurchases.clear();
            cachedPurchases.addAll(activeDrafts);
            purchasesLiveData.postValue(Collections.unmodifiableList(new ArrayList<>(activeDrafts)));
        }

        return previousAttachments;
    }

    @NonNull
    public List<PurchaseEntity> getAllEntitiesSync() {
        return purchaseDao.getAll();
    }

    public void replaceAll(@NonNull List<PurchaseDraft> restored) {
        List<PurchaseDraft> copies = new ArrayList<>();
        for (PurchaseDraft item : restored) {
            PurchaseDraft copy = new PurchaseDraft(item);
            copy.setSaved(true);
            copies.add(copy);
        }

        synchronized (cachedPurchases) {
            cachedPurchases.clear();
            cachedPurchases.addAll(copies);
            purchasesLiveData.postValue(Collections.unmodifiableList(new ArrayList<>(copies)));
        }

        dbExecutor.execute(() -> {
            purchaseDao.deleteAll();
            List<PurchaseEntity> entities = new ArrayList<>();
            for (PurchaseDraft draft : copies) {
                entities.add(PurchaseEntity.fromDraft(draft, 0));
            }
            purchaseDao.insertAll(entities);
            appPreferences.setSampleDataSeeded(true);
        });
    }

    private void cleanupUnreferencedAttachmentInDb(@Nullable String path) {
        if (path == null || path.isEmpty()) {
            return;
        }
        List<PurchaseEntity> remaining = purchaseDao.getAll();
        for (PurchaseEntity entity : remaining) {
            if (path.equals(entity.receiptImagePath) || path.equals(entity.productImagePath)) {
                return;
            }
        }
        ReceiptImageUtils.deleteFileQuietly(path);
    }

    @Nullable
    public PurchaseDraft findById(@NonNull String id) {
        if (isBackgroundThread()) {
            PurchaseEntity entity = purchaseDao.getById(id);
            return entity != null ? entity.toDraft() : null;
        }
        synchronized (cachedPurchases) {
            for (PurchaseDraft item : cachedPurchases) {
                if (item.getId().equals(id)) {
                    return new PurchaseDraft(item);
                }
            }
        }
        synchronized (cachedArchivedPurchases) {
            for (PurchaseDraft item : cachedArchivedPurchases) {
                if (item.getId().equals(id)) {
                    return new PurchaseDraft(item);
                }
            }
        }
        return null;
    }

    @NonNull
    public List<PurchaseDraft> getAll() {
        if (isBackgroundThread()) {
            List<PurchaseEntity> entities = purchaseDao.getActivePurchases();
            List<PurchaseDraft> result = new ArrayList<>();
            for (PurchaseEntity e : entities) {
                result.add(e.toDraft());
            }
            return result;
        }
        synchronized (cachedPurchases) {
            return Collections.unmodifiableList(new ArrayList<>(cachedPurchases));
        }
    }

    @NonNull
    public List<PurchaseDraft> search(@NonNull String query) {
        if (isBackgroundThread()) {
            List<PurchaseEntity> entities = purchaseDao.search(query);
            List<PurchaseDraft> result = new ArrayList<>();
            for (PurchaseEntity e : entities) {
                result.add(e.toDraft());
            }
            return result;
        }
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        List<PurchaseDraft> result = new ArrayList<>();
        synchronized (cachedPurchases) {
            for (PurchaseDraft item : cachedPurchases) {
                if (item.getProductName().toLowerCase(Locale.ROOT).contains(normalized)
                        || item.getSeller().toLowerCase(Locale.ROOT).contains(normalized)
                        || item.getInvoiceNumber().toLowerCase(Locale.ROOT).contains(normalized)) {
                    result.add(new PurchaseDraft(item));
                }
            }
        }
        return result;
    }

    /**
     * Derives all calendar and deadline events from the underlying purchase records.
     */
    @NonNull
    public List<DeadlineEvent> getAllDeadlineEvents() {
        List<PurchaseDraft> source = getAll();
        Calendar referenceToday = getReferenceToday();
        List<DeadlineEvent> events = new ArrayList<>();

        for (PurchaseDraft purchase : source) {
            if (purchase.isArchived()) {
                continue;
            }
            if (purchase.isHasWarranty() && !purchase.getWarrantyExpirationDate().isEmpty()) {
                int daysLeft = calculateDaysBetween(referenceToday, purchase.getWarrantyExpirationDate());
                events.add(new DeadlineEvent(
                        purchase.getId(),
                        purchase.getProductName(),
                        purchase.getSeller(),
                        DeadlineEvent.TYPE_WARRANTY,
                        purchase.getWarrantyExpirationDate(),
                        false,
                        daysLeft
                ));
            }
            if (purchase.isHasReturn() && !purchase.getReturnDeadline().isEmpty()) {
                int daysLeft = calculateDaysBetween(referenceToday, purchase.getReturnDeadline());
                events.add(new DeadlineEvent(
                        purchase.getId(),
                        purchase.getProductName(),
                        purchase.getSeller(),
                        DeadlineEvent.TYPE_RETURN,
                        purchase.getReturnDeadline(),
                        purchase.isReturnCompleted(),
                        daysLeft
                ));
            }
        }

        Collections.sort(events, Comparator.comparingInt(DeadlineEvent::getDaysRemaining));
        return events;
    }

    @NonNull
    public List<DeadlineEvent> getUpcomingDeadlines() {
        return filterUpcomingDeadlines(getAllDeadlineEvents(), UPCOMING_WINDOW_DAYS);
    }

    /**
     * Shared strict window filter: includes only active (non-completed) deadlines
     * falling within {@code 0 <= daysRemaining <= maxDays}.
     */
    @NonNull
    public static List<DeadlineEvent> filterUpcomingDeadlines(
            @NonNull List<DeadlineEvent> allEvents,
            int maxDays
    ) {
        List<DeadlineEvent> upcoming = new ArrayList<>();
        for (DeadlineEvent event : allEvents) {
            int days = event.getDaysRemaining();
            if (!event.isCompleted() && days >= 0 && days <= maxDays) {
                upcoming.add(event);
            }
        }
        return upcoming;
    }

    private boolean isBackgroundThread() {
        return Looper.myLooper() != Looper.getMainLooper();
    }

    private Calendar getReferenceToday() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal;
    }

    private int calculateDaysBetween(@NonNull Calendar fromCal, @NonNull String targetStorageDate) {
        return DateCalcUtils.daysBetweenCalendarDates(fromCal, targetStorageDate);
    }
}
