# PurchaseVault

Offline-first Android app for tracking purchases, scanned receipts, warranties, and return deadlines in Java and XML.

---

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="docs/screenshots/splash.png" width="190" alt="Launch Screen" /><br />
      <sub><b>Launch Screen</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/home-dashboard.png" width="190" alt="Home Dashboard" /><br />
      <sub><b>Home Dashboard</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/purchase-library.png" width="190" alt="Purchase Library" /><br />
      <sub><b>Purchase Library</b></sub>
    </td>
    <td align="center">
      <img src="docs/screenshots/add-purchase.png" width="190" alt="Add Purchase Sheet" /><br />
      <sub><b>Add Purchase</b></sub>
    </td>
  </tr>
</table>

---

## What It Does

- **Home Dashboard (`HomeFragment`)**
  - Displays total purchases, active warranties, and upcoming deadline counts.
  - **Deadline Horizon (`DeadlineRadarView`)** plots warranties and return windows due within the next 20 days.
  - **Vault Ledger** lists recent purchases formatted in INR (`PriceFormatUtils`).
- **Receipt Capture & Multi-Page OCR**
  - Scan receipts directly using **CameraX** (`ReceiptScannerActivity`).
  - Import JPEG, PNG, or multi-page PDF files (up to 10 pages via `PdfRenderer`) from the Photo Picker, SAF, or Android's Share Sheet (`ACTION_SEND`).
  - Extract store, product, date, total, and invoice numbers on-device via **ML Kit Text Recognition** (`OcrProcessor`, `ReceiptParser`).
- **Purchase Library & Search**
  - Filter active records by **All**, **Active Warranty**, **Expiring Soon**, or **Category**.
  - Sort by **Recent**, **Price (High/Low)**, or **Nearest Expiry**.
  - Search across product names, sellers, and invoice numbers (`SearchActivity`) with persistent recent queries.
- **Calendar & Reminders**
  - Monthly calendar with a 2D animated selection indicator and markers for warranties, returns, completed items, and public holidays.
  - Periodic `WorkManager` reminders (`DeadlineReminderWorker`) with configurable lead days and deduplication.
- **Overview, Editing & Checklists**
  - Tapping any purchase across Home, Calendar, Search, Library, or Archive opens `QuickPurchaseOverviewBottomSheet`.
  - Track per-purchase pre-return or claim prerequisites (`ChecklistItem`) directly in Room.
  - Editing (`EditPurchaseFragment`) is gated to active items opened from `PurchasesFragment`.
- **Privacy & Backups**
  - Optional **Biometric / Device Credential Lock** (`BiometricPrompt`) and **Screen Privacy** (`FLAG_SECURE`).
  - Export and restore full `.zip` archives (`manifest.json` + attachments) through Storage Access Framework (`BackupManager`).

---

## Tech Stack

| Area | Choice | Version / SDK |
|---|---|---|
| Language & UI | Java, XML, ViewBinding | Java 17 |
| Design | Material Components | `1.12.0` |
| Architecture | MVVM + Repository | Lifecycle `2.8.7` |
| Persistence | Room (SQLite) | `2.7.1` |
| Camera & OCR | CameraX, ML Kit Latin OCR | `1.4.2` / `16.0.1` |
| Background Jobs | WorkManager | `2.10.0` |
| Authentication | AndroidX Biometric | `1.1.0` |
| Build Config | AGP `9.4.1` | `minSdk 23` · `targetSdk 37` |

---

## System Architecture

PurchaseVault stores all user data on-device behind a single `PurchaseRepository`. No backend server, cloud database, or API key is used.

```text
UI (Activities / Fragments / BottomSheets)
   │  observes LiveData
   ▼
ViewModels (Home · Search · Calendar · Deadlines · PurchaseFlow · ReceiptImport)
   │
   ▼
Repositories (PurchaseRepository · PublicHolidayRepository)
   ├──► Room DB v3 (purchases · public_holidays)
   ├──► Internal File Storage (receipt & product attachments)
   ├──► AppPreferences (SharedPreferences)
   └──► WorkManager (DeadlineReminderWorker · HolidaySyncWorker)
```

### Package Layout (`com.purchasevault.app`)

| Package | Responsibility |
|---|---|
| `activities` | `MainActivity`, `OnboardingActivity`, `PurchaseFlowActivity`, `ReceiptScannerActivity`, `ReceiptImportActivity`, `SearchActivity`, `ArchivedPurchasesActivity`, `UpcomingDeadlinesActivity` |
| `adapters` | RecyclerView adapters for Home, Library, Calendar, Search, and Onboarding |
| `database` | `PurchaseDatabase` (v3), `PurchaseDao`, `PublicHolidayDao`, `PurchaseEntity`, `PublicHolidayEntity`, `DateConverters` |
| `fragments` | Main tabs, purchase flow steps, `QuickPurchaseOverviewBottomSheet`, `AddPurchaseBottomSheet`, `DeletePurchaseDialogFragment` |
| `holidays` | `PublicHolidayClient`, `IcsHolidayParser`, `HolidaySyncWorker` |
| `models` | `PurchaseDraft`, `ChecklistItem`, `DeadlineEvent`, `SearchPurchaseItem`, `ImportedReceiptFile` |
| `notifications` | `ReminderScheduler`, `DeadlineReminderWorker` |
| `preferences` | `AppPreferences` (theme, security toggles, reminder lead days, recent searches, reminder keys) |
| `repositories` | `PurchaseRepository`, `PublicHolidayRepository` |
| `scanner` | `OcrProcessor`, `ReceiptParser` |
| `storage` | `BackupManager` (ZIP export/restore) |
| `utils` | `DateCalcUtils`, `PriceFormatUtils`, `ReceiptImageUtils`, `HapticUtils` |
| `viewmodels` | Screen-scoped and flow-scoped `ViewModel` classes |
| `views` | `DeadlineRadarView`, `AnimatedDottedArrowView` |

### Room Database (`PurchaseDatabase`, v3)

| Table | Entity | Key Fields |
|---|---|---|
| `purchases` | `PurchaseEntity` | `id`, `product_name`, `category`, `seller`, `purchase_date`, `purchase_price`, `invoice_number`, `notes`, `receipt_image_path`, `product_image_path`, warranty/return flags & dates, `is_archived`, `checklist_json` (`MIGRATION_2_3`), timestamps |
| `public_holidays` | `PublicHolidayEntity` | Cached holiday dates and titles for offline Calendar display |

---

## Endpoints & System Integrations

### External Endpoint (Read-Only, Cached Locally)

| Method | URL | Purpose | Components |
|---|---|---|---|
| `GET` | `https://calendar.google.com/calendar/ical/en.indian%23holiday%40group.v.calendar.google.com/public/basic.ics` | Syncs Indian public holidays into Room (`public_holidays`) | `PublicHolidayClient`, `HolidaySyncWorker`, `IcsHolidayParser` |

### Android Intents & Background Entry Points

| Entry Point | Contract / Filter | Target | Purpose |
|---|---|---|---|
| Share Sheet | `ACTION_SEND` (`image/*`, `application/pdf`) | `ReceiptImportActivity` | Share receipts directly from external apps into OCR |
| Storage Access | Photo Picker, `ACTION_OPEN_DOCUMENT`, `CreateDocument` | `ReceiptImportActivity`, `SettingsFragment` | Import images/PDFs and export/restore `.zip` backups |
| Background Work | `WorkManager` periodic tasks | `DeadlineReminderWorker`, `HolidaySyncWorker` | Local deadline alerts and holiday cache updates |
| Security Gate | `BiometricPrompt` (`BIOMETRIC_STRONG \| WEAK \| DEVICE_CREDENTIAL`) | `MainActivity` | Optional lock screen on app resume |

---

## Build & Testing

### Commands

```powershell
# Run JVM unit tests
.\gradlew.bat testDebugUnitTest --no-daemon

# Build debug APK
.\gradlew.bat assembleDebug --no-daemon

# Install on a connected device or emulator
.\gradlew.bat installDebug --no-daemon
```

### Unit Test Suite (`app/src/test/java/com/purchasevault/app/`)

| Test Class | Coverage |
|---|---|
| `ChecklistItemTest` | Checklist JSON round-trip and malformed input handling |
| `DateCalcUtilsTest` | `dd-MM-yyyy` storage parsing, display formatting, and day offsets |
| `DeadlineReminderKeyTest` | Reminder deduplication key stability |
| `IcsHolidayParserTest` | `.ics` holiday feed parsing |
| `PriceFormatUtilsTest` | Indian numbering format and `₹` prefixing |
| `PurchaseEntityMappingTest` | `PurchaseDraft` ↔ `PurchaseEntity` conversion |
| `ReceiptParserTest` | OCR text extraction heuristics |
| `UpcomingDeadlinesFilterTest` | 20-day upcoming deadline window filtering |
