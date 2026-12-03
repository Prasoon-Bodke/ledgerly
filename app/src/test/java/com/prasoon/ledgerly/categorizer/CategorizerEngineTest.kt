package com.prasoon.ledgerly.categorizer

import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.MerchantRule
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

class CategorizerEngineTest {

    private val engine = DefaultCategorizerEngine()
    private lateinit var categories: List<Category>
    private lateinit var merchantRules: List<MerchantRule>
    private lateinit var mockMerchantRuleRepo: MerchantRuleRepository

    @Before
    fun setup() {
        categories = listOf(
            Category(id = 1, name = "Food & Dining", icon = "restaurant", color = 0xFFE91E63, isSystem = true, sortOrder = 1),
            Category(id = 2, name = "Transport", icon = "directions_car", color = 0xFF2196F3, isSystem = true, sortOrder = 2),
            Category(id = 3, name = "Shopping", icon = "shopping_bag", color = 0xFF9C27B0, isSystem = true, sortOrder = 3),
            Category(id = 4, name = "Bills & Utilities", icon = "receipt", color = 0xFFFF9800, isSystem = true, sortOrder = 4),
            Category(id = 5, name = "Entertainment", icon = "movie", color = 0xFF673AB7, isSystem = true, sortOrder = 5),
            Category(id = 6, name = "Health & Fitness", icon = "local_hospital", color = 0xFFF44336, isSystem = true, sortOrder = 6),
            Category(id = 7, name = "Education", icon = "school", color = 0xFF3F51B5, isSystem = true, sortOrder = 7),
            Category(id = 8, name = "Groceries", icon = "shopping_cart", color = 0xFF4CAF50, isSystem = true, sortOrder = 8),
            Category(id = 9, name = "Investments", icon = "trending_up", color = 0xFF795548, isSystem = true, sortOrder = 9),
            Category(id = 10, name = "Transfers", icon = "swap_horiz", color = 0xFF607D8B, isSystem = true, sortOrder = 10),
            Category(id = 11, name = "Rent", icon = "home", color = 0xFF795548, isSystem = true, sortOrder = 11),
            Category(id = 12, name = "Other", icon = "more_horiz", color = 0xFF9E9E9E, isSystem = true, sortOrder = 12),
        )

        merchantRules = emptyList()
        mockMerchantRuleRepo = mock(MerchantRuleRepository::class.java)
        `when`(mockMerchantRuleRepo.findMatchingRule(anyString(), anyString())).thenReturn(null)
        `when`(mockMerchantRuleRepo.insert(any())).thenAnswer { invocation ->
            val rule = invocation.getArgument<MerchantRule>(0)
            rule.id
        }
    }

    private fun createTransaction(
        senderName: String? = "You",
        receiverName: String? = null,
        receiverVpa: String? = null,
        senderVpa: String? = null,
        bankName: String? = null,
        merchantRaw: String? = null,
        merchantClean: String? = null,
        paymentApp: String? = null
    ): Transaction {
        return Transaction(
            upiRef = "123",
            amountPaise = 10000,
            timestamp = System.currentTimeMillis(),
            senderName = senderName,
            senderVpa = senderVpa,
            receiverName = receiverName,
            receiverVpa = receiverVpa,
            bankName = bankName,
            isExpense = true,
            source = "SMS",
            rawTextHash = "hash",
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            paymentApp = paymentApp
        )
    }

    @Test
    fun testCategorizeFood_Swiggy() = runBlocking {
        val transaction = createTransaction(receiverName = "Swiggy", receiverVpa = "swiggy@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testCategorizeFood_Zomato() = runBlocking {
        val transaction = createTransaction(receiverName = "Zomato", receiverVpa = "zomato@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testCategorizeTransport_Uber() = runBlocking {
        val transaction = createTransaction(receiverName = "Uber", receiverVpa = "uber@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(2L, categoryId)
    }

    @Test
    fun testCategorizeTransport_Ola() = runBlocking {
        val transaction = createTransaction(receiverName = "Ola", receiverVpa = "ola@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(2L, categoryId)
    }

    @Test
    fun testCategorizeTransport_Rapido() = runBlocking {
        val transaction = createTransaction(receiverName = "Rapido", receiverVpa = "rapido@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(2L, categoryId)
    }

    @Test
    fun testCategorizeShopping_Amazon() = runBlocking {
        val transaction = createTransaction(receiverName = "Amazon", receiverVpa = "amazon@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(3L, categoryId)
    }

    @Test
    fun testCategorizeShopping_Flipkart() = runBlocking {
        val transaction = createTransaction(receiverName = "Flipkart", receiverVpa = "flipkart@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(3L, categoryId)
    }

    @Test
    fun testCategorizeShopping_Blinkit() = runBlocking {
        val transaction = createTransaction(receiverName = "Blinkit", receiverVpa = "blinkit@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(3L, categoryId)
    }

    @Test
    fun testCategorizeShopping_Zepto() = runBlocking {
        val transaction = createTransaction(receiverName = "Zepto", receiverVpa = "zepto@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(3L, categoryId)
    }

    @Test
    fun testCategorizeBills_Airtel() = runBlocking {
        val transaction = createTransaction(receiverName = "Airtel", receiverVpa = "airtel@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(4L, categoryId)
    }

    @Test
    fun testCategorizeBills_Jio() = runBlocking {
        val transaction = createTransaction(receiverName = "Jio", receiverVpa = "jio@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(4L, categoryId)
    }

    @Test
    fun testCategorizeEntertainment_Netflix() = runBlocking {
        val transaction = createTransaction(receiverName = "Netflix", receiverVpa = "netflix@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(5L, categoryId)
    }

    @Test
    fun testCategorizeEntertainment_Spotify() = runBlocking {
        val transaction = createTransaction(receiverName = "Spotify", receiverVpa = "spotify@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(5L, categoryId)
    }

    @Test
    fun testCategorizeHealth_Apollo() = runBlocking {
        val transaction = createTransaction(receiverName = "Apollo Hospital", receiverVpa = "apollo@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(6L, categoryId)
    }

    @Test
    fun testCategorizeEducation_Udemy() = runBlocking {
        val transaction = createTransaction(receiverName = "Udemy", receiverVpa = "udemy@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(7L, categoryId)
    }

    @Test
    fun testCategorizeGroceries_BigBasket() = runBlocking {
        val transaction = createTransaction(receiverName = "BigBasket", receiverVpa = "bigbasket@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(8L, categoryId)
    }

    @Test
    fun testCategorizeInvestments_Zerodha() = runBlocking {
        val transaction = createTransaction(receiverName = "Zerodha", receiverVpa = "zerodha@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(9L, categoryId)
    }

    @Test
    fun testCategorizeInvestments_Groww() = runBlocking {
        val transaction = createTransaction(receiverName = "Groww", receiverVpa = "groww@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(9L, categoryId)
    }

    @Test
    fun testCategorizeTransfers_Family() = runBlocking {
        val transaction = createTransaction(receiverName = "Mother", receiverVpa = "mom@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(10L, categoryId)
    }

    @Test
    fun testCategorizeRent_Landlord() = runBlocking {
        val transaction = createTransaction(receiverName = "Landlord", receiverVpa = "landlord@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(11L, categoryId)
    }

    @Test
    fun testCategorizeUnknown_FallbackToOther() = runBlocking {
        val transaction = createTransaction(receiverName = "Unknown Merchant", receiverVpa = "unknown@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(12L, categoryId)
    }

    @Test
    fun testUserRuleOverridesBuiltIn() = runBlocking {
        // User rule says "Swiggy" -> Transport (id=2)
        val userRule = MerchantRule(
            merchantName = "swiggy",
            categoryId = 2, // Transport
            priority = 100
        )
        val rules = listOf(userRule)

        val transaction = createTransaction(receiverName = "Swiggy", receiverVpa = "swiggy@upi")
        val categoryId = engine.categorize(transaction, categories, rules)
        assertEquals(2L, categoryId) // Should be Transport, not Food & Dining
    }

    @Test
    fun testUserRuleWithVpaMatch() = runBlocking {
        val userRule = MerchantRule(
            merchantName = "some name",
            merchantVpa = "custom@upi",
            categoryId = 5, // Entertainment
            priority = 100
        )
        val rules = listOf(userRule)

        val transaction = createTransaction(receiverName = "Different Name", receiverVpa = "custom@upi")
        val categoryId = engine.categorize(transaction, categories, rules)
        assertEquals(5L, categoryId) // Should match by VPA
    }

    @Test
    fun testLearnFromCorrection_CreatesNewRule() = runBlocking {
        val transaction = createTransaction(receiverName = "NewMerchant", receiverVpa = "newmerchant@upi")
        val categoryId = 5L // Entertainment

        engine.learnFromCorrection(transaction, categoryId, mockMerchantRuleRepo)

        verify(mockMerchantRuleRepo).insert(argThat { rule: MerchantRule ->
            rule.merchantName == "NewMerchant" &&
            rule.merchantVpa == "newmerchant@upi" &&
            rule.categoryId == categoryId &&
            rule.priority == 100
        })
    }

    @Test
    fun testLearnFromCorrection_UpdatesExistingRule() = runBlocking {
        val existingRule = MerchantRule(
            merchantName = "existing",
            merchantVpa = "existing@upi",
            categoryId = 1, // Food
            priority = 50
        )
        `when`(mockMerchantRuleRepo.findMatchingRule("existing", "existing@upi"))
            .thenReturn(existingRule)

        val transaction = createTransaction(receiverName = "Existing", receiverVpa = "existing@upi")
        val categoryId = 5L // Entertainment

        engine.learnFromCorrection(transaction, categoryId, mockMerchantRuleRepo)

        verify(mockMerchantRuleRepo).insert(argThat { rule: MerchantRule ->
            rule.merchantName == "existing" &&
            rule.categoryId == categoryId &&
            rule.priority == 60 // 50 + 10
        })
    }

    @Test
    fun testGetSuggestedCategory_Food() = runBlocking {
        val transaction = createTransaction(receiverName = "Swiggy", receiverVpa = "swiggy@upi")
        val categoryName = engine.getSuggestedCategory(transaction, categories, merchantRules)
        assertEquals("Food & Dining", categoryName)
    }

    @Test
    fun testGetSuggestedCategory_Transport() = runBlocking {
        val transaction = createTransaction(receiverName = "Uber", receiverVpa = "uber@upi")
        val categoryName = engine.getSuggestedCategory(transaction, categories, merchantRules)
        assertEquals("Transport", categoryName)
    }

    @Test
    fun testGetSuggestedCategory_UserRule() = runBlocking {
        val userRule = MerchantRule(
            merchantName = "swiggy",
            categoryId = 2, // Transport
            priority = 100
        )
        val rules = listOf(userRule)

        val transaction = createTransaction(receiverName = "Swiggy", receiverVpa = "swiggy@upi")
        val categoryName = engine.getSuggestedCategory(transaction, categories, rules)
        assertEquals("Transport", categoryName)
    }

    @Test
    fun testCaseInsensitiveMatching() = runBlocking {
        val transaction = createTransaction(receiverName = "SWIGGY", receiverVpa = "SWIGGY@UPI")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testPartialMatch() = runBlocking {
        val transaction = createTransaction(receiverName = "My Swiggy Order", receiverVpa = "swiggy@upi")
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testSenderNameMatching() = runBlocking {
        // For income transactions, sender is the merchant
        val transaction = createTransaction(
            senderName = "Swiggy",
            senderVpa = "swiggy@upi",
            receiverName = "You"
        )
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testMerchantRawField() = runBlocking {
        val transaction = createTransaction(
            merchantRaw = "Swiggy Platform Fee",
            receiverName = "Unknown"
        )
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testMerchantCleanField() = runBlocking {
        val transaction = createTransaction(
            merchantClean = "Zomato",
            receiverName = "Unknown"
        )
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(1L, categoryId)
    }

    @Test
    fun testPaymentAppField() = runBlocking {
        val transaction = createTransaction(
            paymentApp = "PhonePe",
            receiverName = "Unknown"
        )
        // PhonePe is not in built-in keywords, should fallback
        val categoryId = engine.categorize(transaction, categories, merchantRules)
        assertEquals(12L, categoryId)
    }
}