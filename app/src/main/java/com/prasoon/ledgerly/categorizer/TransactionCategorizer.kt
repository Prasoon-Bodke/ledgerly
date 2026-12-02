package com.prasoon.ledgerly.categorizer

import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.Transaction
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionCategorizer @Inject constructor() {

    private val categoryKeywords = mapOf(
        "Food & Dining" to listOf(
            "swiggy", "zomato", "dominos", "pizza hut", "kfc", "mcdonalds", "burger king",
            "subway", "starbucks", "cafe", "restaurant", "food", "dining", "lunch", "dinner",
            "breakfast", "coffee", "tea", "bakery", "sweet", "ice cream", "juice", "bar",
            "pub", "brewery", "mess", "canteen", "tiffin", "catering", "uber eats", "foodpanda"
        ),
        "Transport" to listOf(
            "uber", "ola", "rapido", "meru", "taxi", "cab", "auto", "rickshaw", "metro",
            "bus", "train", "irctc", "railway", "flight", "airline", "indigo", "spicejet",
            "air india", "vistara", "goair", "fuel", "petrol", "diesel", "cng", "ev charging",
            "parking", "toll", "fastag", "car wash", "service", "mechanic", "tyre", "bike",
            "scooter", "rental", "zoomcar", "revv", "myles", "bounce", "voom", "yulu"
        ),
        "Shopping" to listOf(
            "amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "snapdeal", "shopclues",
            "bigbasket", "grofers", "blinkit", "zepto", "dunzo", "swiggy instamart", "jiomart",
            "dmart", "reliance", "trends", "westside", "pantaloons", "lifestyle", "shoppers stop",
            "central", "brand factory", "outlet", "mall", "market", "shopping", "purchase",
            "order", "delivery", "cashback", "sale", "offer", "discount", "deal"
        ),
        "Bills & Utilities" to listOf(
            "electricity", "power", "water", "gas", "broadband", "internet", "wifi", "fiber",
            "airtel", "jio", "vi", "vodafone", "idea", "bsnl", "mtl", "act", "hathway",
            "mobile", "recharge", "postpaid", "prepaid", "bill", "utility", "landline",
            "dth", "tata sky", "airtel tv", "dish tv", "sun direct", "cable", "maintenance",
            "society", "rent", "emi", "loan", "insurance", "lic", "policy", "premium"
        ),
        "Entertainment" to listOf(
            "netflix", "prime video", "hotstar", "sony liv", "zee5", "voot", "mx player",
            "youtube premium", "spotify", "gaana", "jio saavn", "wynk", "apple music",
            "bookmyshow", "pvr", "inox", "cinepolis", "movie", "cinema", "theatre", "show",
            "event", "concert", "ticket", "gaming", "steam", "playstation", "xbox", "nintendo",
            "pubg", "free fire", "call of duty", "valorant", "league of legends"
        ),
        "Health & Fitness" to listOf(
            "hospital", "clinic", "doctor", "pharmacy", "medicine", "health", "medical",
            "diagnostic", "lab", "test", "blood", "scan", "mri", "ct scan", "xray", "ultrasound",
            "gym", "fitness", "yoga", "pilates", "crossfit", "trainer", "physio", "therapy",
            "dental", "dentist", "eye", "optical", "spectacles", "lens", "contact lens",
            "apollo", "fortis", "max", "manipal", "narayana", "aiims", "medanta", "cloudnine"
        ),
        "Education" to listOf(
            "school", "college", "university", "course", "training", "certification", "exam",
            "tuition", "coaching", "class", "workshop", "seminar", "conference", "book",
            "udemy", "coursera", "edx", "skillshare", "masterclass", "linkedin learning",
            "pluralsight", "khan academy", "byju", "unacademy", "vedantu", "toppr", "gradeup",
            "testbook", "oliveboard", "adda247", "wifistudy"
        ),
        "Groceries" to listOf(
            "grocery", "groceries", "supermarket", "kirana", "vegetable", "fruit", "milk",
            "bread", "egg", "rice", "dal", "atta", "flour", "oil", "spice", "masala",
            "snack", "biscuit", "chocolate", "juice", "water bottle", "soft drink",
            "detergent", "soap", "shampoo", "toothpaste", "toilet paper", "tissue",
            "cleaning", "household", "essential", "daily need", "provision", "ration"
        ),
        "Investments" to listOf(
            "mutual fund", "sip", "stock", "share", "equity", "bond", "fd", "fixed deposit",
            "rd", "recurring deposit", "ppf", "nps", "elss", "tax saver", "gold", "silver",
            "etf", "index fund", "portfolio", "investment", "zerodha", "groww", "upstox",
            "angel one", "icici direct", "hdfc securities", "kotak securities", "5paisa",
            "paytm money", "phonepe wealth", "etmoney", "kuvera", "smallcase", "tickertape"
        ),
        "Transfers" to listOf(
            "transfer", "sent to", "received from", "upi", "imp", "neft", "rtgs", "imps",
            "self transfer", "own account", "family", "friend", "relative", "parent",
            "mother", "father", "brother", "sister", "spouse", "husband", "wife",
            "child", "son", "daughter"
        )
    )

    private val defaultCategory = "Others"

    fun categorize(transaction: Transaction, categories: List<Category>): Long? {
        val description = buildDescription(transaction).lowercase()
        val categoryMap = categories.associateBy { it.name.lowercase() }

        for ((categoryName, keywords) in categoryKeywords) {
            if (keywords.any { description.contains(it) }) {
                return categoryMap[categoryName.lowercase()]?.id
            }
        }

        return categoryMap[defaultCategory.lowercase()]?.id
    }

    private fun buildDescription(transaction: Transaction): String {
        val parts = mutableListOf<String>()
        transaction.senderName?.let { parts.add(it) }
        transaction.receiverName?.let { parts.add(it) }
        transaction.senderVpa?.let { parts.add(it) }
        transaction.receiverVpa?.let { parts.add(it) }
        transaction.bankName?.let { parts.add(it) }
        return parts.joinToString(" ")
    }

    fun getSuggestedCategory(transaction: Transaction, categories: List<Category>): String? {
        val description = buildDescription(transaction).lowercase()

        for ((categoryName, keywords) in categoryKeywords) {
            if (keywords.any { description.contains(it) }) {
                return categoryName
            }
        }

        return defaultCategory
    }
}