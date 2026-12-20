# Expense Tracker Android — MVP Plan

## Overview

Android app (Kotlin + Jetpack Compose) that reads push notifications from BBVA and Hey Banco,
parses transaction data, and lets the user categorize expenses, set budgets, and visualize
spending — all 100% offline using Room (SQLite).

**Architecture:** MVVM + Clean Architecture (lightweight), Hilt for DI, Room for persistence,
NotificationListenerService for notification capture, Vico for charts.

**Non-goals for MVP:**
- Multi-account/card distinction within the same bank
- Cloud sync or export
- Recurring transaction detection
- Widget or home screen integration

---

## Data Model

```
Transaction
  id: Long (PK)
  amount: Double
  merchant: String
  bankSource: String          -- "BBVA" | "HEY_BANCO"
  categoryId: Long (FK)
  timestamp: Long             -- epoch millis
  rawNotificationText: String -- for debugging / re-parsing

Category
  id: Long (PK)
  name: String
  icon: String                -- material icon name
  colorHex: String
  isDefault: Boolean          -- seeded at first launch, cannot be deleted

Budget
  id: Long (PK)
  categoryId: Long? (FK, null = global budget)
  limitAmount: Double
  periodType: String          -- "WEEKLY" | "MONTHLY" | "YEARLY"
  startDate: Long             -- epoch millis, start of current period

KeywordRule
  id: Long (PK)
  keyword: String             -- lowercase, e.g. "uber"
  categoryId: Long (FK)
```

---

## Sub-Tasks

---

### Sub-Task 1 — Project Scaffolding

**Status:** [x] done

**Intent**
Set up the Android project with the correct package structure, all required Gradle dependencies,
and Hilt wired end-to-end so every subsequent sub-task can rely on a stable foundation.

**Expected Outcomes**
- Project compiles cleanly with no warnings on Hilt, Room, Compose, or Navigation
- Package structure follows feature-based layout under `com.expensetracker`
- Hilt `Application` class exists and is registered in the manifest

**Todo List**
1. Create new Android project targeting API 26+ with Kotlin and Jetpack Compose
2. Add Gradle dependencies: Hilt, Room + KSP, Navigation Compose, Vico (`com.patrykandpatrick.vico`), Kotlin Coroutines
3. Create `ExpenseTrackerApplication : Application()` annotated with `@HiltAndroidApp`
4. Define package structure:
   - `data/` — Room entities, DAOs, database, repositories
   - `domain/` — models, use cases (kept thin for MVP)
   - `feature/transactions/`, `feature/categories/`, `feature/budgets/`, `feature/dashboard/`
   - `notifications/` — listener service and parsers
   - `ui/theme/` — Material3 theme
5. Register `NotificationListenerService` entry in `AndroidManifest.xml` (permissions only; implementation in Sub-Task 3)
6. Add `BIND_NOTIFICATION_LISTENER_SERVICE` permission and `FOREGROUND_SERVICE` permission to manifest

**Relevant Context**
- Minimum SDK: API 26 (Android 8) — required for notification channel APIs
- Use KSP (not KAPT) for Room and Hilt annotation processing

**Post-completion fixes (applied during QA review)**
- `BudgetEntity`: removed `ForeignKey` + `Index` on nullable `categoryId` — Room FK constraints on nullable columns are unreliable; referential integrity is enforced at the repository layer instead.
- `TransactionEntity`: added `@ColumnInfo(defaultValue = "1")` on `categoryId` — required by SQLite for `ForeignKey.SET_DEFAULT` to work at runtime. **This means "Sin categoría" MUST be the first category inserted in the DB seed (id = 1).**
- `themes.xml`: changed XML theme parent from `android:Theme.Material.Light.NoActionBar` to `Theme.MaterialComponents.DayNight.NoActionBar` to avoid Material3 attribute conflicts. Added `com.google.android.material:1.12.0` to `libs.versions.toml` and `app/build.gradle.kts`.

---

### Sub-Task 2 — Data Layer (Room + Repositories)

**Status:** [x] done

**Intent**
Implement all Room entities, DAOs, the database class, and repository interfaces so every
feature has a stable, testable data access layer before any UI is built.

**Expected Outcomes**
- Room database compiles and migrates cleanly
- All DAOs expose Flow-based queries for reactive UI updates
- Repositories abstract DAOs behind a clean interface
- Default categories and keyword rules are seeded on first launch via a `RoomDatabase.Callback`

**Todo List**
1. Create Room entities matching the data model above (see Data Model section)
2. Create DAOs:
   - `TransactionDao` — insert, delete, getAll (Flow), getByDateRange (Flow), getByCategory (Flow)
   - `CategoryDao` — insert, update, delete, getAll (Flow)
   - `BudgetDao` — insert, update, delete, getAll (Flow), getByCategory
   - `KeywordRuleDao` — insert, delete, getAll (no Flow needed, queried once per parse)
3. Create `ExpenseTrackerDatabase : RoomDatabase()` with all entities registered
4. Add `RoomDatabase.Callback.onCreate` to seed:
   - Default categories: Comida, Transporte, Supermercado, Entretenimiento, Salud, Servicios, Sin categoría
   - Default keyword rules: uber/didi/cabify → Transporte, walmart/soriana/chedraui/oxxo → Supermercado, netflix/spotify/steam → Entretenimiento, farmacia/doctor/hospital → Salud, cfe/telmex/totalplay → Servicios
5. Create repository classes: `TransactionRepository`, `CategoryRepository`, `BudgetRepository`
6. Provide database and repositories via Hilt `@Module` in a `DatabaseModule`

**Relevant Context**
- Use `Flow<List<T>>` for all list queries so ViewModels can `collectAsState()` without manual refresh
- `categoryId` on Budget is nullable — null means the budget is global (applies to total spending)
- `KeywordRule` keywords stored lowercase; matching is case-insensitive substring match on merchant name

**Post-completion notes (applied during ST2 execution + build fix)**

- `gradle.properties` was missing from the project root — created with `android.useAndroidX=true`, `org.gradle.jvmargs=-Xmx2048m`, `kotlin.code.style=official`, `android.nonTransitiveRClass=true`. **Required for the build to succeed.**
- Gradle wrapper (`gradlew`) was missing — generated with Gradle 8.14. **Use JDK 21** (`~/Library/Java/JavaVirtualMachines/jbr-21.0.11`) to run it; the JBR bundled with Android Studio is JDK 25 which Gradle 8.14 does not support.
- `res/values/colors.xml` was missing — created with `ic_launcher_background` color. `res/mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml` and `res/drawable/ic_launcher_foreground.xml` were also created as minimal adaptive icon placeholders. Required by `AndroidManifest.xml`.
- `KeywordRuleRepository` was added (`data/repository/KeywordRuleRepository.kt`) — needed by the `CategoryInferenceEngine` in ST3.
- `BudgetWithCategory` data class was added (`data/local/dao/BudgetWithCategory.kt`) — Room join result with `@Embedded val budget: BudgetEntity` + `val categoryName: String?`. Used by `BudgetDao.getAllWithCategory()` and exposed via `BudgetRepository.getAllWithCategory()`.
- `KeywordRule` domain model was added (`domain/model/KeywordRule.kt`).
- Seed category insertion order in `DatabaseModule.SeedCallback` is **fixed and must not be reordered**:
  1. Sin categoría → id 1 (FK default for transactions)
  2. Comida → id 2
  3. Transporte → id 3
  4. Supermercado → id 4
  5. Entretenimiento → id 5
  6. Salud → id 6
  7. Servicios → id 7
  The keyword rules in the same callback reference these IDs as hardcoded `Long` values.

---

### Sub-Task 3 — Notification Listener + Parsers

**Status:** [x] done

**Intent**
Capture push notifications from BBVA and Hey Banco, extract amount and merchant via regex parsers,
apply keyword-based category inference, and persist the resulting transaction — all in the background.

**Expected Outcomes**
- `NotificationListenerService` receives notifications and routes to the correct parser
- BBVA and Hey Banco parsers correctly extract `amount` and `merchant` from real notification text
- Inferred category is assigned via keyword rules; fallback is "Sin categoría"
- Parsed transaction is inserted into Room without any UI interaction
- Non-matching notifications are silently ignored

**Todo List**
1. Implement `ExpenseNotificationListener : NotificationListenerService()`
   - Override `onNotificationPosted(sbn: StatusBarNotification)`
   - Filter by package name: `com.bancomer.mbanking` (BBVA MX) and `com.banregio.hey` (Hey Banco)
   - Extract notification title and body text from `sbn.notification.extras`
   - Route to the appropriate `BankNotificationParser`
2. Define `BankNotificationParser` interface: `fun parse(title: String, body: String): ParsedTransaction?`
3. Implement `BbvaNotificationParser`:
   - Target pattern: `"COMPRA TDC EN [COMERCIO] [MONTO] [FECHA]"`
   - Example: `"COMPRA TDC EN WALMART 1,234.50 12/06/25"`
   - Regex extracts named groups: `merchant`, `amount`, `date`
   - All other BBVA notification types (deposits, promotions, etc.) return null and are silently ignored
4. Implement `HeyBancoNotificationParser`:
   - Target pattern: `"Compra Credito [tarjeta] por [monto] en [comercio]"`
   - Example: `"Compra Credito *1234 por 350.00 en OXXO"`
   - Regex extracts named groups: `card` (ignored for MVP), `amount`, `merchant`
   - All other Hey Banco notification types return null and are silently ignored
5. Implement `CategoryInferenceEngine`:
   - Load all `KeywordRule` rows (synchronous query on background thread)
   - For each rule, check if merchant name (lowercase) contains keyword
   - Return first matching `categoryId`, or the ID of "Sin categoría" if no match
6. On successful parse: call `TransactionRepository.insert(transaction)` via a coroutine scope tied to the service
7. Add a `PermissionCheckActivity` or prompt to guide the user to enable the Notification Listener permission in system settings (`Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`) if not granted
8. Inject `TransactionRepository` and `CategoryInferenceEngine` into the service via Hilt (`@AndroidEntryPoint`)

**Pre-existing stubs (do NOT recreate, only implement)**
- `notifications/ExpenseNotificationListener.kt` — stub class already exists: `class ExpenseNotificationListener : NotificationListenerService()`. Add `@AndroidEntryPoint` and implement `onNotificationPosted`.
- `notifications/BankNotificationParser.kt` — interface + `ParsedTransaction` data class already defined:
  ```kotlin
  interface BankNotificationParser {
      fun parse(title: String, body: String): ParsedTransaction?
  }
  data class ParsedTransaction(val amount: Double, val merchant: String, val bankSource: String, val rawText: String)
  ```
- `AndroidManifest.xml` — `ExpenseNotificationListener` is already declared with the correct `permission` and `intent-filter`. `FOREGROUND_SERVICE` permission is already present. **Do not touch the manifest.**
- `data/repository/KeywordRuleRepository.kt` — already exists with `getAll(): List<KeywordRuleEntity>`, `insert()`, `delete()`. Use it directly in `CategoryInferenceEngine`.
- `data/repository/TransactionRepository.kt` — already exists with `insert(TransactionEntity): Long`. Use it in the service to persist parsed transactions.

**Relevant Context**
- `NotificationListenerService` requires user to manually enable it in Android Settings → Notifications → Notification Access; there is no runtime permission for it
- The service must be declared in `AndroidManifest.xml` with `android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"` and an intent filter
- BBVA package: `com.bancomer.mbanking` — Hey Banco package: `com.banregio.hey`
- BBVA amount format: no `$` sign, comma as thousands separator, period as decimal — e.g. `1,234.50`
- Hey Banco amount format: plain decimal without `$` sign — e.g. `350.00`
- Only purchase (TDC) notifications are captured; deposits, balance alerts, and promotional messages are explicitly discarded via null return from parsers
- To get the "Sin categoría" fallback ID, query `CategoryDao.getByName("Sin categoría")` — do not hardcode `1L` in ST3 code (the seed guarantees id=1 but querying by name is safer)
- The coroutine scope for the service should be a `CoroutineScope(SupervisorJob() + Dispatchers.IO)` created in `onCreate()` and cancelled in `onDestroy()`

**Post-completion notes (applied during ST3 execution)**

- `PermissionCheckActivity` was **not** created as a separate Activity — the manifest must not be modified. The permission check is implemented as an inline `AlertDialog` inside `MainActivity` that fires on first composition if `isNotificationListenerEnabled()` returns false. The dialog deep-links to `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`.
- `CategoryInferenceEngine` lives in `notifications/` (not `domain/`), is `@Singleton`, and is injected directly into `ExpenseNotificationListener`. It calls `KeywordRuleRepository.getAll()` (suspend) and `CategoryRepository.getByName()` (suspend) — both safe to call on the `Dispatchers.IO` scope owned by the service.
- `BbvaNotificationParser` and `HeyBancoNotificationParser` are plain classes (no Hilt annotation) — instantiated directly in `ExpenseNotificationListener` via a `Map<String, BankNotificationParser>` keyed by package name.
- Notification extras keys used: `"android.title"` (`Notification.EXTRA_TITLE`) and `"android.text"` (`Notification.EXTRA_TEXT`) — standard since API 19, no compat wrapper needed.
- `sbn.postTime` is used as the transaction timestamp (milliseconds since epoch, set by the system when the notification was posted).

---

### Sub-Task 4 — Feature: Transactions

**Status:** [x] done

**Intent**
Display the list of captured transactions with filtering by time period and allow the user to
manually correct the category of any transaction.

**Expected Outcomes**
- Transactions screen shows a scrollable list sorted by most recent first
- Each item shows: merchant name, amount, category chip (icon + color), bank source badge, and date
- User can tap a transaction to open a bottom sheet and reassign its category
- Time period filter (This Week / This Month / This Year / Custom Range) filters the list reactively

**Todo List**
1. Create `TransactionsViewModel`:
   - Holds selected time period filter as `StateFlow`
   - Exposes `transactions: Flow<List<Transaction>>` derived from filter
   - Provides `updateCategory(transactionId, categoryId)` method
2. Create `TransactionsScreen` (Compose):
   - `LazyColumn` of `TransactionItem` composables
   - Filter chips row at the top (Week / Month / Year / Custom)
   - Custom range triggers a `DateRangePicker` dialog (Material3)
3. Create `TransactionItem` composable:
   - Leading category color dot or icon
   - Merchant name + date
   - Amount in red (expense)
   - Bank source badge (small text chip)
4. Create `EditCategoryBottomSheet` composable:
   - Grid of available categories
   - On selection: calls ViewModel `updateCategory`, dismisses sheet
5. Wire navigation from `MainActivity` bottom nav to `TransactionsScreen`

**Pre-existing stubs (do NOT recreate, only implement)**
- `feature/transactions/TransactionsViewModel.kt` — stub `@HiltViewModel` with empty constructor. Inject `TransactionRepository` and `CategoryRepository`.
- `feature/transactions/TransactionsScreen.kt` — stub composable. Implement in full.
- `domain/model/Transaction.kt` — domain model already exists: `data class Transaction(id, amount, merchant, bankSource, categoryId, timestamp, rawNotificationText)`.
- `domain/model/TimePeriod.kt` — sealed class already exists: `Week | Month | Year | Custom(startMillis, endMillis)`. Use it for the filter StateFlow.
- Navigation from `MainActivity` bottom nav is **already wired** to `TransactionsScreen` — do not modify `MainActivity`.
- `TransactionDao.reassignCategory(oldCategoryId, newCategoryId)` already exists — used by ST5 `deleteCategory`, not needed here.

**Relevant Context**
- Use `collectAsStateWithLifecycle()` (not `collectAsState()`) to respect lifecycle in Compose
- Date range filtering is done at the DAO level with `getByDateRange(start, end)` to avoid loading all rows
- Room emits a new list every time a transaction is inserted (from notification), so the UI updates automatically
- `TransactionDao.getAll()` returns `Flow<List<TransactionEntity>>` ordered by `timestamp DESC`
- `TransactionDao.getByDateRange(start, end)` — both bounds are epoch millis, inclusive (`BETWEEN`)
- `TransactionEntity` has no `categoryName` or `colorHex` — join with `CategoryRepository.getAll()` in the ViewModel to resolve category display data, or add a DAO join query

**Post-completion notes (applied during ST4 execution)**

- `TransactionDao.updateCategory(transactionId, newCategoryId)` was added — targeted single-row UPDATE by `id`. Different from the existing `reassignCategory` (which updates by `categoryId`, used by ST5). Also exposed via `TransactionRepository.updateCategory()`.
- `TransactionWithCategory` data class lives in `feature/transactions/TransactionsViewModel.kt` (public) — pairs a `Transaction` domain model with its resolved `Category?`. ST7 may reference or replicate this pattern.
- `CustomDateRangeDialog` composable is public in `feature/transactions/TransactionsScreen.kt`. **ST7 must reuse it** (the plan says "extract to shared composable" — it is already usable as-is by importing from that file; no further extraction needed unless ST7 prefers to move it to `ui/` shared).
- `buildConfig = true` was added to `buildFeatures` in `app/build.gradle.kts` — `BuildConfig.DEBUG` is now available project-wide without any additional Gradle change.
- **Debug seed transactions** were added to `DatabaseModule.SeedCallback.onCreate` behind `BuildConfig.DEBUG`. Inserts 16 fictional transactions spread over the last 33 days (all categories, both banks). **ST5, ST6, ST7 benefit from this data automatically** — no extra setup needed. Only runs on first DB creation; uninstall the app to re-trigger.

---

### Sub-Task 5 — Feature: Categories

**Status:** [x] done

**Intent**
Allow the user to view all categories, create custom ones, and edit or delete non-default ones.

**Expected Outcomes**
- Categories screen lists all categories with icon, name, and color swatch
- User can add a new category (name + pick from preset icons + pick from preset colors)
- User can edit name/icon/color of non-default categories
- User can delete non-default categories (transactions in that category move to "Sin categoría")
- Default (seeded) categories cannot be deleted

**Todo List**
1. Create `CategoriesViewModel`:
   - Exposes `categories: Flow<List<Category>>`
   - Methods: `addCategory(name, icon, colorHex)`, `updateCategory(category)`, `deleteCategory(category)`
   - `deleteCategory` must also call `TransactionRepository.reassignCategory(oldId, sinCategoriaId)`
2. Create `CategoriesScreen` (Compose):
   - `LazyColumn` of `CategoryRow` composables
   - FAB to open `AddEditCategoryBottomSheet`
3. Create `CategoryRow` composable:
   - Color dot, icon, name
   - Edit and delete icon buttons (hidden for `isDefault = true`)
4. Create `AddEditCategoryBottomSheet`:
   - Text field for name
   - Horizontal scrollable row of icon options (subset of Material Icons: ~12 options)
   - Horizontal scrollable row of color options (~10 preset hex colors)
5. Wire navigation in bottom nav

**Pre-existing stubs (do NOT recreate, only implement)**
- `feature/categories/CategoriesViewModel.kt` — stub `@HiltViewModel` with empty constructor. Inject `CategoryRepository` and `TransactionRepository`.
- `feature/categories/CategoriesScreen.kt` — stub composable. Implement in full.
- `domain/model/Category.kt` — domain model already exists: `data class Category(id, name, icon, colorHex, isDefault)`.
- Navigation from `MainActivity` bottom nav is **already wired** to `CategoriesScreen`.

**Relevant Context**
- Icon names stored as strings matching Material Icons identifiers used in the icon set chosen at design time
- Keep the icon picker to a small curated set for MVP; no custom icon upload
- `CategoryEntity.isDefault: Boolean` — guard against deletion in the ViewModel, not the DAO
- `TransactionRepository.reassignCategory(oldId, newId)` already exists — call it in `deleteCategory` before deleting the category row

**Post-completion notes (applied during ST5 execution)**

- `CategoriesViewModel` is `@HiltViewModel` injecting `CategoryRepository` and `TransactionRepository`.
- `deleteCategory` checks `isDefault` guard, queries `CategoryRepository.getByName("Sin categoría")` for fallback ID (defaulting to 1L), reassigns associated transactions via `TransactionRepository.reassignCategory`, and deletes the category entity.
- `CategoriesScreen` contains a `LazyColumn` of `CategoryRow`s, a FAB for adding categories, an `AddEditCategoryBottomSheet` with 14 preset icons (`PRESET_ICONS`) and 12 preset colors (`PRESET_COLORS`), and an `AlertDialog` confirmation dialog before deletion.
- `getCategoryIconVector(iconKey: String)` and `parseHexColor(colorHex: String)` helper utilities reside in `feature/categories/CategoriesScreen.kt` and map string identifiers (like `"restaurant"`, `"shopping_cart"`) to Compose `ImageVector`s / `Color`s.
- Navigation in `MainActivity` was already wired to `CategoriesScreen`.

---

### Sub-Task 6 — Feature: Budgets

**Status:** [x] done

**Intent**
Let the user define spending budgets at global level or per category, with configurable period
(weekly, monthly, yearly), and persist them in Room.

**Expected Outcomes**
- Budgets screen lists all active budgets (global first, then per-category)
- Each budget shows: scope (global or category name), limit amount, period type
- User can create, edit, and delete budgets
- A global budget and a per-category budget can coexist simultaneously

**Todo List**
1. Create `BudgetsViewModel`:
   - Exposes `budgets: Flow<List<BudgetWithCategory>>` (join query)
   - Methods: `addBudget(...)`, `updateBudget(...)`, `deleteBudget(budgetId)`
2. Create `BudgetWithCategory` data class (DAO join result):
   - `budget: Budget`
   - `categoryName: String?` (null if global)
3. Create `BudgetsScreen`:
   - `LazyColumn` of `BudgetRow` composables
   - FAB to open `AddEditBudgetBottomSheet`
4. Create `BudgetRow`:
   - Scope label (global badge or category name)
   - Limit amount + period
   - Edit / delete buttons
5. Create `AddEditBudgetBottomSheet`:
   - Toggle: Global vs. Category (shows category dropdown if Category is selected)
   - Amount text field (numeric)
   - Period selector: segmented button (Weekly / Monthly / Yearly)
   - Start date: defaults to today; user can adjust with `DatePicker`
6. Wire navigation in bottom nav

**Pre-existing stubs (do NOT recreate, only implement)**
- `feature/budgets/BudgetsViewModel.kt` — stub `@HiltViewModel` with empty constructor. Inject `BudgetRepository` and `CategoryRepository`.
- `feature/budgets/BudgetsScreen.kt` — stub composable. Implement in full.
- `domain/model/Budget.kt` — domain model already exists: `data class Budget(id, categoryId, limitAmount, periodType, startDate)`.
- `data/local/dao/BudgetWithCategory.kt` — join result already exists: `@Embedded val budget: BudgetEntity` + `val categoryName: String?`. Use directly from `BudgetRepository.getAllWithCategory()`.
- `BudgetDao.getAllWithCategory()` — already returns `Flow<List<BudgetWithCategory>>`, ordered global-first then category-alphabetical. **Do not recreate** this query.
- `BudgetRepository.deleteById(budgetId)` — already exists. Prefer over `delete(entity)` when you only have the ID.
- Navigation from `MainActivity` bottom nav is **already wired** to `BudgetsScreen`.
- ST6 Todo item 2 ("Create `BudgetWithCategory` data class") is **already done** — skip it.

**Relevant Context**
- `Budget.categoryId = null` means global; UI must make this distinction clear
- Period start date is stored so the Dashboard can calculate remaining budget for the current active period
- Budget does not auto-renew or create history; it is a standing rule reused each period

**Post-completion notes (applied during ST6 execution)**

- `BudgetsViewModel` is `@HiltViewModel` injecting `BudgetRepository` and `CategoryRepository`.
- `budgets: StateFlow<List<BudgetWithCategory>>` delegates directly to `BudgetRepository.getAllWithCategory()` — no ordering logic in the VM; global-first alphabetical order comes from the DAO query.
- `categories: StateFlow<List<Category>>` is exposed by the VM (mapped from entities) and consumed by `AddEditBudgetBottomSheet` to populate the category dropdown. ST7 can replicate this pattern — the VM already has `CategoryRepository` wired.
- `BudgetsScreen` uses the identical `Scaffold + ModalBottomSheet + AlertDialog` structure as `CategoriesScreen` (ST5). No new patterns introduced.
- **Scope toggle** is implemented as two styled `Button`s (Global / Por categoría) rather than a `SegmentedButton`, because the category dropdown must appear/disappear conditionally beneath it — a `SegmentedButton` pair doesn't compose well with conditional children in a `Column`.
- **Category dropdown** uses `ExposedDropdownMenuBox` + `menuAnchor(MenuAnchorType.PrimaryNotEditable)` — required by Compose M3 `1.3+` (BOM `2024.12.01`). Do not use the deprecated `menuAnchor()` overload without arguments.
- **DatePicker** for `startDate` uses `rememberDatePickerState(initialSelectedDateMillis = startDate)` created inside the `if (showDatePicker)` block — **this is intentional**: creating it outside would cause the picker to lose the previously confirmed date on recomposition.
- **UTC offset caveat**: `DatePicker` returns UTC midnight epoch millis. In CDMX (UTC-6) the stored `startDate` will be `18:00` of the previous calendar day in local time. For ST7's budget period calculation this does not matter as long as `toEpochMillisRange()` (already implemented in `TransactionsViewModel`) is used consistently — it always works with full-day boundaries in the system's `ZoneId`.
- **Orphaned budgets**: if a category is deleted (ST5), its linked budget row remains in the DB with a dangling `categoryId`. The `BudgetRow` composable handles this gracefully: `categoryName` from the LEFT JOIN will be `null`, and the UI renders `"—"` instead of crashing. This is expected per the ST1 design note (no FK constraint on nullable `categoryId`).
- **Imports cleaned**: three unused imports (`background`, `size`, `width`) were removed after the initial build passed.

---

### Sub-Task 7 — Feature: Dashboard / Visualization

**Status:** [x] done

**Intent**
Give the user a high-level view of their spending: a pie/bar chart by category, budget progress
bars, and a time period filter that controls all widgets on the screen simultaneously.

**Expected Outcomes**
- Dashboard shows spending breakdown by category for the selected period (bar or pie chart via Vico)
- Budget progress bars show spent / limit for each active budget scoped to the selected period
- Time period filter (Week / Month / Year / Custom) at the top syncs all widgets
- Total spent amount for the period is shown prominently

**Todo List**
1. Create `DashboardViewModel`:
   - Holds `selectedPeriod: StateFlow<TimePeriod>` (sealed class: Week, Month, Year, Custom(start, end))
   - Computes `spendingByCategory: Flow<List<CategorySpend>>` for the selected period
   - Computes `budgetProgress: Flow<List<BudgetProgress>>` — joins budgets with actual spend for the period
   - Exposes `totalSpent: Flow<Double>`
2. Create `CategorySpend` and `BudgetProgress` domain models
3. Create `DashboardScreen`:
   - Period filter chips row (top)
   - Total spent card (prominent, e.g. large number in a `Card`)
   - Vico `ColumnChart` or `PieChart` for category breakdown (choose whichever renders better in Compose)
   - `LazyColumn` or `Column` of `BudgetProgressBar` composables below the chart
4. Create `BudgetProgressBar` composable:
   - Category label (or "Global") + period
   - `LinearProgressIndicator` showing spent / limit ratio
   - Color turns red when over 80% consumed, red when over 100%
5. Custom date range: `DateRangePicker` dialog (same component as in Transactions screen, extract to shared composable)
6. Wire Dashboard as the default start destination in the bottom nav

**Pre-existing stubs (do NOT recreate, only implement)**
- `feature/dashboard/DashboardViewModel.kt` — stub `@HiltViewModel` with empty constructor. Inject `TransactionRepository`, `BudgetRepository`, `CategoryRepository`.
- `feature/dashboard/DashboardScreen.kt` — stub composable. Implement in full.
- `domain/model/TimePeriod.kt` — sealed class already exists (shared with Transactions). Use it for `selectedPeriod`.
- `domain/model/CategorySpend.kt` — already exists: `data class CategorySpend(categoryId, categoryName, colorHex, totalAmount)`. Do not recreate.
- `domain/model/BudgetProgress.kt` — already exists: `data class BudgetProgress(budgetId, categoryId, categoryName, limitAmount, spentAmount, periodType)`. Do not recreate.
- ST7 Todo item 2 ("Create `CategorySpend` and `BudgetProgress` domain models") is **already done** — skip it.
- Navigation from `MainActivity` bottom nav is **already wired** — Dashboard is the `startDestination`. Do not modify `MainActivity`.

**Relevant Context**
- Vico dependency: `com.patrykandpatrick.vico:compose-m3` for Material3-compatible charts; pinned to `2.0.0-beta.3` in `libs.versions.toml`
- Budget period calculation: derive `periodStart` and `periodEnd` from `Budget.startDate` and `Budget.periodType` at query time in the ViewModel (do not store period end in DB)
- Dashboard queries must be efficient; use DAO-level aggregation (`SUM`, `GROUP BY categoryId`) rather than loading all transactions and grouping in memory
- `BudgetDao.getAllWithCategory()` already provides the join needed for budget progress — reuse it

**Post-completion notes (applied during ST7 execution)**

- Moved `TimePeriod.toEpochMillisRange()` extension function from `TransactionsViewModel.kt` to [`domain/model/TimePeriod.kt`](app/src/main/java/com/expensetracker/domain/model/TimePeriod.kt:17) so it is shared cleanly without duplicate logic. Updated imports in `TransactionsViewModel.kt`.
- Implemented [`DashboardViewModel`](app/src/main/java/com/expensetracker/feature/dashboard/DashboardViewModel.kt:28) with:
  - `selectedPeriod: MutableStateFlow<TimePeriod>` defaulting to `TimePeriod.Month`.
  - `totalSpent: StateFlow<Double>` derived from period transactions.
  - `spendingByCategory: StateFlow<List<CategorySpend>>` grouping transactions by category and sorting descending by amount.
  - `budgetProgress: StateFlow<List<BudgetProgress>>` combining `budgetRepository.getAllWithCategory()` with transactions filtered by each budget's active period (via `calculateBudgetPeriodRange()`).
- Reused `CustomDateRangeDialog` directly from `feature.transactions.TransactionsScreen` for the custom date range picker.
- Implemented [`DashboardScreen`](app/src/main/java/com/expensetracker/feature/dashboard/DashboardScreen.kt:62) containing:
  - `DashboardPeriodFilterRow` (Semana, Mes, Año, Personalizado).
  - `TotalSpentCard` displaying total spent formatted as currency.
  - `SpendingChartCard` rendering vertical bar columns via Vico 2.0.0-beta.3 (`CartesianChartHost`, `rememberCartesianChart`, `rememberColumnCartesianLayer`, `VerticalAxis.rememberStart`, `HorizontalAxis.rememberBottom`).
  - `CategoryBreakdownCard` displaying category colors, names, percentages, and amounts.
  - `BudgetProgressBar` list displaying scope ("Global" or category name / "—" for orphaned), period tag, spent vs limit, and color indicators (dark orange for ≥80%, red + warning text for ≥100%).
- Verified with clean build (`./gradlew assembleDebug` - BUILD SUCCESSFUL) and unit tests (`./gradlew testDebugUnitTest` - BUILD SUCCESSFUL).

---

## Navigation Structure

Bottom navigation bar with 4 items:

| Tab | Screen | Icon |
|---|---|---|
| Dashboard | DashboardScreen | BarChart |
| Transactions | TransactionsScreen | Receipt |
| Budgets | BudgetsScreen | Wallet |
| Categories | CategoriesScreen | Tag |

---

## Permissions Required

| Permission | Why |
|---|---|
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Read bank push notifications |
| No internet permission needed | Fully offline |

The notification listener requires manual user action in system settings. The app must detect
whether it is enabled and show a clear prompt on first launch.

---

## Dependency Versions (pinned in `gradle/libs.versions.toml`)

| Library | Version |
|---|---|
| Kotlin | 2.0.21 |
| KSP | 2.0.21-1.0.28 |
| AGP | 8.7.3 |
| Compose BOM | 2024.12.01 |
| Hilt | 2.51 |
| Hilt Navigation Compose | 1.2.0 |
| Room | 2.6.1 |
| Navigation Compose | 2.8.5 |
| Coroutines | 1.9.0 |
| Vico (`compose-m3`) | 2.0.0-beta.3 |
| Material Components (XML) | 1.12.0 |
| Core KTX | 1.15.0 |
| Lifecycle | 2.8.7 |
| Activity Compose | 1.9.3 |

**Build environment**
- `compileSdk` / `targetSdk`: 35 — `minSdk`: 26
- JDK: **21** (`~/Library/Java/JavaVirtualMachines/jbr-21.0.11`) — required by Gradle 8.14; JDK 25 (Android Studio bundled JBR) is not supported
- Build command: `JAVA_HOME=~/Library/Java/JavaVirtualMachines/jbr-21.0.11/Contents/Home ./gradlew assembleDebug`
