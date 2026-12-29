# Ledgerly Domain Contract

This document describes all domain models, repository interfaces, and use cases for the Ledgerly UPI Expense Tracker. The frontend agent should use this as the authoritative reference for data shapes and available operations.

---

## Table of Contents
1. [Domain Models](#domain-models)
2. [Enums & Data Classes](#enums--data-classes)
3. [Repository Interfaces](#repository-interfaces)
4. [Use Cases](#use-cases)
5. [Money Handling](#money-handling)
6. [Fake Implementation Notes](#fake-implementation-notes)

---

## Domain Models

### Transaction
```kotlin
enum class TransactionType {
    DEBIT,
    CREDIT
}

data class Transaction(
    val id: Long = 0,
    val upiRef: String,                    // Legacy field for backward compatibility
    val amountPaise: Long,                 // Amount in paise (1₹ = 100 paise)
    val currency: String = "INR",
    val timestamp: Long = System.currentTimeMillis(),
    val senderName: String? = null,
    val senderVpa: String? = null,
    val receiverName: String? = null,
    val receiverVpa: String? = null,
    val bankName: String? = null,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val notes: String? = null,
    val source: String = "MANUAL",         // SMS, NOTIFICATION, MANUAL, CSV, EMAIL
    val rawTextHash: String? = null,       // SHA-256 of raw SMS/notification
    val isExpense: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),

    // New fields (Phase 2 - Room alignment)
    val type: TransactionType = TransactionType.DEBIT,
    val merchantRaw: String? = null,
    val merchantClean: String? = null,
    val upiRefNo: String? = null,          // Nullable unique UPI reference number
    val accountLast4: String? = null,
    val paymentApp: String? = null,
    val note: String? = null,
    val isRecurring: Boolean = false,
    val sourceId: String? = null,          // Additive: SHA-256(sender|smsTimestamp|body) for unique (source, sourceId) dedupe
    val categoryLockedByUser: Boolean = false // Additive: true after manual category edit so bulk rule updates skip it
)
```

**Derived Properties:**
- `formattedAmount: String` - "₹1,234.56" or "-₹1,234.56"
- `displayName: String` - Falls back: receiverName/receiverVpa/senderName/senderVpa/merchantClean/merchantRaw
- `date: String` - ISO instant string
- `derivedIsExpense: Boolean` - true if type == DEBIT

**Companion Functions:**
- `Transaction.parseAmount("1,234.56") -> 123456L`
- `Transaction.formatAmount(123456L) -> "₹1,234.56"`

---

### Category
```kotlin
data class Category(
    val id: Long = 0,
    val name: String,
    val icon: String,           // Material icon name (e.g., "restaurant", "directions_car")
    val color: Int,             // ARGB color (0xFFE91E63)
    val parentId: Long? = null, // For subcategories
    val isSystem: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
```

**Derived:**
- `isTopLevel: Boolean` - true if parentId == null

**Nested:**
```kotlin
data class CategoryWithChildren(
    val category: Category,
    val children: List<Category>
)
```

---

### Budget
```kotlin
data class Budget(
    val id: Long = 0,
    val categoryId: Long,
    val month: String,              // Format: "yyyy-MM"
    val limitPaise: Long,
    val spentPaise: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
```

**Derived:**
- `remainingPaise: Long` - limitPaise - spentPaise
- `isOverBudget: Boolean` - spentPaise > limitPaise
- `percentUsed: Float` - (spentPaise / limitPaise) * 100

---

### MerchantRule
```kotlin
data class MerchantRule(
    val id: Long = 0,
    val merchantName: String,       // Case-insensitive contains match
    val merchantVpa: String? = null,
    val categoryId: Long,
    val isActive: Boolean = true,
    val priority: Int = 0,          // Higher = checked first
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

fun matches(transaction: Transaction): Boolean
```

---

### Account
```kotlin
enum class AccountType { SAVINGS, CURRENT, WALLET, CREDIT_CARD, OTHER }

data class Account(
    val id: Long = 0,
    val name: String,
    val vpa: String,
    val bankName: String,
    val accountType: AccountType = AccountType.SAVINGS,
    val isDefault: Boolean = false,
    val color: Int = 0xFF2196F3,
    val icon: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
```

**Derived:**
- `displayName: String` - "Account Name (Bank Name)"

---

### MonthSummary
```kotlin
data class MonthSummary(
    val month: String,              // "yyyy-MM"
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val netPaise: Long,
    val transactionCount: Int,
    // Additive fields for manual limit & explicit debit/credit breakdown
    val spentPaise: Long = totalExpensePaise,
    val receivedPaise: Long = totalIncomePaise,
    val limitPaise: Long? = null,
    val remainingPaise: Long? = null,
    val usedPercent: Float? = null
)
```

**Derived:**
- `isPositive: Boolean` - netPaise >= 0
- `formattedIncome/Expense/Net: String` - Using Transaction.formatAmount

---

### CategoryTotal
```kotlin
data class CategoryTotal(
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Int,
    val totalPaise: Long,
    val transactionCount: Int,
    val percentage: Float           // Percentage of total expenses
)
```

**Derived:**
- `formattedTotal: String`

---

### MerchantTotal
```kotlin
data class MerchantTotal(
    val merchantName: String,
    val merchantVpa: String?,
    val totalPaise: Long,
    val transactionCount: Int,
    val lastTransactionAt: Long,
    val categoryId: Long?,
    val categoryName: String?
)
```

**Derived:**
- `formattedTotal: String`
- `displayName: String` - merchantName or merchantVpa or "Unknown Merchant"

---

### Insight
```kotlin
enum class InsightType {
    SPENDING_SPIKE,
    UNUSUAL_MERCHANT,
    BUDGET_WARNING,
    RECURRING_PAYMENT,
    SAVINGS_OPPORTUNITY,
    CATEGORY_TREND,
    INCOME_DROP
}

enum class InsightSeverity {
    INFO,
    WARNING,
    CRITICAL
}

data class Insight(
    val id: String,
    val type: InsightType,
    val severity: InsightSeverity,
    val title: String,
    val description: String,
    val actionText: String? = null,
    val actionIntent: String? = null,    // Deep link: "category_detail:food", "budget_edit:transport"
    val relatedCategoryId: Long? = null,
    val relatedMerchant: String? = null,
    val amountPaise: Long? = null,
    val generatedAt: Long = System.currentTimeMillis(),
    val isDismissed: Boolean = false
)
```

**Derived:**
- `formattedAmount: String?` - formatted amount if amountPaise != null

---

## Enums & Data Classes

### TransactionFilter
```kotlin
data class TransactionFilter(
    val startDate: Long? = null,
    val endDate: Long? = null,
    val categoryIds: List<Long> = emptyList(),
    val accountIds: List<Long> = emptyList(),
    val isExpense: Boolean? = null,
    val searchQuery: String? = null,
    val minAmountPaise: Long? = null,
    val maxAmountPaise: Long? = null,
    val source: String? = null,
    val sortBy: SortBy = SortBy.DATE_DESC,
    val limit: Int = 100,
    val offset: Int = 0
)

enum class SortBy {
    DATE_ASC, DATE_DESC,
    AMOUNT_ASC, AMOUNT_DESC,
    NAME_ASC, NAME_DESC
}
```

### PermissionStatus
```kotlin
enum class PermissionStatus {
    GRANTED,
    DENIED,
    NOT_REQUESTED,
    PERMANENTLY_DENIED
}
```

### AuthMethod & AuthenticationResult
```kotlin
enum class AuthMethod {
    BIOMETRIC,
    DEVICE_CREDENTIAL,
    NONE
}

sealed class AuthenticationResult {
    data class Success(val method: AuthMethod) : AuthenticationResult()
    data class Failure(val error: String) : AuthenticationResult()
    object Canceled : AuthenticationResult()
    object NotAvailable : AuthenticationResult()
}
```

---

## Repository Interfaces

### TransactionRepository
```kotlin
sealed interface TransactionRepository {
    suspend fun getById(id: Long): Transaction?
    fun observeAll(filter: TransactionFilter): Flow<List<Transaction>>
    fun observeByMonth(month: String, filter: TransactionFilter): Flow<List<Transaction>>
    suspend fun insert(transaction: Transaction): Long
    suspend fun insertAll(transactions: List<Transaction>): List<Long>
    suspend fun update(transaction: Transaction): Int
    suspend fun delete(id: Long): Int
    suspend fun deleteAll(ids: List<Long>): Int
    suspend fun getByUpiRef(upiRef: String): Transaction?
    suspend fun getTotalExpenseInRange(start: Long, end: Long): Long
    suspend fun getTotalIncomeInRange(start: Long, end: Long): Long
    suspend fun getMonthlySummaries(months: Int): List<MonthSummary>
    suspend fun getCategoryTotals(start: Long, end: Long, isExpense: Boolean): List<CategoryTotal>
    suspend fun getMerchantTotals(start: Long, end: Long, isExpense: Boolean, limit: Int): List<MerchantTotal>
    suspend fun searchMerchants(query: String, limit: Int): List<String>
}
```

### CategoryRepository
```kotlin
sealed interface CategoryRepository {
    suspend fun getById(id: Long): Category?
    fun observeAll(): Flow<List<Category>>
    fun observeTopLevel(): Flow<List<Category>>
    fun observeChildren(parentId: Long): Flow<List<Category>>
    suspend fun insert(category: Category): Long
    suspend fun insertAll(categories: List<Category>): List<Long>
    suspend fun update(category: Category): Int
    suspend fun delete(id: Long): Int
    suspend fun getAllWithChildren(): List<Category.CategoryWithChildren>
    suspend fun initializeDefaults(): Unit
    suspend fun getDefaultCategories(): List<Category>
}
```

### BudgetRepository
```kotlin
sealed interface BudgetRepository {
    suspend fun getById(id: Long): Budget?
    fun observeByMonth(month: String): Flow<List<Budget>>
    fun observeAll(): Flow<List<Budget>>
    suspend fun insert(budget: Budget): Long
    suspend fun insertAll(budgets: List<Budget>): List<Long>
    suspend fun update(budget: Budget): Int
    suspend fun delete(id: Long): Int
    suspend fun deleteByMonth(month: String): Int
    suspend fun getOrCreateDefaults(month: String): List<Budget>
    // Additive manual monthly limit API (null = not set)
    fun observeMonthlyLimit(): Flow<Long?>
    suspend fun setMonthlyLimit(limitPaise: Long)
    suspend fun clearMonthlyLimit()
    // Additive overall & per-category budget API (independent, persisted, no seeded defaults)
    fun observeOverallLimit(): Flow<Long?>
    suspend fun setOverallLimit(limitPaise: Long)
    suspend fun clearOverallLimit()
    fun observeCategoryBudgets(): Flow<List<CategoryBudget>>
    suspend fun setCategoryLimit(categoryId: Long, limitPaise: Long)
    suspend fun clearCategoryLimit(categoryId: Long)
}
```

### SettingsRepository
```kotlin
sealed interface SettingsRepository {
    // Preference flows
    val isBiometricEnabled: Flow<Boolean>
    val isAutoCategorizeEnabled: Flow<Boolean>
    val isSmsPermissionGranted: Flow<Boolean>
    val isNotificationPermissionGranted: Flow<Boolean>
    val selectedTheme: Flow<Int>         // 0=system, 1=light, 2=dark
    val selectedCurrency: Flow<String>
    val selectedLanguage: Flow<String>
    val defaultMonthlyBudgetPaise: Flow<Long>
    val dailySummaryEnabled: Flow<Boolean>
    val budgetAlertEnabled: Flow<Boolean>
    val budgetAlertsEnabled: Flow<Boolean>   // Additive alias for budgetAlertEnabled (default true)
    val warnThresholdPercent: Flow<Int>      // Additive: default 80, allowed 50..95
    val weeklyReportEnabled: Flow<Boolean>
    val isOnboardingCompleted: Flow<Boolean>

    // Mutations
    suspend fun setBiometricEnabled(enabled: Boolean)
    suspend fun setAutoCategorizeEnabled(enabled: Boolean)
    suspend fun setSmsPermissionGranted(granted: Boolean)
    suspend fun setNotificationPermissionGranted(granted: Boolean)
    suspend fun setTheme(theme: Int)
    suspend fun setCurrency(currency: String)
    suspend fun setLanguage(language: String)
    suspend fun setDefaultMonthlyBudget(budgetPaise: Long)
    suspend fun setDailySummaryEnabled(enabled: Boolean)
    suspend fun setBudgetAlertEnabled(enabled: Boolean)
    suspend fun setWeeklyReportEnabled(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
}
```

### CaptureRepository
```kotlin
sealed interface CaptureRepository {
    // Permission status flows
    val smsPermissionStatus: Flow<PermissionStatus>
    val notificationPermissionStatus: Flow<PermissionStatus>
    val contactsPermissionStatus: Flow<PermissionStatus>
    fun notificationsAllowed(): Flow<Boolean> // Additive: checks system notifications + POST_NOTIFICATIONS (API 33+)

    // Capture status flows
    val isSmsCaptureActive: Flow<Boolean>
    val isNotificationCaptureActive: Flow<Boolean>
    val isImapCaptureActive: Flow<Boolean>
    val lastCaptureTime: Flow<Long>
    val lastInboxScanTime: Flow<Long>
    val lastInboxScanResult: Flow<InboxScanResult?> // Additive: scanned/parsed/saved counts from last inbox scan
    val importReport: Flow<ImportReport>              // Additive: accepted debit/credit, duplicates, rejected by reason
    val lastEmailSyncTime: Flow<Long>
    val inboxScanProgress: Flow<Int>

    // Actions
    suspend fun requestSmsPermission(): Boolean
    suspend fun requestNotificationPermission(): Boolean
    suspend fun requestContactsPermission(): Boolean
    suspend fun startSmsCapture()
    suspend fun stopSmsCapture()
    suspend fun startNotificationCapture()
    suspend fun stopNotificationCapture()
    suspend fun refreshPermissionStatus()
    suspend fun scanInbox(daysBack: Int = 90): InboxScanResult
    suspend fun resetSmsImport(): Int                 // Additive: deletes only source="SMS" rows & clears scan marker
}
```

### AppLockManager
```kotlin
sealed interface AppLockManager {
    val isLockEnabled: Flow<Boolean>
    val isLocked: Flow<Boolean>
    val biometricAvailable: Flow<Boolean>

    suspend fun authenticate(reason: String): AuthenticationResult
    suspend fun enableLock()
    suspend fun disableLock()
    suspend fun lockNow()
    suspend fun unlock()
    fun onAppBackground()
    fun onAppForeground()
}
```

### EmailAccountRepository
```kotlin
interface EmailAccountRepository {
    // Account status flows
    val isConnected: Flow<Boolean>
    val emailAddress: Flow<String?>
    val lastSyncTime: Flow<Long>
    val syncStatus: Flow<SyncStatus>
    val lastSyncReport: Flow<SyncReport?> // Additive: per-run counts & reject reasons (no email content)

    // Connection actions
    suspend fun connect(credentials: EmailCredentials): Boolean
    suspend fun disconnect()
    suspend fun refreshStatus()

    // Sync actions
    suspend fun syncEmails(daysBack: Int = 7): EmailSyncResult

    // Credential management
    data class EmailCredentials(
        val appPassword: String,  // App-specific password, never stored raw
        val emailAddress: String,
        val provider: String      // e.g., "gmail", "outlook"
    )

    sealed class SyncStatus {
        object Idle : SyncStatus()
        object Syncing : SyncStatus()
        data class Success(val messagesFetched: Int, val transactionsInserted: Int, val duplicatesSkipped: Int) : SyncStatus()
        data class Failure(val error: String) : SyncStatus()
    }

    sealed class EmailSyncResult {
        object Idle : EmailSyncResult()
        data class Success(val messagesFetched: Int, val transactionsInserted: Int, val duplicatesSkipped: Int) : EmailSyncResult()
        data class Failure(val error: String) : EmailSyncResult()
    }
}
```

---

## Use Cases

### ObserveMonthSummary
```kotlin
class ObserveMonthSummary @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(months: Int = 12): Flow<List<MonthSummary>>
}
```
**Usage:** `observeMonthSummary(12)` - Returns last 12 months of income/expense/net summaries.

---

### ObserveTransactions
```kotlin
class ObserveTransactions @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(filter: TransactionFilter): Flow<List<Transaction>>
    operator fun invoke(month: String, filter: TransactionFilter): Flow<List<Transaction>>
}
```
**Usage:** 
- `observeTransactions(filter)` - All transactions with filter
- `observeTransactions("2024-12", filter)` - Transactions for specific month

---

### AddTransaction
```kotlin
class AddTransaction @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(transaction: Transaction): Long
    operator fun invoke(transactions: List<Transaction>): List<Long>
}
```
**Usage:** 
- `addTransaction(tx)` - Returns new ID
- `addTransaction(listOf(tx1, tx2))` - Batch insert, returns list of IDs

---

### UpdateTransaction
```kotlin
class UpdateTransaction @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(transaction: Transaction): Int
}
```
**Usage:** `updateTransaction(tx.copy(amountPaise = 20000))` - Returns rows affected (1 or 0)

---

### DeleteTransaction
```kotlin
@Singleton
class DeleteTransaction @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(id: Long): Int
    fun invoke(ids: List<Long>): Int
    fun undo(): Boolean
    fun clearUndo()
    val deletedTransaction: StateFlow<Transaction?>
}
```
**Usage:**
- `deleteTransaction(id)` - Soft delete with undo support
- `deleteTransaction(listOf(id1, id2))` - Batch delete
- `deleteTransaction.undo()` - Restore last deleted transaction
- `deleteTransaction.deletedTransaction` - Flow for undo UI

---

### ObserveBudgets
```kotlin
class ObserveBudgets @Inject constructor(
    private val budgetRepository: BudgetRepository
) {
    operator fun invoke(month: String): Flow<List<Budget>>
    fun observeAll(): Flow<List<Budget>>
}
```
**Usage:** 
- `observeBudgets("2024-12")` - Budgets for specific month
- `observeBudgets.observeAll()` - All budgets

---

### SetBudget
```kotlin
class SetBudget @Inject constructor(
    private val budgetRepository: BudgetRepository
) {
    operator fun invoke(budget: Budget): Long
    operator fun invoke(budgets: List<Budget>): List<Long>
    fun update(budget: Budget): Int
    fun delete(id: Long): Int
    fun deleteByMonth(month: String): Int
    fun getOrCreateDefaults(month: String): List<Budget>
}
```
**Usage:**
- `setBudget(budget)` - Create or update single budget
- `setBudget(listOf(b1, b2))` - Batch create
- `setBudget.update(budget)` - Update existing
- `setBudget.getOrCreateDefaults("2024-12")` - Initialize default budgets

---

### ObserveInsights
```kotlin
@Singleton
class ObserveInsights @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(): Flow<List<Insight>>
}
```
**Usage:** `observeInsights()` - Returns AI-generated insights (spending spikes, budget warnings, etc.)

---

### EmailSyncUseCases
```kotlin
### FetchEmails
class FetchEmails @Inject constructor(
    private val emailAccountRepository: EmailAccountRepository
) {
    operator fun invoke(daysBack: Int = 7): EmailAccountRepository.EmailSyncResult
    fun invoke(force: Boolean): EmailAccountRepository.EmailSyncResult
    // Fetches emails from allowlisted senders since last sync,
    // parses UPI transactions, inserts deduplicated into DB.
}

### ObserveEmailInsights
@Singleton
class ObserveEmailInsights @Inject constructor(
    private val emailAccountRepository: EmailAccountRepository,
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(): Flow<List<Insight>>
    // Returns insights specific to email-sourced transactions:
    // - spending spikes from email-captured transactions
    // - budget warnings for email-identified categories
    // - recurring payment detection from email patterns
}
```
```

### ExportTransactions
```kotlin
class ExportTransactions @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(filter: TransactionFilter, file: File): ExportResult
    fun invoke(startDate: Long, endDate: Long, file: File): ExportResult

    sealed class ExportResult {
        data class Success(val filePath: String, val count: Int) : ExportResult()
        data class Failure(val error: String) : ExportResult()
    }
}
```
**CSV Format:** `Date,Amount (₹),Type,Category,Account,Notes,UPI Reference,Source`

---

### EmailSyncUseCases
```kotlin
### FetchEmails
class FetchEmails @Inject constructor(
    private val emailAccountRepository: EmailAccountRepository
) {
    operator fun invoke(daysBack: Int = 7): EmailAccountRepository.EmailSyncResult
    fun invoke(force: Boolean): EmailAccountRepository.EmailSyncResult
    // Fetches emails from allowlisted senders since last sync,
    // parses UPI transactions, inserts deduplicated into DB.
}

### ObserveEmailInsights
@Singleton
class ObserveEmailInsights @Inject constructor(
    private val emailAccountRepository: EmailAccountRepository,
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(): Flow<List<Insight>>
    // Returns insights specific to email-sourced transactions:
    // - spending spikes from email-captured transactions
    // - budget warnings for email-identified categories
    // - recurring payment detection from email patterns
}
```
```

### ImportTransactions
```kotlin
class ImportTransactions @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val parserManager: ParserManager,
    private val categorizer: TransactionCategorizer
) {
    data class ImportResult(
        val successCount: Int,
        val skippedCount: Int,
        val errorCount: Int,
        val errors: List<String>
    )

    operator fun invoke(
        file: File,
        categories: List<Category>,
        accounts: List<Account>
    ): ImportResult
}
```
**Usage:** Import CSV exported by ExportTransactions. Skips duplicates by UPI ref.

---

### TestEmailConnectionUseCase (Additive)
```kotlin
class TestEmailConnectionUseCase @Inject constructor(
    private val imapManager: ImapManager
) {
    sealed class Result {
        data object Success : Result()
        data class Failure(
            val error: ImapError, // WrongPassword | ImapDisabled | NoNetwork | Timeout | Unknown
            val message: String
        ) : Result()
    }

    suspend operator fun invoke(credentials: EmailAccountRepository.EmailCredentials): Result
}
```
**Usage:** Tests IMAP SSL connection (`imap.gmail.com:993`) without persisting credentials and returns a typed `ImapError` with `ImapErrorReason` (`WRONG_PASSWORD`, `IMAP_DISABLED`, `NO_NETWORK`, `NO_INTERNET_PERMISSION`, `TIMEOUT`, `WORKSPACE_APP_PASSWORD_BLOCKED`, `UNKNOWN`) and precise user-facing message.

---

### ObserveCategories (Additive)
```kotlin
class ObserveCategories @Inject constructor(
    private val categoryRepository: CategoryRepository
) {
    operator fun invoke(): Flow<List<Category>>
}
```
**Usage:** Observes all categories (system defaults plus user-created) for category pickers.

---

### UpdateTransactionCategory (Additive)
```kotlin
class UpdateTransactionCategory @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val merchantRuleRepository: MerchantRuleRepository
) {
    data class Result(val updatedCount: Int, val ruleSaved: Boolean)

    suspend operator fun invoke(
        transactionId: Long,
        categoryId: Long,
        applyToSameMerchant: Boolean
    ): Result
}
```
**Usage:** Updates the transaction's category and sets `categoryLockedByUser = true`. When `applyToSameMerchant` is true and the counterparty is not unknown, creates/updates a `MerchantRule` for that counterparty and updates all existing unlocked transactions matching that counterparty.

---

### EvaluateBudgetAlertsUseCase (Additive)
```kotlin
@Singleton
class EvaluateBudgetAlertsUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    private val settingsRepository: SettingsRepository,
    private val alertStateDao: BudgetAlertStateDao,
    private val notifier: BudgetAlertNotifier
) {
    sealed class Result {
        data object None : Result()
        data class Fired(val level: BudgetAlertLevel, val spentPaise: Long, val limitPaise: Long) : Result()
        data class Skipped(val reason: String) : Result()
    }

    suspend operator fun invoke(
        triggerTimestampMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Result
}
```
**Usage:** Single entry point for budget alert evaluation. Tracks fired state per `(monthKey, scope, limitPaise, level)` in `budget_alert_state` (`scope` = `"OVERALL"` or category ID; `WARN` / `LIMIT`). Fires only `LIMIT` (and marks `WARN` fired) when crossing both thresholds at once. Re-arms automatically when a budget's limit changes or a new IST month starts. Never fires for credits or transactions outside the current IST month. Channel: `budget_alerts` (high importance), `PendingIntent` with `FLAG_IMMUTABLE` and `EXTRA_NAVIGATE_TO_HOME`.

---

### CheckBudgetLimitsWarningUseCase (Additive)
```kotlin
class CheckBudgetLimitsWarningUseCase @Inject constructor(
    private val budgetRepository: BudgetRepository
) {
    data class Warning(
        val overallLimitPaise: Long,
        val categorySumPaise: Long,
        val message: String
    )
    suspend operator fun invoke(): Warning?
}
```
**Usage:** Returns a non-blocking warning when the sum of configured category limits exceeds the overall monthly limit.

---

### EmailAllowlistRepository (Additive)
```kotlin
interface EmailAllowlistRepository {
    fun observe(): Flow<Set<String>>
    suspend fun add(entry: String)
    suspend fun remove(entry: String)
    suspend fun isAllowed(sender: String): Boolean
}
```
**Usage:** DataStore-backed user-editable allowlist of bank and payment sender domains/addresses (case-insensitive matching).

---

## Money Handling

**CRITICAL RULE:** All monetary values are stored and transmitted as **Long paise** (1₹ = 100 paise).

| Display | Stored (paise) |
|---------|----------------|
| ₹100.00 | 10000 |
| ₹1,234.56 | 123456 |
| ₹0.50 | 50 |
| -₹250.00 | -25000 |

**Conversion:**
```kotlin
// String -> Paise
Transaction.parseAmount("1,234.56") // 123456L

// Paise -> String
Transaction.formatAmount(123456L)   // "₹1,234.56"
Transaction.formatAmount(-123456L)  // "-₹1,234.56"
```

**Never use Float/Double** for money. Always use Long.

---

## Fake Implementation Notes

The fake implementations (in `data.fake.*`) provide realistic Indian sample data for development without Room:

### Sample Transactions Include:
- **Food & Dining**: Swiggy, Zomato, Dominos, Starbucks
- **Transport**: Uber, Ola, Rapido, Indian Railways (IRCTC)
- **Shopping**: Amazon, Flipkart, Myntra
- **Bills & Utilities**: Airtel, Jio, BESCOM (electricity)
- **Groceries**: Zepto, Blinkit, BigBasket
- **Entertainment**: Netflix, Spotify
- **Health & Fitness**: Apollo Hospital, Cult.fit
- **Income**: Salary, Freelance, Friend transfers
- **Transfers**: Mom, Dad
- **Rent**: Landlord (₹25,000)

### Sample Categories (10 system defaults):
1. Food & Dining (Pink - 0xFFE91E63)
2. Transport (Blue - 0xFF2196F3)
3. Shopping (Purple - 0xFF9C27B0)
4. Bills & Utilities (Orange - 0xFFFF9800)
5. Entertainment (Deep Purple - 0xFF673AB7)
6. Health & Fitness (Red - 0xFFF44336)
7. Education (Indigo - 0xFF3F51B5)
8. Groceries (Green - 0xFF4CAF50)
9. Rent (Brown - 0xFF795548)
10. Other (Grey - 0xFF9E9E9E)

### Default Budgets (per month):
- Food: ₹15,000
- Transport: ₹5,000
- Shopping: ₹3,000
- Bills: ₹4,000
- Entertainment: ₹1,000
- Health: ₹2,000
- Groceries: ₹8,000
- Rent: ₹25,000

### Default Settings:
- Biometric: disabled
- Auto-categorize: enabled
- SMS permission: not granted
- Notification permission: not granted
- Theme: system (0)
- Currency: INR
- Language: en
- Default monthly budget: ₹30,000

---

## Hilt Binding

The fakes are bound in `di/FakeModule.kt`:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object FakeModule {
    @Provides @Singleton
    fun provideTransactionRepository(fake: FakeTransactionRepository): TransactionRepository = fake
    
    @Provides @Singleton
    fun provideCategoryRepository(fake: FakeCategoryRepository): CategoryRepository = fake
    
    @Provides @Singleton
    fun provideBudgetRepository(fake: FakeBudgetRepository): BudgetRepository = fake
    
    @Provides @Singleton
    fun provideSettingsRepository(fake: FakeSettingsRepository): SettingsRepository = fake
    
    @Provides @Singleton
    fun provideCaptureRepository(fake: FakeCaptureRepository): CaptureRepository = fake
    
    @Provides @Singleton
    fun provideAppLockManager(fake: FakeAppLockManager): AppLockManager = fake
}
```

To switch to Room implementations, replace this module with `DatabaseModule` that provides Room DAOs.

---

## Testing

All fakes have unit tests in `app/src/test/java/com/user/ledgerly/data/fake/FakeRepositoryTest.kt`.

Run tests:
```bash
./gradlew test
```

Key test scenarios:
- CRUD operations for all repositories
- Filtering and search
- Monthly summaries and category totals
- Merchant totals and search
- Undo delete functionality
- Budget defaults creation
- Settings persistence
- Capture permission flows
- App lock authentication

---

## Phase 2 Changes (Room Alignment)

### New/Changed Transaction Fields
| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `type` | `TransactionType` (DEBIT/CREDIT) | DEBIT | Transaction direction |
| `merchantRaw` | `String?` | null | Raw merchant name from SMS/notification |
| `merchantClean` | `String?` | null | Normalized merchant name for grouping |
| `upiRefNo` | `String?` | null | **Unique deduplication key** (nullable, unique index in Room) |
| `accountLast4` | `String?` | null | Last 4 digits of account/card |
| `paymentApp` | `String?` | null | Payment app used (PhonePe, Google Pay, etc.) |
| `note` | `String?` | null | User-editable note (replaces notes) |
| `isRecurring` | `Boolean` | false | Auto-detected recurring transaction |
| `derivedIsExpense` | `Boolean` (computed) | - | true if type == DEBIT |

### Legacy Fields (kept for backward compatibility)
- `upiRef` - legacy deduplication key
- `isExpense` - legacy boolean flag
- `senderName`, `senderVpa`, `receiverName`, `receiverVpa` - UPI party details
- `bankName` - bank name
- `accountId` - account foreign key
- `notes` - legacy notes field
- `rawTextHash` - hash of raw SMS text

### Hilt Binding - Real vs Fake Repositories

The app uses a debug BuildConfig flag to switch between fake and real repositories:

```kotlin
// app/build.gradle.kts
buildTypes {
    debug {
        buildConfigField("boolean", "USE_FAKE_REPOSITORIES", "false")
    }
}
```

**Real Repository Module** (`di/RealRepositoryModule.kt`):
- `TransactionRepositoryImpl` - Room-backed
- `CategoryRepositoryImpl` - Room-backed  
- `BudgetRepositoryImpl` - Room-backed
- `MerchantRuleRepositoryImpl` - Room-backed

**Selector Module** (`di/RepositorySelectorModule.kt`):
```kotlin
@Provides @Singleton
fun provideTransactionRepository(db: AppDatabase): TransactionRepository {
    return if (BuildConfig.USE_FAKE_REPOSITORIES) {
        FakeTransactionRepository()
    } else {
        TransactionRepositoryImpl(db.transactionDao())
    }
}
// ... similar for other repositories
```

**To use fakes in debug**: Set `USE_FAKE_REPOSITORIES = true` in build.gradle.kts debug block.

### Room Entities
- `TransactionEntity` - with unique index on `upiRefNo`
- `CategoryEntity` - hierarchical with sortOrder
- `BudgetEntity` - unique index on (categoryId, month)
- `MerchantRuleEntity` - unique index on (merchantName, merchantVpa)
- `AccountEntity` - unique index on VPA

### DAO Flow Queries
All DAOs expose Flow-based queries for reactive UI:
- `TransactionDao`: getAllPaged, getByDateRange, getByType, searchTransactions, getMonthlyExpenseSummaries, getMonthlyIncomeSummaries, getCategoryTotals, getMerchantTotals, searchMerchants
- `CategoryDao`: getAll, getTopLevel, getChildren, getAllWithChildren
- `BudgetDao`: getByMonth, getAll, getByCategoryAndMonth
- `MerchantRuleDao`: getAllActive, findMatchingRule

---

## Spending Limit and Saving Tips

### Models
- `SpendLimit` — learned limit with baseline, limit, spent, today, daily allowance, safe-to-spend per day, projection, status (`BudgetStatus`), `isReady`.
- `SavingTip` — `id`, `type` (`SavingTipType`), `severity`, `title`, `description`, `actionLabel`, `potentialSavingPaise`.

### Use Cases
- `GetSpendLimit` — `Flow<SpendLimit>`. Uses the last 3 full months (IST), drops the largest 5% of payments, applies `savingsCutPercent`, and honours a manual limit. Ready at 20+ payments over 21+ days.
- `GetSavingsTips` — `Flow<List<SavingTip>>`. Rules: pace, category jump, repeat merchant, small payments, weekend gap, subscription, 10% projection. All on device.
- `SpendLimitCalculator` and `SavingTipsEngine` are pure and unit tested.

### Settings Keys
- `savingsCutPercent` (0..50, default 10)
- `spendingLimitMonths` (1..12, default 3)
- `spendingLimitOverridePaise` (0 = use the learned average)

### UI
- `SpendLimitCard` on Home (current month only).
- `SavingsTipsScreen` at route `savings_tips`, opened from Home and Settings.

---

## Email Connect & Review Queue

### Models
- `ReviewItem` — `id`, `merchantRaw`, `merchantClean`, `amountPaise` (Long paise), `isExpense`, `timestamp`, `source` (`"EMAIL"`), `paymentApp`, `accountLast4`, `upiRefNo`, `categoryId`, `note`, `confidence`, `rawSubject`. Helper: `toTransaction()`.

### Repository Interfaces
- `com.user.ledgerly.imap.EmailAccountRepository` — `isConnected`, `emailAddress`, `provider`, `lastSyncTime`, `syncStatus`, `connect(...)`, `disconnect()`, `saveCredentials(...)`, `clearCredentials()`, `hasStoredCredentials()`, `syncEmails(daysBack)`.
- `com.user.ledgerly.domain.enums.ReviewQueueRepository` — `observePending()`, `observePendingCount()`, `getById(id)`, `enqueue(item)`, `update(item)`, `remove(id)`, `restore(item)`.

### Use Cases
- `ObserveReviewQueue` — `invoke(): Flow<List<ReviewItem>>`, `observeCount(): Flow<Int>`.
- `ApproveReviewItem` — `invoke(id)` and `invokeWithEdits(id, editedTransaction)` insert into `TransactionRepository` and remove from queue.
- `IgnoreReviewItem` — `@Singleton` with `invoke(id)`, `undo()`, `clearUndo()`, and `ignoredItem: StateFlow<ReviewItem?>`.
- `EmailValidation` — pure validation (`validateEmail`, `validateAppPassword`, `normalizeAppPassword`).

### Fake Bindings
- `FakeEmailAccountRepository` and `FakeReviewQueueRepository` are bound in `di/RepositorySelectorModule.kt`.

---

## Version
**CONTRACT v2.0** - 2024-12-02

This contract is the single source of truth for domain models and interfaces. Any changes must be reflected here and communicated to all agents.