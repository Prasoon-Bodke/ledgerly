package com.user.ledgerly.parser

import org.junit.Assert.*
import org.junit.Test

class NotificationParserTest {

    private val googlePayParser = GooglePayParser()
    private val phonePeParser = PhonePeParser()
    private val paytmParser = PaytmParser()
    private val genericParser = GenericUpiParser()

    // ==================== Google Pay Tests ====================

    @Test
    fun testGooglePay_cantParse() {
        // GPAY parser doesn't handle bank sender patterns
        assertFalse(googlePayParser.canParse("HDFC", "Dear Customer, UPI payment of Rs. 250.00"))
    }

    @Test
    fun testGooglePay_canParsePaymentNotification() {
        val body = "Sent ₹250.00 to john@paytm. UPI Ref: TXN1234567890"
        assertTrue(googlePayParser.canParse("Google Pay", body))
    }

    @Test
    fun testGooglePay_canParseReceivedNotification() {
        val body = "Received ₹1,500.00 from sarah@gmail.com. Ref: TXN1234567891"
        assertTrue(googlePayParser.canParse("Google Pay", body))
    }

    @Test
    fun testGooglePay_parseSentPayment() {
        val body = "Sent ₹250.00 to john@paytm. UPI Ref: TXN1234567890"
        val result = googlePayParser.parse("Google Pay", body)

        assertNotNull(result)
        assertEquals("TXN1234567890", result?.upiRef)
        assertEquals(25000L, result?.amountPaise)
        assertTrue(result?.isExpense == true)
        assertEquals("john@paytm", result?.receiverVpa)
        assertEquals("john", result?.receiverName)
        assertEquals("Google Pay", result?.bankName)
    }

    @Test
    fun testGooglePay_parseReceivedPayment() {
        val body = "Received ₹1,500.00 from sarah@gmail.com. Ref: TXN1234567891"
        val result = googlePayParser.parse("Google Pay", body)

        assertNotNull(result)
        assertEquals("TXN1234567891", result?.upiRef)
        assertEquals(150000L, result?.amountPaise)
        assertTrue(result?.isExpense == false)
        assertEquals("sarah@gmail.com", result?.senderVpa)
    }

    @Test
    fun testGooglePay_hashIsComputed() {
        val body = "Sent ₹250.00 to john@paytm. UPI Ref: TXN1234567890"
        val result = googlePayParser.parse("Google Pay", body)

        assertNotNull(result?.rawTextHash)
        assertTrue(result?.rawTextHash?.isNotBlank() == true)
        assertNotEquals(body, result?.rawTextHash)
    }

    // ==================== PhonePe Tests ====================

    @Test
    fun testPhonePe_canParsePaymentNotification() {
        val body = "₹250.00 paid to john@paytm. Ref: TXN1234567890"
        assertTrue(phonePeParser.canParse("PhonePe", body))
    }

    @Test
    fun testPhonePe_canParseReceivedNotification() {
        val body = "₹1,500.00 received from sarah upi. Ref: TXN1234567891"
        assertTrue(phonePeParser.canParse("PhonePe", body))
    }

    @Test
    fun testPhonePe_parseSentPayment() {
        val body = "₹250.00 paid to john@paytm. Ref: TXN1234567890"
        val result = phonePeParser.parse("PhonePe", body)

        assertNotNull(result)
        assertEquals("TXN1234567890", result?.upiRef)
        assertEquals(25000L, result?.amountPaise)
        assertTrue(result?.isExpense == true)
        assertEquals("john@paytm", result?.receiverVpa)
        assertEquals("PhonePe", result?.bankName)
    }

    @Test
    fun testPhonePe_parseReceivedPayment() {
        val body = "₹1,500.00 received from sarah upi. Ref: TXN1234567891"
        val result = phonePeParser.parse("PhonePe", body)

        assertNotNull(result)
        assertEquals("TXN1234567891", result?.upiRef)
        assertEquals(150000L, result?.amountPaise)
        assertTrue(result?.isExpense == false)
        // The message has no VPA, only a name, so no VPA is stored.
        assertEquals(null, result?.senderVpa)
    }

    // ==================== Paytm Tests ====================

    @Test
    fun testPaytm_canParsePaymentNotification() {
        val body = "₹250.00 paid to john@paytm. Ref: TXN1234567890"
        assertTrue(paytmParser.canParse("Paytm", body))
    }

    @Test
    fun testPaytm_parseSentPayment() {
        val body = "₹250.00 paid to john@paytm. Ref: TXN1234567890"
        val result = paytmParser.parse("Paytm", body)

        assertNotNull(result)
        assertEquals("TXN1234567890", result?.upiRef)
        assertEquals(25000L, result?.amountPaise)
        assertTrue(result?.isExpense == true)
        assertEquals("john@paytm", result?.receiverVpa)
        assertEquals("Paytm", result?.bankName)
    }

    // ==================== Amount Format Tests ====================

    @Test
    fun testAmountParsing_withComma() {
        val body = "Sent ₹1,500.00 to john@paytm. UPI Ref: TXN1234567890"
        val result = googlePayParser.parse("Google Pay", body)

        assertNotNull(result)
        assertEquals(150000L, result?.amountPaise)
    }

    @Test
    fun testAmountParsing_withoutDecimal() {
        val body = "Sent ₹250 to john@paytm. Ref: TXN1234567891"
        val result = googlePayParser.parse("Google Pay", body)

        assertNotNull(result)
        assertEquals(25000L, result?.amountPaise)
    }

    @Test
    fun testAmountParsing_wholeAmount() {
        val body = "Received ₹1000.00 from friend@upi. Ref: TXN1234567892"
        val result = phonePeParser.parse("PhonePe", body)

        assertNotNull(result)
        assertEquals(100000L, result?.amountPaise)
    }

    // ==================== UPI Ref Extraction Tests ====================

    @Test
    fun testUpiRef_withRefLabel() {
        val body = "Sent ₹250.00 to john@paytm. Ref: TXN1234567890"
        val result = googlePayParser.parse("Google Pay", body)

        assertNotNull(result)
        assertEquals("TXN1234567890", result?.upiRef)
    }

    @Test
    fun testUpiRef_withUpiLabel() {
        val body = "Sent ₹250.00 to john@paytm. UPI Ref: TXN1234567891"
        val result = googlePayParser.parse("Google Pay", body)

        assertNotNull(result)
        assertEquals("TXN1234567891", result?.upiRef)
    }

    @Test
    fun testUpiRef_withTransactionId() {
        val body = "Payment of ₹1.00 completed. Transaction ID: TXN1234567892 to merchant@upi"
        val result = paytmParser.parse("Paytm", body)

        assertNotNull(result)
        assertEquals("TXN1234567892", result?.upiRef)
    }
}