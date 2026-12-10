# Ledgerly — Commit Log and Feature Ideas

This file records every commit in the repository. It also holds a list of possible new features, found by research.

- **Repository:** Ledgerly — UPI Expense Tracker (Android, Jetpack Compose)
- **Total commits:** 21
- **First commit:** 2026-12-02
- **Last commit:** 2026-12-06
- **Branch:** current local branch

The details below come from the commit message and the list of files in each commit. `git log --name-status` gives the same data.

---

## 1. Quick Overview

| # | Hash | Date | Type | Commit message |
|---|------|------|------|----------------|
| 1 | `15fec01` | 2026-12-02 16:06 | chore | initialize project config, docs, and resources |
| 2 | `ea1c912` | 2026-12-02 16:06 | feat | add domain contracts, Room/fake repositories, parsers, and unit tests |
| 3 | `738b7f5` | 2026-12-02 16:06 | feat(ui) | add Material 3 theme, shared components, navigation, and core tabs |
| 4 | `e346877` | 2026-12-02 16:06 | feat(ui) | Add Transaction and Transactions screens with Compose UI tests |
| 5 | `06c5da5` | 2026-12-02 16:06 | feat(ui) | 3-step Onboarding flow with SMS and notification permissions |
| 6 | `cbb7cb1` | 2026-12-03 14:47 | chore | update build config, gradle wrapper, and app resources |
| 7 | `d80e22d` | 2026-12-03 14:47 | feat | add GetAnalyticsSummary, CategorizerEngine, MerchantRuleRepository, and tests |
| 8 | `90c25de` | 2026-12-03 14:47 | feat(ui) | category picker bottom sheet, Categories & Rules screen, rule-save snackbar |
| 9 | `4b41a9d` | 2026-12-03 14:47 | feat(ui) | Home and Analytics screens with charts and domain analytics |
| 10 | `7d639da` | 2026-12-04 12:44 | feat | add AppLockManager, BudgetProgress, UPI app parsers, and unit tests |
| 11 | `2b9bb04` | 2026-12-04 12:44 | feat(ui) | Budgets screen with progress thresholds and add/edit bottom sheet |
| 12 | `8be485d` | 2026-12-04 12:44 | feat(ui) | Lock screen with BiometricPrompt, PIN fallback, and 30s timeout |
| 13 | `a413ea5` | 2026-12-04 12:45 | feat(ui) | Settings screen, theme/lock wiring, and navigation |
| 14 | `f10aa13` | 2026-12-05 12:36 | chore | add CI workflow, detekt config, and update build.gradle.kts |
| 15 | `b1af1b5` | 2026-12-05 12:36 | feat | add CSV import/export and PDF export data, domain, and tests |
| 16 | `c860216` | 2026-12-05 12:36 | feat(ui) | CSV import wizard, CSV/PDF export UI, and UI tests |
| 17 | `ac6c5a0` | 2026-12-05 12:41 | chore | remove CI workflows and detekt config |
| 18 | `7987401` | 2026-12-06 19:50 | chore | update namespace to com.user.ledgerly, manifest, build config, and docs |
| 19 | `7f56b10` | 2026-12-06 19:50 | feat(ui) | audit screens against Stitch, fix dark mode/200% scale, rename package |
| 20 | `4fc411e` | 2026-12-06 19:50 | refactor | rename backend packages to com.user.ledgerly and fix repository/parser issues |
| 21 | `0f4fe70` | 2026-12-06 19:50 | test | move unit and instrumentation tests to com.user.ledgerly |

**Work phases**

| Phase | Commits | What happened |
|-------|---------|---------------|
| Foundation | 1–5 | Project setup, full data/domain layer, theme and first screens |
| Analytics and categories | 6–9 | Build fixes, analytics use case, categorizer, category and rule screens |
| Budgets and lock | 10–13 | App lock, budgets, settings screen |
| Import and export | 14–17 | CI added and removed, CSV/PDF import and export |
| Package rename and audit | 18–21 | Namespace move to `com.user.ledgerly`, Stitch design audit, test move |

---

## 2. Commit Details

### 1. `15fec01` — Initialize project config, docs, and resources
**Date:** 2026-12-02 16:06 · **Size:** 18 files, +1802 lines

You started the project with no app code. This commit holds the skeleton only.

- Added Gradle setup: root `build.gradle.kts`, `settings.gradle.kts`, `app/build.gradle.kts`, `gradle.properties`, wrapper scripts, `proguard-rules.pro`.
- Added `AGENTS.md` and `CLAUDE.md` — the frontend rules for the agent: UI folders only, Material 3, money in paise, Indian number grouping, loading/empty/error states, no new dependencies without approval.
- Added `DESIGN.md` — the design source of truth. It has the 10 Stitch screens, the light and dark color tokens, and the semantic roles for credit, debit and budget warning.
- Added `docs/CONTRACT.md` — the domain contract: models, repository interfaces, use cases, money handling.
- Added base resources: colors, strings, themes, backup and data-extraction rules, manifest.
- Nothing built yet.

### 2. `ea1c912` — Domain contracts, Room/fake repositories, parsers, and unit tests
**Date:** 2026-12-02 16:06 · **Size:** 87 files, +9383 lines

This is the biggest commit. It gave the app its full data and domain layer.

- **Room database:** `AppDatabase`, entities and DAOs for `Transaction`, `Account`, `Category`, `Budget`, `MerchantRule`. Type converters in `data/util/Converters.kt`.
- **Repositories:** real implementations (`TransactionRepositoryImpl`, `CategoryRepositoryImpl`, `BudgetRepositoryImpl`, `MerchantRuleRepositoryImpl`, `AccountRepository`) plus fake versions for previews and tests.
- **Domain layer:** models (`Transaction`, `Category`, `Budget`, `Account`, `Insight`, `MerchantTotal`, `CategoryTotal`, `MonthSummary`), enums/interfaces, and use cases: `AddTransaction`, `UpdateTransaction`, `DeleteTransaction`, `ObserveTransactions`, `ObserveBudgets`, `ObserveInsights`, `ObserveMonthSummary`, `SetBudget`, `ScanInboxUseCase`, `ImportTransactions`, `ExportTransactions`.
- **Capture:** `SmsReceiver`, `UpiNotificationListener`, `RealCaptureRepository`, `BankSmsParser`.
- **Parsers:** one file per bank — HDFC, ICICI, SBI, Axis, Kotak — plus `GenericUpiParser`, a common `UpiParser` base and `ParserManager`.
- **Categorizer:** first version of `TransactionCategorizer` (keyword rules).
- **Worker:** `TransactionProcessWorker` for background processing.
- **Hilt setup:** `AppModule`, `CaptureModule`, `FakeModule`, `RealRepositoryModule`, `RepositorySelectorModule` (switch between real and fake data).
- **Tests:** DAO tests, repository tests, parser tests, use case tests, a fake-repository test, and `FixtureParseRateTest` with sample SMS fixtures.
- **App class:** `LedgerlyApplication` for Hilt.

### 3. `738b7f5` — Material 3 theme, shared components, navigation, and core tabs
**Date:** 2026-12-02 16:06 · **Size:** 18 files, +2422 lines

The first UI commit. It created the visual system and the app shell.

- **Theme:** `Color.kt` (all DESIGN.md tokens), `Type.kt`, `Shape.kt`, `Theme.kt` — light and dark schemes plus custom `LedgerlyTheme` accessors.
- **Shared components:** `AmountText` (paise to Indian-grouped rupees), `BudgetProgressBar`, `CategoryIcon`, `EmptyState`, `SummaryCard`, `TransactionRow`.
- **Navigation:** `MainActivity`, `NavGraph` with the bottom-bar tabs.
- **Screens:** first versions of `HomeScreen`/`HomeViewModel`, `AnalyticsScreen`/`AnalyticsViewModel`, `SettingsScreen`/`SettingsViewModel` (mostly placeholders at this point).

### 4. `e346877` — Add Transaction and Transactions screens with Compose UI tests
**Date:** 2026-12-02 16:06 · **Size:** 5 files, +2164 lines

You built the two main money-entry screens.

- `AddTransactionScreen` and `AddTransactionViewModel` — amount entry, category selection, notes, date, save.
- `TransactionsScreen` and `TransactionsViewModel` — list of transactions, search, filters, delete.
- `AddTransactionScreenTest` — Compose UI test for the add flow.

### 5. `06c5da5` — 3-step Onboarding with SMS and notification permissions
**Date:** 2026-12-02 16:06 · **Size:** 3 files, +1053 lines

The first-run experience.

- `OnboardingScreen` and `OnboardingViewModel` — three steps: welcome, SMS capture permission, notification access.
- Permission requests for `RECEIVE_SMS` and `READ_SMS`, and the notification-listener settings jump.
- Saves `isOnboardingCompleted` so the flow shows only once.
- `OnboardingScreenTest` UI test.

### 6. `cbb7cb1` — Build config, gradle wrapper, and app resources
**Date:** 2026-12-03 14:47 · **Size:** 9 files, +39/−18 lines

Small fix commit.

- Fixed `app/build.gradle.kts` and the manifest.
- Added the adaptive launcher icon (`ic_launcher_foreground.xml`, `mipmap-anydpi-v26/ic_launcher.xml`, `ic_launcher_round.xml`).
- Touched `colors.xml` and `themes.xml`.
- Added `gradle-wrapper.jar` and `gradle-wrapper.properties` so the wrapper works on other machines.

### 7. `d80e22d` — GetAnalyticsSummary, CategorizerEngine, MerchantRuleRepository, and tests
**Date:** 2026-12-03 14:47 · **Size:** 19 files, +1426/−21 lines

This commit made analytics and automatic categories real.

- Added `AnalyticsSummary` model and `GetAnalyticsSummary` use case. Extended `TransactionDao` and `TransactionRepository` with the queries it needs.
- Added `CategorizerEngine` — a stronger categorizer. It merges merchant rules, keyword rules and user rules.
- Added `MerchantRuleRepository` interface, wired into the DI modules.
- Updated all six bank parsers and `GenericUpiParser` (accuracy fixes).
- Updated `TransactionProcessWorker` to run the new categorizer.
- Added `CategorizerEngineTest` and `GetAnalyticsSummaryTest`.
- Updated `FakeCategoryRepository` for the new interface.

### 8. `90c25de` — Category picker bottom sheet, Categories & Rules screen, rule-save snackbar
**Date:** 2026-12-03 14:47 · **Size:** 6 files, +1179/−5 lines

You made categories editable from the UI.

- New `CategoryPickerBottomSheet` component — shared picker for any screen.
- New `CategoriesAndRulesScreen` and `CategoriesAndRulesViewModel` — list categories, add and edit them, manage merchant rules.
- `TransactionsScreen` and its ViewModel: tap a transaction to change its category, and save a merchant rule from it. A snackbar confirms the rule save.
- `SettingsScreen`: link to the new Categories & Rules screen.

### 9. `4b41a9d` — Home and Analytics screens with charts and domain analytics
**Date:** 2026-12-03 14:47 · **Size:** 5 files, +1297/−180 lines

The dashboard and analytics became real screens.

- `HomeScreen`/`HomeViewModel`: month summary card, budget progress, recent transactions, insight cards.
- `AnalyticsScreen`/`AnalyticsViewModel`: category breakdown chart, merchant list, month totals from `GetAnalyticsSummary`.
- `NavGraph`: connected Home to Transactions, Budgets and Add Transaction. Added the FAB.

### 10. `7d639da` — AppLockManager, BudgetProgress, UPI app parsers, and unit tests
**Date:** 2026-12-04 12:44 · **Size:** 22 files, +1926/−13 lines

Security, budget math and three more capture sources.

- **App lock:** `AppLockManager` (data layer plus `domain/enums` interface), `FakeAppLockManager`, PIN and biometric settings storage, unit tests.
- **Budgets:** new `BudgetProgress` model (percent used, remaining, warning state) with `BudgetProgressTest`, updated `BudgetRepositoryImpl` and interface, and `BudgetWorker` for background budget checks.
- **Parsers:** added `GooglePayParser`, `PhonePeParser`, `PaytmParser` and registered them in `ParserManager`. Updated `UpiNotificationListener`.
- **Tests:** `NotificationParserTest`, `DedupeLogicTest`, `BudgetRepositoryTest`.
- Added a budget vector icon (`ic_budget.xml`).

### 11. `2b9bb04` — Budgets screen with progress thresholds and add/edit sheet
**Date:** 2026-12-04 12:44 · **Size:** 4 files, +1228/−1 lines

The budget feature got its screen.

- New `BudgetsScreen` and `BudgetsViewModel` — one card per category budget with a progress bar.
- Color thresholds: normal, warning (near limit), and over budget.
- Add/edit budget bottom sheet with amount keypad and category picker.
- `HomeScreen`: shows the top budget cards.
- `BudgetsScreenTest` UI test.

### 12. `8be485d` — Lock screen with BiometricPrompt, PIN fallback, and 30s timeout
**Date:** 2026-12-04 12:44 · **Size:** 5 files, +945 lines

The app-lock UI.

- `LockScreen` and `LockViewModel` — biometric prompt and a PIN keypad fallback.
- `AppLockCoordinator` — decides when the lock is needed, with a 30-second grace period after the app goes to the background.
- Tests: `LockScreenTest` (UI) and `AppLockCoordinatorTest` (unit).

### 13. `a413ea5` — Settings screen, theme/lock wiring, and navigation
**Date:** 2026-12-04 12:45 · **Size:** 5 files, +949/−151 lines

Settings became a full screen and the app shell got its final wiring.

- `SettingsScreen`/`SettingsViewModel`: capture status (SMS and notification access), app-lock toggle, biometric toggle, dark-theme control, links to budgets, categories and import/export, and the About card.
- `MainActivity`: applies the theme and shows the lock overlay.
- `NavGraph`: added the lock route, onboarding gate, and settings links.
- `SettingsScreenTest` UI test.

### 14. `f10aa13` — CI workflow, detekt config, and build.gradle.kts
**Date:** 2026-12-05 12:36 · **Size:** 4 files, +297 lines

You added CI, then removed it two commits later.

- Added `.github/workflows/ci.yml` and `release.yml`.
- Added `app/detekt.yml` (static analysis rules) and the matching Gradle plugin.
- **Net effect today: none.** Commit 17 deleted all of this.

### 15. `b1af1b5` — CSV import/export and PDF export data, domain, and tests
**Date:** 2026-12-05 12:36 · **Size:** 13 files, +1221 lines

The backend for import and export.

- CSV: `CsvImportExportRepository`, `CsvExportRepository`, `CsvColumnMappingRepository` (remembers the column mapping for each bank).
- PDF: `PdfExportManager` in `export/` — builds a statement PDF on the device.
- Use cases: `CsvImportUseCase`, `CsvExportUseCase`, `PdfExportUseCase`.
- `data/util/DateParser.kt` — parses many bank date formats.
- Tests: `CsvImportExportRepositoryTest`, `CsvColumnMappingRepositoryTest`, `PdfExportManagerTest`, and a `fake.csv` fixture.

### 16. `c860216` — CSV import wizard, CSV/PDF export UI, and UI tests
**Date:** 2026-12-05 12:36 · **Size:** 5 files, +1775/−7 lines

The import and export screens.

- New `ImportExportScreen` and `ImportExportViewModel` — file pick, column mapping, preview, import, and share/export of CSV and PDF.
- `SettingsScreen`: link to Import/Export.
- `NavGraph`: new route.
- `ImportExportScreenTest` UI test.

### 17. `ac6c5a0` — Remove CI workflows and detekt config
**Date:** 2026-12-05 12:41 · **Size:** 3 files, −288 lines

Reverted commit `f10aa13`.

- Deleted `.github/workflows/ci.yml`, `.github/workflows/release.yml` and `app/detekt.yml`.
- The project has no CI today. All checks run by hand.

### 18. `7987401` — Update namespace to com.user.ledgerly, manifest, build config, and docs
**Date:** 2026-12-06 19:50 · **Size:** 7 files, +425/−35 lines

The package rename, part one.

- Changed the app ID and namespace to `com.user.ledgerly`.
- Updated the manifest, `proguard-rules.pro` and `app/build.gradle.kts` for the new name.
- Updated `README.md`, `CLAUDE.md` and `docs/CONTRACT.md` to the new package.
- Added `docs/screenshots/README.md` — the list of screenshots you want to add later.

### 19. `7f56b10` — Audit screens against Stitch, fix dark mode/200% scale, rename package
**Date:** 2026-12-06 19:50 · **Size:** 36 files, +240/−200 lines

A design pass across every screen.

- Checked all screens against the Stitch designs in `DESIGN.md`.
- Fixed dark-mode colors and 200% font-scale layout problems (text clipping, row heights, padding).
- Renamed the UI package from `com.prasoon.ledgerly` to `com.user.ledgerly` in all 30+ UI files.
- Updated `strings.xml`.
- Small changes only per file (about 6 lines each on average) — no new screens.

### 20. `4fc411e` — Rename backend packages to com.user.ledgerly and fix repository/parser issues
**Date:** 2026-12-06 19:50 · **Size:** 89 files, +370/−365 lines

The package rename, part two, plus small backend fixes.

- Moved every file in `capture/`, `categorizer/`, `data/`, `di/`, `domain/`, `export/`, `parser/` and `worker/` to the new package.
- Fixed repository and parser issues found during the move (imports, DI wiring, query signatures).
- Behaviour stayed the same. This is a refactor commit.

### 21. `0f4fe70` — Move unit and instrumentation tests to com.user.ledgerly
**Date:** 2026-12-06 19:50 · **Size:** 31 files, +129/−129 lines

The package rename, part three.

- Moved all 25 unit test files (`app/src/test`) and 6 UI test files (`app/src/androidTest`) to `com.user.ledgerly`.
- Renamed the test packages and imports. No test logic changed.

---

## 3. What the Project Has Today

| Area | Status |
|------|--------|
| Capture | Bank SMS (HDFC, ICICI, SBI, Axis, Kotak) and notifications (GPay, PhonePe, Paytm) |
| Parsing | 6 bank parsers plus a generic UPI fallback, dedupe by reference number |
| Categories | Default categories, keyword rules, merchant rules, manual change |
| Transactions | Add, edit, delete with undo, search, quick filters, category filter, app filter |
| Budgets | Per-category monthly budgets, warning and over-budget thresholds, background worker |
| Analytics | Month summary, category chart, merchant totals, insights |
| Import/Export | CSV import with column mapping, CSV export, PDF export |
| Security | Biometric and PIN app lock, 30-second grace period |
| Design | Light and dark theme, Stitch-matched screens, 200% font-scale fixes |
| Tests | 25 unit test files, 6 Compose UI test files |

**Not in the project yet:** home-screen widget, recurring bills, savings goals, accounts screen, tags, split expenses, receipt photos, encrypted backup, statement PDF import, localization, daily reminder.

---

## 4. Feature Ideas (from research)

Sources are at the end of this section. Each idea has a rough effort size: **S** (small), **M** (medium), **L** (large).

### 4.1 Top 5 picks for Ledgerly

These five give the most value for the smallest changes, and they fit the offline, no-account design.

**1. Home-screen widget (Glance) — M**
Show this month's spend, budget left, and a `+` button that opens Add Transaction. Every strong competitor has one: PennyWise, XPENC (4 widgets), Coinly, Expense Manager. It keeps the app in front of the user without a notification. Needs a new dependency (`androidx.glance`), so ask first.

**2. Recurring bills and subscriptions — M**
The `Transaction` model already has `isRecurring`, but nothing uses it. Add rent, salary, EMI and subscription items, with a due date and a reminder 1–3 days before. Coinly, Acuranza, PennyWise and MoneyBook all do this. It needs domain and worker work, then a UI screen.

**3. Budget forecast and "safe to spend" — S to M**
Show the month-end forecast from the current pace, and a daily safe-to-spend number until payday. Coinly, Acuranza and Leftovers use this. You already have `AnalyticsSummary` and `BudgetProgress`; this is mostly a derived value and a card on Home. It is a small change with high perceived value.

**4. Encrypted backup and restore — M**
Export the database plus settings to a single encrypted file (AES-256-GCM) that the user can save to Downloads or Drive. MoneyBook and Acuranza do this. Today the app can only export CSV, so a phone loss means data loss. Large privacy win for a local-only app.

**5. "Removed payments" list — S**
UPI Expense Tracker (F-Droid) added this and it fixes the usual complaint about auto-capture: a wrong capture is deleted but comes back on the next sync. Keep a list of ignored transactions and their reference numbers. Small change, big trust gain.

### 4.2 Capture and accuracy

| Idea | What it does | Effort |
|------|--------------|--------|
| Accessibility-service capture | Reads the payment screen of GPay, PhonePe, Paytm and CRED, not only notifications. Gives better payee names. Used by UPI Expense Tracker. | L |
| Share-to-app and screenshot OCR | Share a payment screenshot or a receipt photo into Ledgerly; on-device OCR fills the fields. Used by Expense Manager, XPENC, Easy Hisab. Needs ML Kit (new dependency). | L |
| Bank statement PDF import | Read the bank's PDF statement directly, not only CSV. Used by PennyWise and Easy Hisab. | L |
| Quick-add notification and Quick Settings tile | Type "120 lunch" into a notification, or add from the tile without opening the app. Used by Pennote. | M |
| Capture paused warning | If capture is off, show a banner and mark widgets as paused. Used by UPI Expense Tracker. | S |
| New-bank request flow | In-app form to send masked SMS samples for a bank that is not supported. | S |

### 4.3 Planning

| Idea | What it does | Effort |
|------|--------------|--------|
| Savings goals | Target amount and date, monthly amount needed, progress bar. Used by Coinly, MoneyBook, Acuranza. | M |
| Budget rollover | Carry unspent budget into next month. Used by Acuranza and the klglobaltech tracker. | M |
| Envelope (zero-based) budgeting | Give each envelope an amount and spend from it. Used by Acuranza, Pennote. | L |
| Multi-account and transfers | Cash, bank and card accounts, transfers between them, net worth. The `Account` entity already exists; there is no screen. | L |
| Credit-card bills | Due date, amount, payment status and utilisation. Used by Acuranza and Expanager. | L |
| Loans and EMIs | Amortisation schedule, amount left, prepayment calculator. Used by Acuranza. | L |

### 4.4 Money between people

| Idea | What it does | Effort |
|------|--------------|--------|
| Split a bill | Split one payment across categories or across people; only your share counts as spend. Used by Coinly, Acuranza, Leftovers, Easy Hisab. | M |
| Money lent and borrowed (IOU) | Track who owes you, partial repayments, due-date reminders. Used by Expense Manager, Coinly. | M |

### 4.5 Reports and insights

| Idea | What it does | Effort |
|------|--------------|--------|
| Month vs. last month | Highlight the biggest changes by category. Used by Expense Manager, MoneyBook. | S |
| Year in review | Totals, savings rate, best and worst months, comparison with last year. Used by Coinly. | M |
| Spending calendar heat map | A calendar where each day is colored by spend. Used by Coinly, MoneyBook. | M |
| Shareable summary card | Export a PNG card of the month, with amounts hidden by default. Used by PennyWise Share Studio, MoneyBook. | M |
| Subscription radar | Find repeating payments in history and flag price changes. Used by Acuranza, Fold. | L |
| Unusual-spend alerts | Tell the user when a category jumps compared with its normal level. Used by Acuranza. | M |

### 4.6 Comfort and access

| Idea | What it does | Effort |
|------|--------------|--------|
| Tags | `#goa-trip` style tags on top of categories. Used by Acuranza, Leftovers. | S to M |
| Receipt attachments | Attach a photo or PDF to a transaction, stored encrypted. Used by MoneyBook, Acuranza, Expense Manager. | M |
| Daily reminder | Local notification at a chosen time, with quick add from the reminder. Used by Expense Manager, Pennote. | S |
| Localization | Hindi first, then more Indian languages. Expanager supports 22 languages. | M |
| Screen-capture block | Stop screenshots and screen recording of money data (`FLAG_SECURE`). Used by XPENC. | S |
| One-tap frequent entries | Chips for the expenses the user repeats. Used by Coinly, Expense Manager. | S |
| Keypad-first add screen | The app opens on the number pad. Used by Pennote, Leftovers. | S |

### 4.7 Data and export

| Idea | What it does | Effort |
|------|--------------|--------|
| Excel export | `.xlsx` in addition to CSV. Used by Expanager. | M |
| Beancount/Ledger export | Plain-text accounting formats for power users. Used by Acuranza. | M |
| Statement reconciliation | Compare the app's transactions with the bank statement and find gaps. Expanager sells this as a premium feature. | L |
| Auto-backup to Downloads | Scheduled local backup file. Used by XPENC. | S |

---

## 5. Notes Before You Build

1. **Dependency rule.** `AGENTS.md` says no new dependency without your approval. These ideas need one: Glance (widget), ML Kit (OCR), an XLSX writer, and an encryption library (or plain `javax.crypto`).
2. **UI-only rule.** `AGENTS.md` limits the agent to `ui/`, `theme/` and `navigation/`. Features 2, 4, 6, 10 and most of section 4.3 need `data/`, `domain/` or `worker/` changes. Decide if you want to relax that rule or write those parts yourself.
3. **Design rule.** New screens must match `DESIGN.md` and the Stitch project. Do not invent new colors or shapes. A widget needs its own small token set; add it to `DESIGN.md` first.
4. **Play Store limit.** The `play` flavor cannot use SMS. Any capture idea must also work with notification access only.
5. **Test rule.** Every new screen needs loading, empty and error states, an `@Preview`, and a UI test.

---

## 6. Sources

- PennyWise: SMS Expense Tracker — https://f-droid.org/en/packages/com.pennywiseai.tracker
- UPI Expense Tracker (offline, F-Droid) — https://f-droid.org/en/packages/com.goushik.upiwallet
- Coinly (open source, budgets, goals, recurring, widget) — https://github.com/heditrigui/coinly
- MoneyBook (open source, encrypted backup, attachments, multi-book) — https://github.com/AndersOnLin4/moneybook
- Acuranza (open source, card bills, safe-to-spend, loans, tags) — https://github.com/itsmeayusharyan/Acuranza
- PocketSense (open source, recurring engine) — https://github.com/software-ace/PocketSense
- Leftovers (open source, split bills, currency) — https://github.com/saisaharsh3/Leftovers
- XPENC features list — https://www.xpenc.in/features
- Expense Manager (Naveen Apps) features — https://expensemanager.naveenapps.com/
- Expensemanager (open source, Glance widget) — https://github.com/nkuppan/expensemanager
- Expanager: best expense tracker apps in India 2026 — https://www.expanager.in/guides/best-expense-tracker-apps-india
- Fold Money upcoming features — https://help.fold.money/hc/en-us/articles/18098473335954-Upcoming-Features
