package com.prasoon.ledgerly.categorizer

import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.MerchantRule
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Interface for categorization engines.
 * Allows plugging in different implementations (rule-based, ML-based, etc.)
 */
interface CategorizerEngine {
    /**
     * Categorize a transaction using the engine's logic.
     * Returns the category ID if a match is found, null otherwise.
     */
    suspend fun categorize(
        transaction: Transaction,
        categories: List<Category>,
        merchantRules: List<MerchantRule>
    ): Long?

    /**
     * Get suggested category name for display purposes.
     */
    suspend fun getSuggestedCategory(
        transaction: Transaction,
        categories: List<Category>,
        merchantRules: List<MerchantRule>
    ): String?

    /**
     * Learn from user correction - save a merchant rule for future use.
     */
    suspend fun learnFromCorrection(
        transaction: Transaction,
        categoryId: Long,
        merchantRulesRepo: MerchantRuleRepository
    )
}

/**
 * Repository interface for merchant rules - implemented by MerchantRuleRepositoryImpl
 */
interface MerchantRuleRepository {
    suspend fun insert(rule: MerchantRule): Long
    suspend fun findMatchingRule(merchantName: String, merchantVpa: String?): MerchantRule?
    fun getAllActive(): Flow<List<MerchantRule>>
}

/**
 * Default rule-based categorizer engine implementation.
 * Priority order:
 * 1. User-defined MerchantRule (highest priority)
 * 2. Built-in keyword map for common Indian merchants
 * 3. Fallback to "Other" category
 */
class DefaultCategorizerEngine : CategorizerEngine {

    // Built-in keyword map for common Indian merchants
    // Ordered by specificity - more specific merchants first
    private val builtInKeywords = mapOf(
        // Food & Dining
        "Food & Dining" to listOf(
            "swiggy", "zomato", "dominos", "pizza hut", "kfc", "mcdonalds", "burger king",
            "subway", "starbucks", "cafe", "restaurant", "food", "dining", "lunch", "dinner",
            "breakfast", "coffee", "tea", "bakery", "sweet", "ice cream", "juice", "bar",
            "pub", "brewery", "mess", "canteen", "tiffin", "catering", "uber eats", "foodpanda"
        ),
        // Transport
        "Transport" to listOf(
            "uber", "ola", "rapido", "meru", "taxi", "cab", "auto", "rickshaw", "metro",
            "bus", "train", "irctc", "railway", "flight", "airline", "indigo", "spicejet",
            "air india", "vistara", "goair", "fuel", "petrol", "diesel", "cng", "ev charging",
            "parking", "toll", "fastag", "car wash", "service", "mechanic", "tyre", "bike",
            "scooter", "rental", "zoomcar", "revv", "myles", "bounce", "voom", "yulu"
        ),
        // Shopping
        "Shopping" to listOf(
            "amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "snapdeal", "shopclues",
            "bigbasket", "grofers", "blinkit", "zepto", "dunzo", "swiggy instamart", "jiomart",
            "dmart", "reliance", "trends", "westside", "pantaloons", "lifestyle", "shoppers stop",
            "central", "brand factory", "outlet", "mall", "market", "shopping", "purchase",
            "order", "delivery", "cashback", "sale", "offer", "discount", "deal"
        ),
        // Bills & Utilities
        "Bills & Utilities" to listOf(
            "electricity", "power", "water", "gas", "broadband", "internet", "wifi", "fiber",
            "airtel", "jio", "vi", "vodafone", "idea", "bsnl", "mtl", "act", "hathway",
            "mobile", "recharge", "postpaid", "prepaid", "bill", "utility", "landline",
            "dth", "tata sky", "airtel tv", "dish tv", "sun direct", "cable", "maintenance",
            "society", "rent", "emi", "loan", "insurance", "lic", "policy", "premium"
        ),
        // Entertainment
        "Entertainment" to listOf(
            "netflix", "prime video", "hotstar", "sony liv", "zee5", "voot", "mx player",
            "youtube premium", "spotify", "gaana", "jio saavn", "wynk", "apple music",
            "bookmyshow", "pvr", "inox", "cinepolis", "movie", "cinema", "theatre", "show",
            "event", "concert", "ticket", "gaming", "steam", "playstation", "xbox", "nintendo",
            "pubg", "free fire", "call of duty", "valorant", "league of legends"
        ),
        // Health & Fitness
        "Health & Fitness" to listOf(
            "hospital", "clinic", "doctor", "pharmacy", "medicine", "health", "medical",
            "diagnostic", "lab", "test", "blood", "scan", "mri", "ct scan", "xray", "ultrasound",
            "gym", "fitness", "yoga", "pilates", "crossfit", "trainer", "physio", "therapy",
            "dental", "dentist", "eye", "optical", "spectacles", "lens", "contact lens",
            "apollo", "fortis", "max", "manipal", "narayana", "aiims", "medanta", "cloudnine"
        ),
        // Education
        "Education" to listOf(
            "school", "college", "university", "course", "training", "certification", "exam",
            "tuition", "coaching", "class", "workshop", "seminar", "conference", "book",
            "udemy", "coursera", "edx", "skillshare", "masterclass", "linkedin learning",
            "pluralsight", "khan academy", "byju", "unacademy", "vedantu", "toppr", "gradeup",
            "testbook", "oliveboard", "adda247", "wifistudy"
        ),
        // Groceries
        "Groceries" to listOf(
            "grocery", "groceries", "supermarket", "kirana", "vegetable", "fruit", "milk",
            "bread", "egg", "rice", "dal", "atta", "flour", "oil", "spice", "masala",
            "snack", "biscuit", "chocolate", "juice", "water bottle", "soft drink",
            "detergent", "soap", "shampoo", "toothpaste", "toilet paper", "tissue",
            "cleaning", "household", "essential", "daily need", "provision", "ration"
        ),
        // Investments
        "Investments" to listOf(
            "mutual fund", "sip", "stock", "share", "equity", "bond", "fd", "fixed deposit",
            "rd", "recurring deposit", "ppf", "nps", "elss", "tax saver", "gold", "silver",
            "etf", "index fund", "portfolio", "investment", "zerodha", "groww", "upstox",
            "angel one", "icici direct", "hdfc securities", "kotak securities", "5paisa",
            "paytm money", "phonepe wealth", "etmoney", "kuvera", "smallcase", "tickertape"
        ),
        // Transfers
        "Transfers" to listOf(
            "transfer", "sent to", "received from", "upi", "imp", "neft", "rtgs", "imps",
            "self transfer", "own account", "family", "friend", "relative", "parent",
            "mother", "father", "brother", "sister", "spouse", "husband", "wife",
            "child", "son", "daughter"
        ),
        // Rent
        "Rent" to listOf(
            "rent", "landlord", "lease", "deposit", "pg", "paying guest", "hostel"
        )
    )

    private val fallbackCategoryName = "Other"

    override suspend fun categorize(
        transaction: Transaction,
        categories: List<Category>,
        merchantRules: List<MerchantRule>
    ): Long? {
        val categoryMap = categories.associateBy { it.name.lowercase() }

        // Step 1: Check user-defined merchant rules (highest priority)
        // Rules are already sorted by priority DESC from the repository
        for (rule in merchantRules) {
            if (rule.matches(transaction)) {
                return categoryMap[rule.categoryId]?.id ?: categoryMap[rule.categoryId.toString().lowercase()]?.id
                    ?: categoryMap.values.firstOrNull { it.id == rule.categoryId }?.id
            }
        }

        // Step 2: Check built-in keyword map
        val description = buildDescription(transaction).lowercase()
        for ((categoryName, keywords) in builtInKeywords) {
            if (keywords.any { description.contains(it) }) {
                return categoryMap[categoryName.lowercase()]?.id
            }
        }

        // Step 3: Fallback to "Other"
        return categoryMap[fallbackCategoryName.lowercase()]?.id
    }

    override suspend fun getSuggestedCategory(
        transaction: Transaction,
        categories: List<Category>,
        merchantRules: List<MerchantRule>
    ): String? {
        val categoryMap = categories.associateBy { it.name.lowercase() }

        // Step 1: Check user-defined merchant rules
        for (rule in merchantRules) {
            if (rule.matches(transaction)) {
                return categories.firstOrNull { it.id == rule.categoryId }?.name
            }
        }

        // Step 2: Check built-in keyword map
        val description = buildDescription(transaction).lowercase()
        for ((categoryName, keywords) in builtInKeywords) {
            if (keywords.any { description.contains(it) }) {
                return categoryName
            }
        }

        // Step 3: Fallback
        return fallbackCategoryName
    }

    override suspend fun learnFromCorrection(
        transaction: Transaction,
        categoryId: Long,
        merchantRulesRepo: MerchantRuleRepository
    ) {
        val merchantName = extractMerchantName(transaction)
        val merchantVpa = extractMerchantVpa(transaction)

        // Check if rule already exists
        val existingRule = merchantRulesRepo.findMatchingRule(merchantName, merchantVpa)
        if (existingRule != null) {
            // Update existing rule with new category and increment priority
            val updatedRule = existingRule.copy(
                categoryId = categoryId,
                priority = existingRule.priority + 10, // Boost priority for user-confirmed rules
                updatedAt = System.currentTimeMillis()
            )
            merchantRulesRepo.insert(updatedRule)
        } else {
            // Create new merchant rule with high priority
            val newRule = MerchantRule(
                merchantName = merchantName,
                merchantVpa = merchantVpa,
                categoryId = categoryId,
                priority = 100, // High priority for user-created rules
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            merchantRulesRepo.insert(newRule)
        }
    }

    private fun buildDescription(transaction: Transaction): String {
        val parts = mutableListOf<String>()
        transaction.senderName?.let { parts.add(it) }
        transaction.receiverName?.let { parts.add(it) }
        transaction.senderVpa?.let { parts.add(it) }
        transaction.receiverVpa?.let { parts.add(it) }
        transaction.bankName?.let { parts.add(it) }
        transaction.merchantRaw?.let { parts.add(it) }
        transaction.merchantClean?.let { parts.add(it) }
        transaction.paymentApp?.let { parts.add(it) }
        return parts.joinToString(" ")
    }

    private fun extractMerchantName(transaction: Transaction): String {
        // Prefer clean merchant name, then receiver/sender name
        return transaction.merchantClean
            ?: transaction.receiverName
            ?: transaction.senderName
            ?: transaction.merchantRaw
            ?: "Unknown Merchant"
    }

    private fun extractMerchantVpa(transaction: Transaction): String? {
        return transaction.receiverVpa ?: transaction.senderVpa
    }
}