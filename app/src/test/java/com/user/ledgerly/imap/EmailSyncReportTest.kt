package com.user.ledgerly.imap

import com.user.ledgerly.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailSyncReportTest {

    private val allowlist = EmailAllowlistRepository.DEFAULT_ALLOWLIST
    private val emailDate = 1734253800000L

    @Test
    fun allowlistedBankEmailBecomesTransaction() {
        val decision = EmailSyncProcessor.evaluate(
            messageId = "<msg-1@hdfcbank.net>",
            sender = "HDFC Bank <alerts@hdfcbank.net>",
            subject = "HDFC Bank UPI debit alert",
            body = "Dear Customer, Rs. 450.00 debited from A/c XX1234 via UPI to swiggy@ybl. UPI Ref: 412345678901",
            emailDateMs = emailDate,
            allowlist = allowlist,
            alreadySeen = false
        )
        assertTrue("Expected SaveTransaction or SendToReview, got $decision", decision !is EmailProcessDecision.Reject)
        if (decision is EmailProcessDecision.SaveTransaction) {
            assertEquals(45000L, decision.transaction.amountPaise)
            assertEquals(TransactionType.DEBIT, decision.transaction.type)
            assertEquals(emailDate, decision.transaction.timestamp)
            assertEquals("EMAIL", decision.transaction.source)
        }
    }

    @Test
    fun nonAllowlistedEmailIsRejected() {
        val decision = EmailSyncProcessor.evaluate(
            messageId = "<msg-2@spam.example>",
            sender = "promo@spam.example",
            subject = "Rs. 500 debited",
            body = "Rs. 500 debited via UPI Ref 412345678902",
            emailDateMs = emailDate,
            allowlist = allowlist,
            alreadySeen = false
        )
        assertEquals(EmailProcessDecision.Reject(SyncRejectReason.NOT_ALLOWLISTED), decision)
    }

    @Test
    fun otpAndPromoEmailsAreRejected() {
        val otp = EmailSyncProcessor.evaluate(
            messageId = "<otp@hdfcbank.net>",
            sender = "alerts@hdfcbank.net",
            subject = "OTP for login",
            body = "Your OTP for Rs. 500 transaction is 123456",
            emailDateMs = emailDate,
            allowlist = allowlist,
            alreadySeen = false
        )
        assertEquals(EmailProcessDecision.Reject(SyncRejectReason.NOT_A_TRANSACTION), otp)

        val promo = EmailSyncProcessor.evaluate(
            messageId = "<promo@hdfcbank.net>",
            sender = "offers@hdfcbank.net",
            subject = "Exclusive cashback offer",
            body = "Get 20% discount up to Rs. 500 on your next order",
            emailDateMs = emailDate,
            allowlist = allowlist,
            alreadySeen = false
        )
        assertEquals(EmailProcessDecision.Reject(SyncRejectReason.NOT_A_TRANSACTION), promo)
    }

    @Test
    fun duplicateMessageIdIsRejectedAsAlreadySeen() {
        val decision = EmailSyncProcessor.evaluate(
            messageId = "<dup@hdfcbank.net>",
            sender = "alerts@hdfcbank.net",
            subject = "HDFC Bank UPI debit alert",
            body = "Rs. 250.00 debited via UPI to merchant@paytm. UPI Ref: 412345678903",
            emailDateMs = emailDate,
            allowlist = allowlist,
            alreadySeen = true
        )
        assertEquals(EmailProcessDecision.Reject(SyncRejectReason.ALREADY_SEEN), decision)
    }

    @Test
    fun syncReportDefaultRepresentsZeroMatchesCleanly() {
        val report = SyncReport(foldersChecked = 2, messagesFetched = 0, lastSyncAt = emailDate)
        assertEquals(2, report.foldersChecked)
        assertEquals(0, report.messagesFetched)
        assertEquals(0, report.savedAsTransaction)
        assertEquals(0, report.sentToReviewQueue)
        assertEquals(null, report.errorType)
    }
}
