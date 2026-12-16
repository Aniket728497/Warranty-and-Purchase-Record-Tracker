# PurchaseVault — Warranty & Purchase Record Tracker

> Offline-first native Android application built with Java and XML for managing purchase records, scanned receipts, warranty coverage, return deadlines, and pre-return checklists.

### App Screenshots

#### Core Dashboards & Library
<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/home-dashboard.png" width="220" alt="Home Dashboard" /><br />
      <sub><b>Home Dashboard</b><br />Deadline Horizon, Vault Ledger &amp; stats</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/calendar.png" width="220" alt="Calendar & Deadlines" /><br />
      <sub><b>Calendar &amp; Deadlines</b><br />Monthly indicators, holidays &amp; bottom fade</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/purchase-library.png" width="220" alt="Purchase Library" /><br />
      <sub><b>Purchase Library</b><br />Category icons, filter chips &amp; expanding search</sub>
    </td>
  </tr>
</table>

#### Launch & Purchase Capture
<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/splash.png" width="220" alt="Launch Screen" /><br />
      <sub><b>Launch Screen</b><br />PurchaseVault emblem</sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/add-purchase.png" width="220" alt="Add Purchase Sheet" /><br />
      <sub><b>Add Purchase Modal</b><br />Camera, PDF/Photo OCR &amp; manual entry with blur</sub>
    </td>
  </tr>
</table>

---

## 1. Executive Summary & Project Overview

### Purpose & Problem Statement
Consumers routinely lose paper receipts, miss short retailer return windows, and struggle to locate invoice numbers or warranty terms when an item fails. **PurchaseVault** (`com.purchasevault.app`) solves this locally on-device with zero backend servers, accounts, or cloud dependencies:

- **Centralized Record Vault:** Stores product details, seller, INR-formatted price, invoice number, notes, checklist items, and internal receipt/product attachments inside a Room SQLite database.
- **Automated Receipt Capture & On-Device OCR:** Captures physical receipts via CameraX or imports JPEGs, PNGs, and multi-page PDFs (up to 10 pages via `PdfRenderer`) from the Photo Picker, Storage Access Framework (SAF), or Android's Share Sheet (`ACTION_SEND`), extracting store, date, total, and invoice numbers with Google ML Kit.
- **Deadline Visibility & Local Alerts:** Plots upcoming return deadlines and warranty expirations within a strict 20-day horizon (`DeadlineRadarView`), integrates cached Indian public holidays into a monthly calendar (`CalendarFragment`), and schedules daily deduplicated notifications via `WorkManager`.
- **Privacy & Portability:** Protects access with optional system Biometric / Device Credential authentication and `FLAG_SECURE` window masking, and supports full `.zip` archive export/restore (`manifest.json` + binary attachments).

### Tech Stack

| Layer | Technology / Library | Version / Spec | Config Source |
|---|---|---|---|
| Language | Java | Source/Target Compatibility `17` | `app/build.gradle` |
| UI Toolkit | Android XML Layouts, ViewBinding, Material Components | Material `1.12.0`, AppCompat `1.7.0` | `gradle/libs.versions.toml` |
| Layout & Navigation | ConstraintLayout, RecyclerView, Activity, Fragment | `2.2.1`, `1.4.0`, `1.10.1`, `1.8.6` | `gradle/libs.versions.toml` |
| Architecture | MVVM + Repository Pattern (`ViewModel`, `LiveData`) | AndroidX Lifecycle `2.8.7` | `gradle/libs.versions.toml` |
| Persistence | Room (`room-runtime`, `room-compiler`) + `SharedPreferences` | Room `2.7.1` (DB v3) | `gradle/libs.versions.toml` |
| Camera & Imaging | CameraX (`core`, `camera2`, `lifecycle`, `view`), Android `PdfRenderer` | CameraX `1.4.2` | `gradle/libs.versions.toml` |
| On-Device OCR | Google ML Kit Text Recognition (bundled Latin model) | `16.0.1` | `gradle/libs.versions.toml` |
| Background Work | AndroidX WorkManager (`work-runtime`) | `2.10.0` | `gradle/libs.versions.toml` |
| Security | AndroidX Biometric (`BiometricPrompt`), `WindowManager.LayoutParams.FLAG_SECURE` | Biometric `1.1.0` | `gradle/libs.versions.toml` |
| External Feed | `HttpURLConnection` HTTPS GET + custom RFC 5545 `.ics` parser | Google Calendar Indian Holidays feed | `PublicHolidayClient.java` |
| Build System & SDK | Android Gradle Plugin, AndroidX, non-transitive `R` class | AGP `9.4.1`, `minSdk 23`, `compileSdk 37`, `targetSdk 37` | `app/build.gradle`, `gradle.properties` |
| Testing | JUnit 4 (JVM), AndroidX Test JUnit & Espresso declarations | JUnit `4.13.2`, Ext JUnit `1.2.1`, Espresso `3.6.1` | `gradle/libs.versions.toml` |

### Setup & Execution

- **Prerequisites:**
  - Android Studio / Android SDK Platform `37` (`compileSdk 37`)
  - JDK `17+` (e.g., Android Studio's bundled JBR at `C:\Program Files\Android\Android Studio\jbr`)
  - Device or emulator running Android 6.0 (API 23) or higher
- **Permissions Declared (`app/src/main/AndroidManifest.xml`):**
  - `android.permission.CAMERA` (with `required="false"` on `android.hardware.camera`)
  - `android.permission.POST_NOTIFICATIONS` (requested at runtime on Android 13+ in `SettingsFragment`)
  - `android.permission.INTERNET` (used solely by `PublicHolidayClient` to cache public holiday `.ics` data)
  - `android:allowBackup="false"` to prevent unencrypted Android cloud backup leakage of receipts
- **Build, Test & Install Commands (Windows PowerShell):**

```powershell
# Point JAVA_HOME to Android Studio's bundled JDK if not globally set
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

# Run local JVM unit tests (8 test classes, 18 tests)
.\gradlew.bat testDebugUnitTest --no-daemon

# Assemble debug APK
.\gradlew.bat assembleDebug --no-daemon

# Install debug APK on a running emulator or connected device
.\gradlew.bat installDebug --no-daemon
```

---

## 2. System Architecture & Design

### High-Level Architecture

PurchaseVault implements **MVVM (Model-View-ViewModel) with the Repository Pattern**, anchored by a single-activity navigation shell (`MainActivity`) and specialized workflow activities (`OnboardingActivity`, `PurchaseFlowActivity`, `ReceiptScannerActivity`, `ReceiptImportActivity`, `SearchActivity`, `UpcomingDeadlinesActivity`, `ArchivedPurchasesActivity`). `PurchaseRepository` and `PublicHolidayRepository` act as the single sources of truth, exposing immutable snapshots through `LiveData` while executing database mutations and I/O on dedicated background executors.

```mermaid
flowchart TB
    subgraph UI["UI Layer (Activities, Fragments & Custom Views)"]
        Main["MainActivity (5-Pos Sliding Nav)"]
        Home["HomeFragment + DeadlineRadarView"]
        Cal["CalendarFragment (2D Grid Indicator)"]
        Lib["PurchasesFragment (Filters, Chips, Capsule)"]
        Settings["SettingsFragment (Theme, Lock, Backup)"]
        Overview["QuickPurchaseOverviewBottomSheet"]
        AddSheet["AddPurchaseBottomSheet"]
        Scanner["ReceiptScannerActivity (CameraX)"]
        Importer["ReceiptImportActivity (Picker / ACTION_SEND)"]
        Flow["PurchaseFlowActivity (Details -> Warranty -> Summary -> Edit)"]
        Search["SearchActivity (SearchOverlay)"]
    end

    subgraph VM["ViewModel Layer (LiveData State Holders)"]
        HomeVM["HomeViewModel"]
        CalVM["CalendarViewModel"]
        SearchVM["SearchViewModel"]
        DeadlinesVM["UpcomingDeadlinesViewModel"]
        FlowVM["PurchaseFlowViewModel"]
        ImportVM["ReceiptImportViewModel"]
    end

    subgraph Repo["Repository & Services Layer"]
        PurchaseRepo["PurchaseRepository (Cache + Async DB Sync)"]
        HolidayRepo["PublicHolidayRepository"]
        Ocr["OcrProcessor + ReceiptParser (ML Kit)"]
        Backup["BackupManager (ZIP v2 + manifest.json)"]
        HolidayClient["PublicHolidayClient + IcsHolidayParser"]
        Work["WorkManager: DeadlineReminderWorker & PublicHolidaySyncWorker"]
    end

    subgraph Data["Local Persistence & Device Storage"]
        Room["PurchaseDatabase v3 (purchases, public_holidays)"]
        Prefs["AppPreferences (SharedPreferences)"]
        Files["Internal Storage (files/receipts, cache/backup_staging)"]
    end

    Home --> HomeVM
    Cal --> CalVM
    Lib --> PurchaseRepo
    Lib -.-> Search
    Search --> SearchVM
    Settings --> Prefs
    Settings --> Backup
    AddSheet --> Scanner
    AddSheet --> Importer
    AddSheet --> Flow
    Scanner --> Importer
    Importer --> ImportVM
    ImportVM --> Ocr
    Importer --> Flow
    Flow --> FlowVM
    Lib -->|"newLibraryInstance + UUID token"| Overview
    Home -->|"newInstance (read-only)"| Overview
    Cal -->|"newInstance (read-only)"| Overview
    Search -->|"newInstance (read-only)"| Overview
    Overview -->|"createLibraryEditIntent (PurchasesFragment only)"| Flow

    HomeVM --> PurchaseRepo
    CalVM --> PurchaseRepo
    CalVM --> HolidayRepo
    SearchVM --> PurchaseRepo
    DeadlinesVM --> PurchaseRepo
    FlowVM --> PurchaseRepo
    Backup --> PurchaseRepo
    Work --> PurchaseRepo
    Work --> HolidayRepo

    PurchaseRepo --> Room
    PurchaseRepo --> Prefs
    PurchaseRepo --> Files
    HolidayRepo --> Room
    HolidayRepo --> HolidayClient
```

### Directory & File Structure

```text
Warranty and Purchase Record Tracker/
├── build.gradle / settings.gradle / gradle.properties
├── gradle/libs.versions.toml                    # Version catalog (AGP 9.4.1, Room 2.7.1, CameraX 1.4.2, ML Kit 16.0.1)
├── docs/screenshots/                            # README visual assets (splash, home-dashboard, calendar, purchase-library, add-purchase)
└── app/
    ├── build.gradle                             # Namespace, SDK 23..37, Java 17, ViewBinding, dependencies
    ├── src/main/AndroidManifest.xml             # Permissions (CAMERA, POST_NOTIFICATIONS, INTERNET) & Activity declarations
    ├── src/main/java/com/purchasevault/app/
    │   ├── PurchaseVaultApplication.java        # Entry point: theme, repo/scheduler init, Biometric lock & FLAG_SECURE lifecycle
    │   ├── activities/                          # 8 Activities (Main, Onboarding, PurchaseFlow, Scanner, Import, Search, Deadlines, Archive)
    │   ├── adapters/                            # 8 RecyclerView & ViewPager2 adapters
    │   ├── database/                            # PurchaseDatabase (v3), DateConverters, DAOs (PurchaseDao, PublicHolidayDao), Entities
    │   ├── fragments/                           # 10 Fragments + 2 BottomSheets + DeletePurchaseDialogFragment
    │   ├── holidays/                            # PublicHolidayClient, IcsHolidayParser, PublicHolidayScheduler, PublicHolidaySyncWorker
    │   ├── models/                              # PurchaseDraft, ChecklistItem, DeadlineEvent, SearchPurchaseItem, OcrResult, etc.
    │   ├── notifications/                       # ReminderScheduler, DeadlineReminderWorker
    │   ├── preferences/                         # AppPreferences (SharedPreferences wrapper)
    │   ├── repositories/                        # PurchaseRepository, PublicHolidayRepository
    │   ├── scanner/                             # OcrProcessor (ML Kit), ReceiptParser (regex field extractor)
    │   ├── storage/                             # BackupManager (versioned ZIP export & atomic two-phase restore)
    │   ├── utils/                               # DateCalcUtils, PriceFormatUtils, ReceiptImageUtils, HapticUtils
    │   ├── viewmodels/                          # 6 ViewModels (Home, Calendar, Search, UpcomingDeadlines, PurchaseFlow, ReceiptImport)
    │   └── views/                               # 5 custom Views (DeadlineRadarView, AnimatedCheckmarkView, DottedArrowView, etc.)
    ├── src/main/res/
    │   ├── anim/                                # Fade & transition animations (pv_fade_in, pv_fade_out)
    │   ├── drawable/                            # Vector icons (categories, navigation, onboarding/empty-state illustrations), pill & card shapes
    │   ├── layout/                              # XML layouts for 8 Activities, 10 Fragments, BottomSheets, Dialog, 12 List/Grid Items
    │   └── values/ & values-night/              # Soft Editorial tokens (colors, typography, dimens, shapes, styles, themes, strings)
    └── src/test/java/com/purchasevault/app/     # 8 JUnit 4 unit test suites (18 unit tests)
```

### Data Flow & State Management

1. **Application Startup (`PurchaseVaultApplication.onCreate`):**
   - Applies persisted Light/Dark/System night mode via `AppCompatDelegate.setDefaultNightMode(...)`.
   - Initializes `PurchaseRepository.init(this)` which attaches eternal observers (`observeForever`) to `purchaseDao.observeActivePurchases()` and `purchaseDao.observeArchivedPurchases()` and seeds 5 sample records asynchronously on `dbExecutor` if the database is empty and `isSampleDataSeeded()` is false.
   - Schedules 24-hour `DeadlineReminderWorker` and 72-hour `PublicHolidaySyncWorker` via `WorkManager`, and triggers `triggerSyncIfCacheEmpty()`.
   - Registers `ActivityLifecycleCallbacks` to enforce `FLAG_SECURE` when enabled and reset `vaultUnlocked = false` when `startedActivities == 0 && !activity.isChangingConfigurations()`.
2. **Purchase Capture & OCR Ingestion:**
   - **Camera (`ReceiptScannerActivity`):** Captures photo to `files/receipts/receipt_<ts>.jpg` using CameraX `ImageCapture`, optionally lets user switch to `PickVisualMedia`, previews orientation-corrected bitmap, and forwards path to `ReceiptImportActivity`.
   - **Import / Share (`ReceiptImportActivity`):** Accepts photo picker URIs, PDF SAF URIs, or external `ACTION_SEND` streams (`resolveSharedUri`), copies binary data into internal storage via `ReceiptImageUtils.copyUriToInternalStorage(...)`, and runs `ReceiptImportViewModel.startOcrProcessing()`.
   - **OCR (`OcrProcessor` + `ReceiptParser`):** Renders images or up to 10 PDF pages (`PdfRenderer`) at `<= 2048px` off the UI thread, extracts raw text via ML Kit, and populates `PurchaseDraft` (seller, price, date `dd-MM-yyyy`, invoice number) inside `PurchaseFlowViewModel.initNewDraft(...)`.
3. **Persistence & Reactive UI Propagation:**
   - Committing `PurchaseFlowViewModel.savePurchase()` calls `PurchaseRepository.saveOrUpdate(draft)`, which immediately updates `cachedPurchases` and posts to `purchasesLiveData` while queuing `purchaseDao.upsert(...)` on `dbExecutor`.
   - Active observers in `HomeViewModel`, `CalendarViewModel`, `SearchViewModel`, `UpcomingDeadlinesViewModel`, `PurchasesFragment`, and `QuickPurchaseOverviewBottomSheet` automatically recompute derived metrics, 20-day deadlines, search results, and calendar markers without manual refreshes.

---

## 3. Component & Element Breakdown

### Core Modules & Classes

#### 1. Application Shell & Security
- **`PurchaseVaultApplication` (`PurchaseVaultApplication.java`):** Manages global theme application (`applyThemeMode`), `vaultUnlocked` session state across background transitions, and per-Activity `FLAG_SECURE` enforcement (`applyScreenPrivacyFlag`).
- **`AppPreferences` (`preferences/AppPreferences.java`):** Wraps `SharedPreferences("purchasevault_prefs", MODE_PRIVATE)` storing onboarding completion, up to 8 delimiter-separated (`\u001F`) recent searches, notification enablement and day thresholds (default: 3 days return / 14 days warranty), theme mode, biometric lock, screen privacy, sample seed status, and delivered reminder deduplication keys.
- **`MainActivity` (`activities/MainActivity.java`):** Hosts `HomeFragment`, `CalendarFragment`, `PurchasesFragment`, and `SettingsFragment` via fragment `show`/`hide` transactions (`tab_0`..`tab_3`), prompts `BiometricPrompt` in `onResume()` when locked, routes the central `+` action to `AddPurchaseBottomSheet`, and drives the 5-position sliding capsule animation (`animatePillToPosition`) using a 520 ms phase-based `ValueAnimator` (`LinearInterpolator`, anticipation `0.00–0.12`, leading/trailing stretch `0.12–0.84` capped at `1.22x`, arrival compression `0.72–1.00`).
- **`OnboardingActivity` (`activities/OnboardingActivity.java`):** 3-page `ViewPager2` onboarding flow (`OnboardingPagerAdapter` / `OnboardingFragment`) marking onboarding complete in `AppPreferences` before launching `MainActivity`.

#### 2. Dashboards, Search & Library
- **`HomeFragment` & `HomeViewModel` (`fragments/HomeFragment.java`, `viewmodels/HomeViewModel.java`):** Switches dynamically between an empty-state view (animated `DottedArrowView` pointing toward bottom nav `+`) and populated dashboard (summary counts, contextual deadline subtitle, interactive 20-day `DeadlineRadarView` timeline with `<` / `>` cycling for same-day deadlines, top-3 Vault Ledger rows, and a theme-aware bottom fade scrim `setupBottomFadeScrim` over `home_bottom_fade`). Tapping any deadline card or ledger row opens `QuickPurchaseOverviewBottomSheet`.
- **`DeadlineRadarView` (`views/DeadlineRadarView.java`):** Custom `Canvas` view plotting unique upcoming dates along `[0..20]` days with proportional spacing (and minimum pixel separation to prevent overlap), stacked count badges (`count > 1`), progressive urgency coloring, and animated selection ring glide + haptic feedback (`HapticUtils.performLightTap`).
- **`PurchasesFragment` & `PurchaseLibraryAdapter` (`fragments/PurchasesFragment.java`, `adapters/PurchaseLibraryAdapter.java`):** Displays active purchases with horizontal filter chips (`All`, `Active Warranty`, `Expiring Soon`, `Category` popup) and sort menu (`Recent`, `Price ↓`, `Price ↑`, `Nearest Expiry`). Features a locked-bounds `GradientDrawable` top-right search capsule expanding right-to-left (`btnSearchHit`) into `SearchActivity`, and opens `QuickPurchaseOverviewBottomSheet.newLibraryInstance(this, id)`. `PurchaseLibraryAdapter.resolveCategoryIcon(category, productName)` maps product hints and categories to distinct Material vectors (`ic_smartphone`, `ic_chair`, `ic_mouse`, `ic_checkroom`, `ic_ac_unit`, `ic_laptop`, `ic_coffee_maker`, `ic_tv`, `ic_headphones`, `ic_speaker`, `ic_shopping_bag`).
- **`SearchActivity` & `SearchViewModel` (`activities/SearchActivity.java`, `viewmodels/SearchViewModel.java`):** Uses `Theme.PurchaseVault.SearchOverlay` (`windowIsTranslucent=true`) for synchronized right-to-left bar expansion + bottom-to-top body reveal (`startSynchronizedCapsuleReveal`) when launched from Purchases Library, or a `240 ms` reveal (`startTopDownRevealAnimation`) otherwise. Queries `PurchaseRepository.search(query)` case-insensitively across `product_name`, `seller`, and `invoice_number`, manages recent searches, and opens `QuickPurchaseOverviewBottomSheet` on result tap.

#### 3. Calendar & Deadline Tracking
- **`CalendarFragment` & `CalendarViewModel` (`fragments/CalendarFragment.java`, `viewmodels/CalendarViewModel.java`):** Renders a 7-column monthly grid (`CalendarDayAdapter`) with a single `32dp × 32dp` `calendar_selection_indicator` moving in 2D (`atan2(dy, dx)` rotation + `360 ms` squash-and-stretch `ValueAnimator`), merges `PurchaseRepository.getAllDeadlineEvents()` with `PublicHolidayRepository` entries into date dots and daily event bars (`CalendarEventAdapter`), lists 20-day upcoming deadlines (`CalendarUpcomingDeadlineAdapter`), and blends the scroll cutoff above the bottom nav via a 3-stop `GradientDrawable` bottom scrim (`setupBottomFadeScrim`).
- **`UpcomingDeadlinesActivity` & `UpcomingDeadlinesViewModel` (`activities/UpcomingDeadlinesActivity.java`, `viewmodels/UpcomingDeadlinesViewModel.java`):** Full list of non-completed deadlines within 20 days with All / Returns / Warranties chips; tapping any row opens `QuickPurchaseOverviewBottomSheet`.

#### 4. Purchase Workflow, Overview & Editing
- **`QuickPurchaseOverviewBottomSheet` (`fragments/QuickPurchaseOverviewBottomSheet.java`):** Shared modal displaying live Room-backed product metadata, warranty/return status, interactive `ChecklistItem` checkboxes (persisting immediately via `PurchaseRepository.saveOrUpdate`), notes, async attachment previews (`ReceiptImageUtils.decodeReceiptPreviewBitmap`), a top-right **Edit** icon (`btn_overview_edit`) shown *only* when opened via `newLibraryInstance` from `PurchasesFragment` on non-archived records, and **View Full Details** + **Delete Purchase** actions (with animated `RenderEffect` background blur on API 31+).
- **`PurchaseFlowActivity` & `PurchaseFlowViewModel` (`activities/PurchaseFlowActivity.java`, `viewmodels/PurchaseFlowViewModel.java`):** Hosts `PurchaseDetailsFragment` → `WarrantyReturnsFragment` → `PurchaseSummaryFragment` (or read-only mode via `createViewIntent`) → `PurchaseSavedFragment` (featuring `AnimatedCheckmarkView`), as well as `EditPurchaseFragment` (supporting full field updates, warranty/return toggles, checklist editing, archiving, and `DeletePurchaseDialogFragment`).
- **`ArchivedPurchasesActivity` (`activities/ArchivedPurchasesActivity.java`):** Lists archived Room purchases with unarchive actions and read-only `QuickPurchaseOverviewBottomSheet` inspection on tap.

#### 5. Scanner, Holidays, Notifications, Backup & Settings
- **`ReceiptScannerActivity` & `ReceiptImportActivity` & `OcrProcessor` & `ReceiptParser`:** CameraX capture, Photo Picker / SAF / `ACTION_SEND` intake, `ReceiptImportViewModel` rotation preservation, `OcrProcessor` single-frame or up-to-10-page PDF ML Kit recognition, and `ReceiptParser` regex extraction.
- **`PublicHolidayClient`, `IcsHolidayParser`, `PublicHolidayScheduler`, `PublicHolidaySyncWorker`:** Fetches the Indian Holidays `.ics` feed over HTTPS (15s timeouts, `NetworkType.CONNECTED` 3-day `WorkManager` schedule, max 2 retries), unfolds folded lines (`RFC 5545`), converts `YYYYMMDD` / `DATE-TIME` to `dd-MM-yyyy`, and replaces `public_holidays` records inside a Room `@Transaction` only if non-empty.
- **`ReminderScheduler` & `DeadlineReminderWorker`:** Daily `WorkManager` job inspecting `PurchaseRepository.getUpcomingDeadlines()` against configured thresholds, generating deduplication keys (`purchaseId|eventType|storageDate|thresholdDays`), posting `NotificationCompat` alerts with `TaskStackBuilder` deep-links, and pruning expired keys.
- **`BackupManager` & `SettingsFragment` (`storage/BackupManager.java`, `fragments/SettingsFragment.java`):** Exports/imports ZIP v2 (`manifest.json` + `attachments/`) via SAF, manages settings toggles (including a `520 ms` squash-and-stretch theme selector), and exposes data deletion & about/privacy dialogs.

### Database / Storage Schema

#### Room Database: `purchasevault.db` (`PurchaseDatabase`, Version `3`)
Migrations: `MIGRATION_1_2` creates `public_holidays` and its two indices; `MIGRATION_2_3` adds `checklist_json` (`TEXT NOT NULL DEFAULT ''`) to `purchases`.

**Table 1: `purchases` (`PurchaseEntity.java`)** — Indexed on `product_name`, `seller`, `invoice_number`, `is_archived`:

| Column | SQLite / Java Type | Constraints / Default | Purpose |
|---|---|---|---|
| `id` | `TEXT` (`String`) | `PRIMARY KEY`, `@NonNull` | UUID string identifier |
| `product_name` | `TEXT` (`String`) | `@NonNull`, Indexed | Product title |
| `category` | `TEXT` (`String`) | `@NonNull`, default `"Electronics"` | Category label |
| `seller` | `TEXT` (`String`) | `@NonNull`, Indexed | Store / merchant name |
| `purchase_date` | `TEXT` (`String`) | `@NonNull` | Storage date `dd-MM-yyyy` |
| `purchase_price` | `TEXT` (`String`) | `@NonNull` | Formatted INR currency string (e.g. `₹1,34,900`) |
| `invoice_number` | `TEXT` (`String`) | `@NonNull`, Indexed | Invoice / order reference |
| `notes` | `TEXT` (`String`) | `@NonNull` | User notes |
| `receipt_image_path` | `TEXT` (`String`) | Nullable | Internal file path to receipt JPG/PNG/PDF |
| `product_image_path` | `TEXT` (`String`) | Nullable | Internal file path to product photo |
| `has_warranty` | `INTEGER` (`boolean`) | `NOT NULL` | Warranty tracking enabled flag |
| `warranty_provider` | `TEXT` (`String`) | `@NonNull` | Warranty provider |
| `warranty_duration` | `TEXT` (`String`) | `@NonNull`, default `"12 months (1 year)"` | Human-readable warranty period |
| `warranty_start_date` | `TEXT` (`String`) | `@NonNull` | `dd-MM-yyyy` start date |
| `warranty_expiration_date` | `TEXT` (`String`) | `@NonNull` | `dd-MM-yyyy` expiration date |
| `has_return` | `INTEGER` (`boolean`) | `NOT NULL` | Return tracking enabled flag |
| `return_completed` | `INTEGER` (`boolean`) | `NOT NULL` | Whether return was completed/closed |
| `return_period` | `TEXT` (`String`) | `@NonNull`, default `"30 days"` | Return window label |
| `return_start_date` | `TEXT` (`String`) | `@NonNull` | `dd-MM-yyyy` start date |
| `return_deadline` | `TEXT` (`String`) | `@NonNull` | `dd-MM-yyyy` return cutoff date |
| `is_archived` | `INTEGER` (`boolean`) | `NOT NULL`, Indexed | Soft archive flag hiding from active views |
| `checklist_json` | `TEXT` (`String`) | `@NonNull`, default `""` | Pure-Java JSON array `[{"label":...,"checked":...}]` |
| `created_at` / `updated_at` | `INTEGER` (`long`) | `NOT NULL` | Epoch millisecond timestamps (`ORDER BY updated_at DESC`) |

**Table 2: `public_holidays` (`PublicHolidayEntity.java`)** — Indexed on `storage_date`, `source`:

| Column | SQLite / Java Type | Purpose |
|---|---|---|
| `id` | `TEXT` (`PRIMARY KEY`) | ICS `UID` or `storageDate|lowercase_title` fallback |
| `title` | `TEXT` | Holiday / observance name (`SUMMARY`) |
| `storage_date` | `TEXT` (Indexed) | Date formatted as `dd-MM-yyyy` |
| `category` | `TEXT` | `"Public holiday"` or `"Observance"` |
| `region` | `TEXT` | Region code (`"IN"`) |
| `source` | `TEXT` (Indexed) | Feed source ID (`"google_calendar_in_ics"`) |
| `updated_at` | `INTEGER` (`long`) | Sync timestamp (epoch ms) |

**Other Local Storage:**
- **Internal Attachments (`files/receipts/`):** JPEG/PNG/PDF files copied on import or capture; unreferenced files are deleted when purchases are deleted or overwritten via backup restore.
- **ZIP Backup v2 Format (`BackupManager`):** Contains `manifest.json` (`version: 2`, `createdAt`, `preferences`, `purchases` with `receiptEntry`/`productEntry` references) + `attachments/<filename>`.

### API Endpoints & Interfaces

PurchaseVault exposes **no backend REST/GraphQL server or CLI**. External communication and system contracts consist of one read-only HTTPS feed plus Android IPC/Intent contracts:

| Type | Endpoint / Contract | Parameters / MIME | Target Component | Description |
|---|---|---|---|---|
| **External HTTPS (`GET`)** | `https://calendar.google.com/calendar/ical/en.indian%23holiday%40group.v.calendar.google.com/public/basic.ics` | `Accept: text/calendar, text/plain` (15s timeout) | `PublicHolidayClient.fetchIndiaHolidays()` | Read-only Indian public holiday ICS feed cached locally via `PublicHolidaySyncWorker` |
| **Share Sheet Intent** | `android.intent.action.SEND` | `image/*`, `application/pdf` (`EXTRA_STREAM` / `ClipData`) | `ReceiptImportActivity` (`exported="true"`) | Receives shared invoices from external apps, extracts OCR, and opens `PurchaseFlowActivity` on a `MainActivity` back stack |
| **SAF / Picker Contracts** | `PickVisualMedia`, `ACTION_OPEN_DOCUMENT`, `CreateDocument` | `image/*`, `application/pdf`, `application/zip` | `ReceiptScannerActivity`, `ReceiptImportActivity`, `SettingsFragment` | Scoped file picking with persistable read permission checks and ZIP backup export/restore |
| **Gated Edit Factory** | `PurchaseFlowActivity.createLibraryEditIntent(PurchasesFragment, Context, String)` | Non-null `PurchasesFragment` + one-time `UUID` token | `PurchaseFlowActivity` -> `EditPurchaseFragment` | Exclusive authorized route to edit existing saved purchases |
| **Gated Overview Factory** | `QuickPurchaseOverviewBottomSheet.newLibraryInstance(PurchasesFragment, String)` | Non-null `PurchasesFragment` + one-time `UUID` token | `QuickPurchaseOverviewBottomSheet` | Shows top-right edit icon only when opened from active `PurchasesFragment` |
| **Read-Only View Factory** | `PurchaseFlowActivity.createViewIntent(Context, String)` | `purchaseId` string extra | `PurchaseSummaryFragment.newReadOnlyInstance()` | Read-only inspection launched from Quick Overview or notification tap |

---

## 4. Performance, Reliability & Code Quality Analysis

### Current Performance & Efficiency

- **Repository Caching & Query Behavior (`PurchaseRepository`):**
  - **Strengths:** Maintains synchronized in-memory lists (`cachedPurchases`, `cachedArchivedPurchases`) mirrored by eternal Room `LiveData` observers (`observeForever`), giving zero-latency main-thread reads (`getAll()`, `findById()`, `search()`) and optimistic UI updates in `saveOrUpdate()` and `deleteById()`. All Room writes run asynchronously on a single-threaded `dbExecutor`, preventing SQLite write lock contention.
  - **Hotspots:**
    - `PurchaseDao.search(query)` uses `LIKE '%' || :query || '%' COLLATE NOCASE`. Although `product_name`, `seller`, and `invoice_number` have `@Index` annotations, SQLite cannot use B-tree indices for leading-wildcard `LIKE` patterns, resulting in an `O(n)` full-table scan (same `O(n)` complexity as the main-thread `cachedPurchases` loop).
    - `HomeViewModel.rebuildDashboard()` and `CalendarViewModel.rebuildCalendar()` recompute derived lists on every `LiveData` emission (`O(P log P + D + H)`). `CalendarViewModel.rebuildCalendar()` rebuilds all ~42 `CalendarDayCell` objects and invokes `CalendarDayAdapter.notifyDataSetChanged()` on every single date tap, rather than diffing or updating only the two affected cells.
    - `getReferenceToday()` / `Calendar.getInstance()` allocations occur inside helper methods (`HomeViewModel.countActiveWarranties()`, `PurchasesFragment.applyFiltersAndSort()`), creating minor per-bind GC churn (still negligible for dozens/hundreds of purchases).
- **Bitmap, PDF & OCR Efficiency (`OcrProcessor`, `ReceiptImageUtils`, `QuickPurchaseOverviewBottomSheet`):**
  - `OcrProcessor` serializes OCR onto a single background `ExecutorService`, caps image decoding and `PdfRenderer` targets at `OCR_MAX_DIMENSION = 2048px` with `inSampleSize` power-of-2 downsampling (`calculateInSampleSize`), processes PDFs up to `MAX_PDF_PAGES = 10` sequentially, and immediately invokes `bitmap.recycle()` after each page so peak heap usage stays bounded.
  - Thumbnails in `EditPurchaseFragment`, `PurchaseDetailsFragment`, and `QuickPurchaseOverviewBottomSheet` load asynchronously via `ReceiptImageUtils.loadThumbnailAsync` (`2`-thread pool) using `WeakReference<ImageView>`, `isAttachedToWindow()`, and view tags to guard against stale recycled bindings and `OOM` on large photos.
- **UI Animation Efficiency:**
  - `PurchasesFragment`'s expanding search capsule and `SearchActivity`'s `startSynchronizedCapsuleReveal()` animate pre-allocated `GradientDrawable` bounds wrapped in a fixed-bounds `Drawable` plus GPU properties (`translationX`, `scaleX`, `scaleY`, `alpha`), eliminating per-frame `requestLayout()` passes.
  - `MainActivity`'s 5-tab capsule, `SettingsFragment`'s theme capsule, and `CalendarFragment`'s 2D date indicator mutate GPU translation/scale/rotation properties and respect `ValueAnimator.areAnimatorsEnabled()`. (Minor layout pass occurs once before animation starts if target `LayoutParams` dimensions change.)

### Error Handling & Security

- **Access Control & Edit Origin Enforcement:**
  - `PurchaseFlowActivity.createLibraryEditIntent` and `QuickPurchaseOverviewBottomSheet.newLibraryInstance` require both a `PurchasesFragment` caller reference and a single-use `UUID` static token validated once in `onCreate` and cleared immediately (`pendingAuthorizedToken = null`), preventing spoofed intent extras or unauthorized screens (Home, Calendar, Search, Archive, Notifications) from exposing `EditPurchaseFragment`. `EditPurchaseFragment.onViewCreated` double-checks `activity.isEditAuthorized()`.
- **Vault Privacy & System Integration:**
  - `MainActivity.onResume()` gates `mainRoot` visibility (`View.INVISIBLE`) behind `BiometricPrompt` (`BIOMETRIC_STRONG | BIOMETRIC_WEAK | DEVICE_CREDENTIAL`) when biometric lock is enabled and `PurchaseVaultApplication.isVaultUnlocked()` is false; `ActivityLifecycleCallbacks` resets `vaultUnlocked = false` when all non-reconfiguring activities stop and toggles `FLAG_SECURE`.
  - If `BiometricManager.canAuthenticate(...) != BIOMETRIC_SUCCESS` (e.g., user removes device PIN while enabled), `MainActivity.showBiometricUnlockPrompt()` fails *open* (`markVaultUnlocked()`) so users are not permanently locked out of local data.
- **Backup Security & Atomicity (`BackupManager`):**
  - Guards restore against **Zip Slip** directory traversal via `isUnsafeZipEntryName(...)` and canonical path verification (`destFile.getCanonicalPath().startsWith(stagingCanonical + File.separator)`), caps `manifest.json` reads at `MAX_MANIFEST_BYTES = 10 MB`, stages files in cache before running `PurchaseRepository.replaceAllAtomicallySync(...)` inside `purchaseDatabase.runInTransaction(...)`, rolls back newly copied attachments on failure, and only deletes prior attachments after DB commit succeeds.
- **I/O, Lifecycle & Worker Resilience:**
  - `PublicHolidaySyncWorker` wraps network fetch in `PublicHolidayRepository.syncNowBlocking()` with an `AtomicBoolean` lock, preserving previously cached holidays on failure and capping retries at `getRunAttemptCount() < 2`. `DeadlineReminderWorker` checks `POST_NOTIFICATIONS` permission on API 33+, catches exceptions with `Result.retry()`, and prunes stale reminder deduplication keys.
  - `ReceiptScannerActivity` handles denied/permanently-denied camera permissions with an explanatory fallback and releases CameraX bindings lifecycle-safely; `ReceiptImportActivity` checks `isCancelled(requestId)` via `AtomicInteger` generation counters to ignore stale callbacks.

### Testing & Maintainability

#### Existing Test Suite (Verified via `.\gradlew.bat testDebugUnitTest --rerun-tasks --no-daemon`)
All **8 JVM unit test classes (18 tests)** compile and pass with `0` failures, `0` errors, and `0` skipped tests; no `androidTest` instrumentation suites are currently implemented (`src/androidTest` does not exist):

| Test Class | Tests | Status | Verified Behavior |
|---|---|---|---|
| `ChecklistItemTest` | 2 | Pass | Pure-Java `ChecklistItem.toJson` / `fromJson` round-trip and null/empty/malformed handling |
| `DateCalcUtilsTest` | 5 | Pass | `dd-MM-yyyy` parsing, leap-year handling, month/day arithmetic, display formatting, day diffs |
| `DeadlineReminderKeyTest` | 2 | Pass | Notification deduplication key uniqueness across purchase ID, event type, date, and threshold |
| `IcsHolidayParserTest` | 2 | Pass | RFC 5545 folded-line unfolding, `Public holiday` vs `Observance` classification, UID deduplication |
| `PriceFormatUtilsTest` | 2 | Pass | Indian numbering commas (`₹1,09,990`, decimals) and non-digit edge cases |
| `PurchaseEntityMappingTest` | 1 | Pass | Full `PurchaseDraft` ↔ `PurchaseEntity` lossless round-trip mapping |
| `ReceiptParserTest` | 2 | Pass | OCR extraction of seller, last currency match, `dd/MM/yyyy` → `dd-MM-yyyy`, and invoice IDs |
| `UpcomingDeadlinesFilterTest` | 2 | Pass | Strict `0..20` calendar-day window excluding expired and completed deadlines |

#### Code Quality, Technical Debt & Optimization Opportunities
- **Duplicated Logic Across Screens:**
  - *Squash-and-stretch pill math:* Identical 4-phase anticipation/leading-trailing-edge/arrival formulas are implemented independently in `MainActivity.animatePillToPosition(...)` and `SettingsFragment.animateThemePillTo(...)` (and a rotated 2D variant in `CalendarFragment.positionSelectionIndicator(...)`). Extracting a shared `PillMotionHelper` / `SquashStretchAnimator` utility would eliminate duplication.
  - *Category icon resolution:* Similar `resolveCategoryIcon` switch/if chains exist separately in `HomeViewModel` and `PurchaseLibraryAdapter` (with only `PurchaseLibraryAdapter` incorporating product-name hints and the newer vector icons). Consolidating into one shared helper keeps Home, Library, and Search consistent.
- **Adapter Diffing (`DiffUtil` / `ListAdapter`):**
  - `PurchaseLibraryAdapter`, `CalendarDayAdapter`, `CalendarEventAdapter`, `CalendarUpcomingDeadlineAdapter`, and `SearchActivity`'s adapters use `notifyDataSetChanged()`. Adopting `DiffUtil` (especially in `CalendarDayAdapter` so date taps only rebind two cells) would avoid full-list rebinds during rapid typing or date selection.
- **Threading & Async Cleanup Consistency:**
  - `PurchaseRepository.saveOrUpdate()` returns immediately while `dbExecutor` writes asynchronously; rapid app process kill right after save could theoretically drop an unexecuted runnable, though normal Room persistence runs cleanly offline. Similarly, `PurchaseRepository` has a legacy `replaceAll(List<PurchaseDraft>)` method alongside the safer transactional `replaceAllAtomicallySync` used by `BackupManager`.
- **Untested UI & Device Workflows:**
  - CameraX capture, BiometricPrompt authentication, SAF file pickers, `PdfRenderer` OCR execution, WorkManager scheduling, and UI transition animations are not currently covered by Robolectric or Espresso instrumentation tests and rely on manual device/emulator testing.
