# PurchaseVault — Warranty & Purchase Record Tracker

**PurchaseVault** is an offline-first native Android application built with **Java** and **XML** to organize purchase records, receipts, warranties, return deadlines, and pre-return checklists in one place.

---

## Features

- **Home Dashboard (`HomeFragment`)**
  - Summary counters for total purchases, active warranties, and upcoming deadlines.
  - **Deadline Horizon (`DeadlineRadarView`)**: Interactive horizontal timeline plotting upcoming warranty expirations and return deadlines within the next 20 days.
  - **Vault Ledger**: Chronological list of recently added purchases with INR formatting (`PriceFormatUtils`).
  - **Empty State**: Animated dotted doodle guiding new users to the central `+` button.
- **Receipt Scanning & Multi-Page OCR**
  - **CameraX (`ReceiptScannerActivity`)**: Live rear-camera preview with flash/torch toggle and framing guide.
  - **File & Share Sheet Import (`ReceiptImportActivity`)**: Supports JPEG, PNG, and multi-page PDFs (up to 10 pages via `PdfRenderer`) from the Android Photo Picker, Storage Access Framework, or external **Share Sheet (`ACTION_SEND`)** intents.
  - **On-Device OCR (`OcrProcessor` + `ReceiptParser`)**: Bundled Google ML Kit Latin text recognition extracts product name, seller, date, price, and invoice number locally without any network call.
- **Purchase Management (`PurchaseFlowActivity`)**
  - Guided flow: **Purchase Details** → **Warranty & Returns** → **Summary** → **Saved**.
  - **Pre-Return / Claim Checklists (`ChecklistItem`)**: Per-purchase checklist items (with quick-add presets and custom items) persisted in Room and toggleable directly from the Quick Overview modal.
  - **Library-Only Edit Protection**: Editing existing purchases is exclusively gated through `PurchasesFragment` → `QuickPurchaseOverviewBottomSheet` → `EditPurchaseFragment`.
- **Purchases Library (`PurchasesFragment`)**
  - Filter chips (`All`, `Active Warranty`, `Expiring Soon`, `Category`) and sorting (`Recent`, `Price ↓`, `Price ↑`, `Nearest Expiry`).
  - Category-aware Material vector icons across all product categories.
  - **Expanding Search Capsule** transitioning seamlessly into `SearchActivity` (recent search history + live case-insensitive matching across product name, seller, and invoice number).
- **Calendar & Deadlines (`CalendarFragment`, `UpcomingDeadlinesActivity`)**
  - Interactive monthly calendar grid with a 2D direction-aware squash-and-stretch selection indicator.
  - Color-coded markers for warranties, return deadlines, completed returns, and cached public holidays.
- **Local Notifications, Security & Backups (`SettingsFragment`)**
  - Configurable return & warranty reminder intervals powered by `WorkManager` (`DeadlineReminderWorker`) with persistent deduplication.
  - **Biometric / Device Credential Lock** (`androidx.biometric`) and **Screen Privacy** (`FLAG_SECURE` to mask Recents previews and block screenshots).
  - **ZIP Backup & Restore (`BackupManager`)**: Exports and restores `manifest.json` (records, checklists, preferences) and receipt/product attachments via Storage Access Framework.
  - **Appearance**: Light, Dark, and Follow System themes with a shared squash-and-stretch selector pill.

---

## Tech Stack

| Component | Technology |
|---|---|
| Language & UI | Java 17, XML Layouts, ViewBinding |
| Design System | Material Components for Android (`1.12.0`), Soft Editorial Dark/Light Theme |
| Architecture | MVVM + Repository Pattern |
| Local Database | Room (`2.7.1`, SQLite) |
| Lifecycle | AndroidX ViewModel & LiveData (`2.8.7`) |
| Camera & OCR | CameraX (`1.4.2`), Google ML Kit Text Recognition (`16.0.1`) |
| Background Work | WorkManager (`2.10.0`) |
| Security | AndroidX Biometric (`1.1.0`), `FLAG_SECURE` |
| Build Config | AGP `9.4.1`, `minSdk 23`, `targetSdk 37`, `compileSdk 37` |

---

## System Architecture

PurchaseVault follows a single-source-of-truth **MVVM + Repository** architecture. No backend server, cloud database, or API keys are required.

```text
┌───────────────────────────────────────────────────────────────────────────┐
│                                 UI Layer                                  │
│  MainActivity (5-position sliding-pill nav)                               │
│   ├── HomeFragment ──────────► QuickPurchaseOverviewBottomSheet           │
│   ├── CalendarFragment ──────► QuickPurchaseOverviewBottomSheet           │
│   ├── PurchasesFragment ─────► QuickPurchaseOverviewBottomSheet ─► Edit   │
│   ├── SettingsFragment ──────► ArchivedPurchasesActivity / SAF Backup     │
│   └── AddPurchaseBottomSheet ► ReceiptScanner / ReceiptImport / Flow      │
│  SearchActivity (Recent Searches + Live Results)                          │
└───────────────────────────────┬───────────────────────────────────────────┘
                                │ observes LiveData / dispatches actions
┌───────────────────────────────▼───────────────────────────────────────────┐
│                             ViewModel Layer                               │
│  HomeViewModel · SearchViewModel · CalendarViewModel                      │
│  UpcomingDeadlinesViewModel · PurchaseFlowViewModel · ReceiptImportVM     │
└───────────────────────────────┬───────────────────────────────────────────┘
                                │
┌───────────────────────────────▼───────────────────────────────────────────┐
│                            Repository Layer                               │
│  PurchaseRepository (Single Source of Truth)                              │
│  PublicHolidayRepository (Cached ICS Holidays)                            │
└──────────┬──────────────────────────────┬─────────────────────────────────┘
           │                              │
┌──────────▼──────────────┐    ┌──────────▼─────────────────────────────────┐
│    Local Persistence    │    │         Background & Device Services       │
│  • PurchaseDatabase v3  │    │  • WorkManager: DeadlineReminderWorker     │
│    - purchases          │    │                 HolidaySyncWorker          │
│    - public_holidays    │    │  • CameraX + ML Kit OcrProcessor           │
│  • AppPreferences       │    │  • BiometricPrompt & FLAG_SECURE           │
│  • Internal Attachments │    │  • BackupManager (ZIP + manifest.json)     │
└─────────────────────────┘    └────────────────────────────────────────────┘
```

### Package Structure (`com.purchasevault.app`)

```text
com.purchasevault.app
├── activities       # MainActivity, OnboardingActivity, PurchaseFlowActivity,
│                    # ReceiptScannerActivity, ReceiptImportActivity, SearchActivity,
│                    # ArchivedPurchasesActivity, UpcomingDeadlinesActivity
├── adapters         # RecyclerView adapters for Home, Library, Calendar, Search, Onboarding
├── database         # PurchaseDatabase (v3 + migrations), DAOs (PurchaseDao, PublicHolidayDao),
│                    # Entities (PurchaseEntity, PublicHolidayEntity), DateConverters
├── fragments        # HomeFragment, CalendarFragment, PurchasesFragment, SettingsFragment,
│                    # PurchaseDetailsFragment, WarrantyReturnsFragment, PurchaseSummaryFragment,
│                    # PurchaseSavedFragment, EditPurchaseFragment, BottomSheets & Dialogs
├── holidays         # PublicHolidayClient, IcsHolidayParser, HolidaySyncWorker
├── models           # PurchaseDraft, ChecklistItem, DeadlineEvent, SearchPurchaseItem, etc.
├── notifications    # ReminderScheduler, DeadlineReminderWorker
├── preferences      # AppPreferences (settings, recent searches, reminder deduplication)
├── repositories     # PurchaseRepository, PublicHolidayRepository
├── scanner          # OcrProcessor, ReceiptParser
├── storage          # BackupManager (ZIP export/import)
├── utils            # DateCalcUtils, PriceFormatUtils, ReceiptImageUtils, HapticUtils
├── viewmodels       # ViewModels for Home, Search, Calendar, Deadlines, PurchaseFlow, Import
└── views            # DeadlineRadarView, AnimatedDottedArrowView
```

### Database Schema (`PurchaseDatabase`, Version 3)

- **`purchases`** (`PurchaseEntity`): Stores product metadata (`id`, `product_name`, `category`, `seller`, `purchase_date`, `purchase_price`, `invoice_number`, `notes`), attachment file paths (`receipt_image_path`, `product_image_path`), warranty fields (`has_warranty`, `warranty_provider`, `warranty_duration`, `warranty_start_date`, `warranty_expiration_date`), return fields (`has_return`, `return_completed`, `return_period`, `return_start_date`, `return_deadline`), `is_archived`, `checklist_json` (added in `MIGRATION_2_3`), and timestamps.
- **`public_holidays`** (`PublicHolidayEntity`): Caches parsed public holidays locally for offline calendar display.

---

## Endpoints & Integration Points

PurchaseVault has **no custom backend or REST API** — all purchase data, receipt images, OCR, reminders, and backups stay strictly on-device.

### 1. External Network Endpoint (Optional Cached Holiday Sync)

| Method | Endpoint | Purpose | Handler |
|---|---|---|---|
| `GET` | `https://calendar.google.com/calendar/ical/en.indian%23holiday%40group.v.calendar.google.com/public/basic.ics` | Fetches public holiday `.ics` feed in the background and caches events in Room (`public_holidays`) | `PublicHolidayClient` / `HolidaySyncWorker` / `IcsHolidayParser` |

### 2. Android System Entry Points & Intents

| Mechanism | Filter / Contract | Target | Purpose |
|---|---|---|---|
| Share Sheet (`ACTION_SEND`) | `image/*`, `application/pdf` | `ReceiptImportActivity` | One-tap receipt import from Gmail, WhatsApp, or Files into OCR |
| Photo Picker / SAF | `ACTION_OPEN_DOCUMENT`, `CreateDocument` | `ReceiptImportActivity`, `SettingsFragment` | Import receipt images/PDFs and export/restore `.zip` backups |
| WorkManager | Periodic background work | `DeadlineReminderWorker`, `HolidaySyncWorker` | Local deadline notifications and periodic holiday cache refresh |
| BiometricPrompt | `BIOMETRIC_STRONG \| BIOMETRIC_WEAK \| DEVICE_CREDENTIAL` | `MainActivity` | Optional vault unlock gate on app resume |

---

## Building & Running Tests

### Prerequisites
- Android Studio with JDK 17+ (or Android Studio's bundled JBR)
- Android SDK Platform 37

### Gradle Commands (Windows PowerShell)

```powershell
# Run local JVM unit tests
.\gradlew.bat testDebugUnitTest --no-daemon

# Build debug APK
.\gradlew.bat assembleDebug --no-daemon

# Install onto a connected device or emulator
.\gradlew.bat installDebug --no-daemon
```

### Unit Tests (`app/src/test/java/com/purchasevault/app/`)
- `ChecklistItemTest` — JSON serialization/deserialization and malformed input handling
- `DateCalcUtilsTest` — Storage/display date formatting and calendar-day difference calculations
- `DeadlineReminderKeyTest` — Notification deduplication key stability
- `IcsHolidayParserTest` — Public holiday `.ics` parsing
- `PriceFormatUtilsTest` — Indian numbering system comma & `₹` formatting
- `PurchaseEntityMappingTest` — `PurchaseDraft` ↔ `PurchaseEntity` mapping
- `ReceiptParserTest` — OCR receipt text extraction heuristics
- `UpcomingDeadlinesFilterTest` — Strict 20-day upcoming deadline filtering
