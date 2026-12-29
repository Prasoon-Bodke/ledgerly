package com.user.ledgerly.parser

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.entity.TransactionEntity
import com.user.ledgerly.domain.model.MonthSummary
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
import com.user.ledgerly.domain.usecase.SavingTipsEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.charset.StandardCharsets
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class SmsFilterRulesTest {

    private val sampleTimestamp = 1734253800000L // 2024-12-15T14:30:00Z

    @Test
    fun allBankSamplesInMaskedFixturesParseStrictlyWithExactMetadata() {
        val text = javaClass.classLoader
            ?.getResource("sample-sms/masked.txt")
            ?.readText(StandardCharsets.UTF_8)
            ?: File("src/test/resources/sample-sms/masked.txt").readText(StandardCharsets.UTF_8)

        val lines = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }

        assertTrue("Expected fixture lines in sample-sms/masked.txt", lines.isNotEmpty())

        println("\n=== Strict SMS Filter Results on sample-sms/masked.txt ===")
        for (line in lines) {
            val parts = line.split("|")
            assertTrue("Malformed fixture line: $line", parts.size >= 5)
            val sender = parts[0]
            val body = parts[1]
            val expectedRef = parts[2]
            val expectedAmount = parts[3].toLong()
            val expectedIsExpense = parts[4].toBoolean()

            val result = SmsFilterRules.evaluate(
                sender = sender,
                body = body,
                smsTimestamp = sampleTimestamp
            )

            if (sender == "UNKNOWN_BANK") {
                println("REJECTED | sender=$sender | reason=${(result as StrictSmsResult.Rejected).reason}")
                assertTrue(result is StrictSmsResult.Rejected)
                assertEquals(
                    SmsRejectReason.SENDER_NOT_ALLOWED,
                    (result as StrictSmsResult.Rejected).reason
                )
            } else {
                assertTrue(
                    "Expected Accepted for $sender, got $result",
                    result is StrictSmsResult.Accepted
                )
                val accepted = result as StrictSmsResult.Accepted
                assertEquals(expectedAmount, accepted.amountPaise)
                assertEquals(
                    if (expectedIsExpense) TransactionType.DEBIT else TransactionType.CREDIT,
                    accepted.type
                )
                assertEquals(sampleTimestamp, accepted.timestamp)
                assertEquals(expectedRef, accepted.upiRef)
                assertTrue(accepted.counterpartyClean.isNotBlank())
                println(
                    "ACCEPTED | sender=$sender | type=${accepted.type} | amount=${accepted.amountPaise} " +
                        "| ref=${accepted.upiRef} | counterparty=${accepted.counterpartyClean}"
                )
            }
        }
    }

    @Test
    fun rejectsAllJunkSmsWithSpecificReason() {
        val junkCases = listOf(
            Triple("+919876543210", "Rs. 500 debited to shop@upi via UPI Ref 412345678999", SmsRejectReason.SENDER_NOT_ALLOWED),
            Triple("HDFCBK", "Your OTP for Rs. 500 transaction is 123456. Do not share.", SmsRejectReason.OTP),
            Triple("ICICIB", "Special offer: Get 20% discount up to Rs. 500 on your next order!", SmsRejectReason.PROMO),
            Triple("SBIINB", "Ramesh has requested Rs. 400 on UPI. Collect request expires soon.", SmsRejectReason.REQUEST),
            Triple("AXISBK", "Your UPI autopay mandate of Rs. 199 will be debited on 1st.", SmsRejectReason.MANDATE),
            Triple("KOTAKB", "Your credit card bill due date is 25 Dec. Total amount due Rs. 4,500.", SmsRejectReason.BILL_DUE),
            Triple("HDFCBK", "Available balance in A/c XX1234 is Rs. 12,345.67.", SmsRejectReason.BALANCE_ONLY),
            Triple("ICICIB", "UPI payment of Rs. 250.00 to merchant@upi failed. Ref 412345678900.", SmsRejectReason.FAILED),
            Triple("HDFCBK", "Thank you for using HDFC UPI services.", SmsRejectReason.UNCLEAR_DIRECTION),
            Triple("HDFCBK", "Rs. 500 debited and Rs. 500 credited back via UPI Ref 412345678911.", SmsRejectReason.UNCLEAR_DIRECTION),
            Triple("HDFCBK", "Amount debited from your account via UPI Ref 412345678912.", SmsRejectReason.NO_AMOUNT),
            Triple("HDFCBK", "Rs. 500 debited from your account today.", SmsRejectReason.MISSING_UPI_IDENTIFIER)
        )

        println("\n=== Strict SMS Filter JUNK Rejection Results ===")
        for ((sender, body, expectedReason) in junkCases) {
            val result = SmsFilterRules.evaluate(sender, body, sampleTimestamp)
            assertTrue("Expected Rejected for $body, got $result", result is StrictSmsResult.Rejected)
            val reason = (result as StrictSmsResult.Rejected).reason
            println("REJECTED | sender=$sender | reason=$reason (expected=$expectedReason)")
            assertEquals(expectedReason, reason)
        }
    }

    @Test
    fun rejectsMissingTimestampInsteadOfDefaultingToNow() {
        val result = SmsFilterRules.evaluate(
            sender = "HDFCBK",
            body = "Rs. 250.00 debited from your account via UPI to shop@ybl. UPI Ref: 412345678901",
            smsTimestamp = 0L
        )
        assertEquals(StrictSmsResult.Rejected(SmsRejectReason.MISSING_TIMESTAMP), result)
    }

    @Test
    fun duplicateSmsInsertsOnlyOnceAndResetDeletesOnlySmsRows() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.transactionDao()
            val accepted = SmsFilterRules.evaluate(
                sender = "HDFCBK",
                body = "Dear Customer, Rs. 250.00 debited via UPI to MERCHANT@PAYTM. UPI Ref: 412345678901",
                smsTimestamp = sampleTimestamp
            ) as StrictSmsResult.Accepted

            val smsEntity = TransactionEntity(
                upiRefNo = accepted.upiRef,
                amountPaise = accepted.amountPaise,
                type = accepted.type,
                timestamp = accepted.timestamp,
                merchantRaw = accepted.counterpartyRaw,
                merchantClean = accepted.counterpartyClean,
                categoryId = null,
                accountLast4 = accepted.accountLast4,
                paymentApp = accepted.bankName,
                source = "SMS",
                sourceId = accepted.sourceId,
                note = null
            )
            val manualEntity = TransactionEntity(
                upiRefNo = null,
                amountPaise = 50000L,
                type = TransactionType.DEBIT,
                timestamp = sampleTimestamp,
                merchantRaw = "Coffee Shop",
                merchantClean = "Coffee Shop",
                categoryId = null,
                accountLast4 = null,
                paymentApp = "Manual",
                source = "MANUAL",
                sourceId = "manual-1",
                note = null
            )

            assertTrue(dao.insert(smsEntity) > 0L)
            assertEquals(-1L, dao.insert(smsEntity)) // duplicate ignored by unique index
            assertNotNull(dao.getBySourceAndSourceId("SMS", accepted.sourceId))
            assertTrue(dao.insert(manualEntity) > 0L)

            val deleted = dao.deleteBySource("SMS")
            assertEquals(1, deleted)
            assertNull(dao.getBySourceAndSourceId("SMS", accepted.sourceId))
            assertNotNull(dao.getBySourceAndSourceId("MANUAL", "manual-1"))
        } finally {
            db.close()
        }
    }

    @Test
    fun insightsNeverEmitUnknownMerchantTipAndRequireAtLeastThreePayments() {
        val today = LocalDate.of(2024, 12, 20)
        val unknownTxs = (1..5).map { idx ->
            Transaction(
                upiRef = "REF$idx",
                amountPaise = 10000L,
                timestamp = sampleTimestamp + idx * 60_000L,
                merchantClean = "Unknown merchant",
                source = "SMS",
                type = TransactionType.DEBIT
            )
        }
        val unknownTips = SavingTipsEngine.generate(
            currentMonthTransactions = unknownTxs,
            baselineTransactions = emptyList(),
            baselineMonths = 1,
            categoryNames = emptyMap(),
            spendLimit = SpendLimit.NotReady,
            today = today
        )
        assertFalse(unknownTips.any { it.title.contains("Unknown", ignoreCase = true) })

        val twoRealTxs = (1..2).map { idx ->
            Transaction(
                upiRef = "REAL2_$idx",
                amountPaise = 20000L,
                timestamp = sampleTimestamp + idx * 60_000L,
                merchantClean = "Swiggy",
                source = "SMS",
                type = TransactionType.DEBIT
            )
        }
        val twoTips = SavingTipsEngine.generate(
            currentMonthTransactions = twoRealTxs,
            baselineTransactions = emptyList(),
            baselineMonths = 1,
            categoryNames = emptyMap(),
            spendLimit = SpendLimit.NotReady,
            today = today
        )
        assertFalse(twoTips.any { it.title.startsWith("You paid Swiggy") })

        val threeRealTxs = (1..3).map { idx ->
            Transaction(
                upiRef = "REAL3_$idx",
                amountPaise = 20000L,
                timestamp = sampleTimestamp + idx * 60_000L,
                merchantClean = "Swiggy",
                source = "SMS",
                type = TransactionType.DEBIT
            )
        }
        val threeTips = SavingTipsEngine.generate(
            currentMonthTransactions = threeRealTxs,
            baselineTransactions = emptyList(),
            baselineMonths = 1,
            categoryNames = emptyMap(),
            spendLimit = SpendLimit.NotReady,
            today = today
        )
        assertTrue(threeTips.any { it.title == "You paid Swiggy 3 times" })
    }

    @Test
    fun monthSummaryLeavesLimitNullWhenUnsetAndComputesWhenSet() {
        val unset = MonthSummary(
            month = "2024-12",
            totalIncomePaise = 500000L,
            totalExpensePaise = 200000L,
            netPaise = 300000L,
            transactionCount = 4
        )
        assertNull(unset.limitPaise)
        assertNull(unset.remainingPaise)
        assertNull(unset.usedPercent)
        assertEquals(200000L, unset.spentPaise)
        assertEquals(500000L, unset.receivedPaise)

        val set = unset.copy(
            limitPaise = 400000L,
            remainingPaise = 200000L,
            usedPercent = 50f
        )
        assertEquals(400000L, set.limitPaise)
        assertEquals(200000L, set.remainingPaise)
        assertEquals(50f, set.usedPercent)
    }
}
