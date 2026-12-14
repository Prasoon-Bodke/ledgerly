package com.user.ledgerly.categorizer

import com.user.ledgerly.domain.model.Category
import com.user.ledgerly.domain.model.Transaction
import org.junit.Assert.*
import org.junit.Test

class TransactionCategorizerTest {

    private val categorizer = TransactionCategorizer()

    private val categories = listOf(
        Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63.toInt()),
        Category(id = 2, name = "Transport", icon = "directions_car", color = 0xFF2196F3.toInt()),
        Category(id = 3, name = "Shopping", icon = "shopping_bag", color = 0xFF9C27B0.toInt()),
        Category(id = 4, name = "Bills & Utilities", icon = "receipt", color = 0xFFFF9800.toInt()),
        Category(id = 5, name = "Entertainment", icon = "movie", color = 0xFF673AB7.toInt()),
        Category(id = 6, name = "Health & Fitness", icon = "local_hospital", color = 0xFFF44336.toInt()),
        Category(id = 7, name = "Education", icon = "school", color = 0xFF3F51B5.toInt()),
        Category(id = 8, name = "Groceries", icon = "shopping_cart", color = 0xFF4CAF50.toInt()),
        Category(id = 9, name = "Investments", icon = "trending_up", color = 0xFF795548.toInt()),
        Category(id = 10, name = "Transfers", icon = "swap_horiz", color = 0xFF607D8B.toInt()),
        Category(id = 11, name = "Others", icon = "more_horiz", color = 0xFF9E9E9E.toInt())
    )

    @Test
    fun testCategorizeFood() {
        val transaction = Transaction(
            upiRef = "123",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Swiggy",
            receiverVpa = "swiggy@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testCategorizeTransport() {
        val transaction = Transaction(
            upiRef = "124",
            amountPaise = 20000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Uber",
            receiverVpa = "uber@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(2L, categoryId)
    }

    @Test
    fun testCategorizeShopping() {
        val transaction = Transaction(
            upiRef = "125",
            amountPaise = 50000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Amazon",
            receiverVpa = "amazon@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(3L, categoryId)
    }

    @Test
    fun testCategorizeBills() {
        val transaction = Transaction(
            upiRef = "126",
            amountPaise = 30000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Airtel",
            receiverVpa = "airtel@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(4L, categoryId)
    }

    @Test
    fun testCategorizeEntertainment() {
        val transaction = Transaction(
            upiRef = "127",
            amountPaise = 50000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Netflix",
            receiverVpa = "netflix@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(5L, categoryId)
    }

    @Test
    fun testCategorizeHealth() {
        val transaction = Transaction(
            upiRef = "128",
            amountPaise = 150000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Apollo Hospital",
            receiverVpa = "apollo@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(6L, categoryId)
    }

    @Test
    fun testCategorizeEducation() {
        val transaction = Transaction(
            upiRef = "129",
            amountPaise = 200000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Udemy",
            receiverVpa = "udemy@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(7L, categoryId)
    }

    @Test
    fun testCategorizeGroceries() {
        val transaction = Transaction(
            upiRef = "130",
            amountPaise = 80000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "BigBasket",
            receiverVpa = "bigbasket@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(8L, categoryId)
    }

    @Test
    fun testCategorizeInvestments() {
        val transaction = Transaction(
            upiRef = "131",
            amountPaise = 500000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Zerodha",
            receiverVpa = "zerodha@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(9L, categoryId)
    }

    @Test
    fun testCategorizeTransfers() {
        val transaction = Transaction(
            upiRef = "132",
            amountPaise = 100000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Mother",
            receiverVpa = "mom@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(10L, categoryId)
    }

    @Test
    fun testCategorizeUnknown() {
        val transaction = Transaction(
            upiRef = "133",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Unknown Merchant",
            receiverVpa = "unknown@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryId = categorizer.categorize(transaction, categories)
        assertEquals(11L, categoryId)
    }

    @Test
    fun testGetSuggestedCategory() {
        val transaction = Transaction(
            upiRef = "134",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            senderName = "You",
            receiverName = "Zomato",
            receiverVpa = "zomato@upi",
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash"
        )
        val categoryName = categorizer.getSuggestedCategory(transaction, categories)
        assertEquals("Food & Dining", categoryName)
    }
}