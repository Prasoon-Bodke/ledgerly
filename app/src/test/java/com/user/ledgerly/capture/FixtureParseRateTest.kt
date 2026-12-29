package com.user.ledgerly.capture

import com.user.ledgerly.domain.model.TransactionType
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import java.io.File
import java.nio.charset.StandardCharsets

class FixtureParseRateTest {

    private val hdfcParser = HdfcParser()
    private val iciciParser = IciciParser()
    private val sbiParser = SbiParser()
    private val axisParser = AxisParser()
    private val kotakParser = KotakParser()
    private val genericParser = GenericUpiParser()
    private val parserManager = SmsParserManager(listOf(hdfcParser, iciciParser, sbiParser, axisParser, kotakParser, genericParser))

    @Test
    fun testParseRateOnMaskedFixtures() {
        val fixtureText = javaClass.classLoader
            ?.getResource("sample-sms/masked.txt")
            ?.readText(StandardCharsets.UTF_8)
            ?: File("src/test/resources/sample-sms/masked.txt").let { f ->
                if (f.exists()) f.readText(StandardCharsets.UTF_8)
                else File("app/src/test/resources/sample-sms/masked.txt").readText(StandardCharsets.UTF_8)
            }

        val lines = fixtureText.split("\n")
        val testCases = mutableListOf<TestCase>()

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue

            val parts = trimmed.split("|")
            if (parts.size >= 5) {
                testCases.add(TestCase(
                    sender = parts[0],
                    body = parts[1],
                    expectedUpiRef = parts[2],
                    expectedAmountPaise = parts[3].toLong(),
                    expectedIsExpense = parts[4].toBoolean()
                ))
            }
        }

        println("\n=== SMS Parse Rate Test on masked.txt ===")
        println("Total test cases: ${testCases.size}")

        var successCount = 0
        var failureCount = 0
        val failures = mutableListOf<String>()

        for (tc in testCases) {
            val result = parserManager.parse(tc.sender, tc.body)

            val success = result != null &&
                    result.amountPaise == tc.expectedAmountPaise &&
                    ((tc.expectedIsExpense && result.type == TransactionType.DEBIT) ||
                     (!tc.expectedIsExpense && result.type == TransactionType.CREDIT)) &&
                    result.upiRef == tc.expectedUpiRef

            if (success) {
                successCount++
            } else {
                failureCount++
                val reason = if (result == null) {
                    "NULL result"
                } else {
                    "amount=${result.amountPaise} (exp ${tc.expectedAmountPaise}), " +
                    "type=${result.type} (exp ${if (tc.expectedIsExpense) "DEBIT" else "CREDIT"}), " +
                    "upiRef=${result.upiRef} (exp ${tc.expectedUpiRef})"
                }
                failures.add("${tc.sender}: $reason\n  Body: ${tc.body}")
            }
        }

        println("Successful: $successCount")
        println("Failed: $failureCount")
        println("Parse rate: ${(successCount * 100.0 / testCases.size).toString().take(5)}%")

        if (failures.isNotEmpty()) {
            println("\nFailures:")
            for (f in failures) {
                println(f)
            }
        }

        // Assert minimum parse rate
        val parseRate = successCount.toDouble() / testCases.size
        assertTrue(parseRate >= 0.8, "Parse rate should be >= 80%, got ${(parseRate * 100).toString().take(5)}%")
    }

    @Test
    fun testNonTransactionSmsIgnored() {
        val nonTransactionSms = listOf(
            "HDFC" to "Your OTP for login is 123456",
            "ICICI" to "Congratulations! You won Rs. 1000 cashback. Click to claim.",
            "SBI" to "Your account balance is Rs. 50000.00",
            "AXIS" to "Dear customer, your verification code is 789012",
            "KOTAK" to "Special offer: Get 10% off on your next transaction",
            "HDFC" to "Your UPI PIN has been changed successfully",
            "ICICI" to "Link your Aadhaar to your account now",
            "AXIS" to "Festival offer: 5% discount on all UPI payments",
            "SBI" to "Your account XX1234 has been credited with interest",
            "KOTAK" to "Refer a friend and earn Rs. 500"
        )

        var ignoredCount = 0
        for ((sender, body) in nonTransactionSms) {
            val result = parserManager.parse(sender, body)
            if (result == null) {
                ignoredCount++
            }
        }

        println("\n=== Non-Transaction SMS Test ===")
        println("Total non-transaction SMS: ${nonTransactionSms.size}")
        println("Correctly ignored: $ignoredCount")
        println("Ignored rate: ${(ignoredCount * 100.0 / nonTransactionSms.size).toString().take(5)}%")

        assertEquals(nonTransactionSms.size, ignoredCount)
    }

    data class TestCase(
        val sender: String,
        val body: String,
        val expectedUpiRef: String,
        val expectedAmountPaise: Long,
        val expectedIsExpense: Boolean
    )
}