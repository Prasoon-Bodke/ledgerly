package com.user.ledgerly.parser

import com.user.ledgerly.domain.model.Transaction
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ParserTest {

    @Test
    fun testParseAmount() {
        assertEquals(10000L, Transaction.parseAmount("100"))
        assertEquals(10000L, Transaction.parseAmount("100.00"))
        assertEquals(10050L, Transaction.parseAmount("100.50"))
        assertEquals(10050L, Transaction.parseAmount("100.5"))
        assertEquals(123456L, Transaction.parseAmount("1,234.56"))
        assertEquals(50L, Transaction.parseAmount("0.50"))
        assertEquals(100L, Transaction.parseAmount("1"))
    }

    @Test
    fun testFormatAmount() {
        assertEquals("₹100.00", Transaction.formatAmount(10000L))
        assertEquals("₹100.50", Transaction.formatAmount(10050L))
        assertEquals("₹1,234.56", Transaction.formatAmount(123456L))
        assertEquals("₹0.50", Transaction.formatAmount(50L))
        assertEquals("₹1.00", Transaction.formatAmount(100L))
    }
}

class HdfcParserTest {

    private val parser = HdfcParser()

    @Test
    fun testCanParseHdfc() {
        assertTrue(parser.canParse("HDFC", "UPI transaction of Rs. 100 sent to user@upi"))
        assertTrue(parser.canParse("HDFCBANK", "Rs. 500 credited via UPI from merchant@paytm"))
        assertFalse(parser.canParse("ICICI", "UPI transaction"))
    }

    @Test
    fun testParseHdfcSent() {
        val body = "Dear Customer, Rs. 250.00 debited from your account via UPI to MERCHANT@PAYTM on 15/12/2024 14:30. UPI Ref: 412345678901"
        val result = parser.parse("HDFC", body)

        assertNotNull(result)
        assertEquals("412345678901", result.upiRef)
        assertEquals(25000L, result.amountPaise)
        assertTrue(result.isExpense)
        assertEquals("HDFC Bank", result.bankName)
        assertEquals("You", result.senderName)
        assertEquals("merchant@paytm", result.receiverVpa)
    }

    @Test
    fun testParseHdfcReceived() {
        val body = "Dear Customer, Rs. 1000.00 credited to your account via UPI from FRIEND@ICICI on 15/12/2024 10:15. UPI Ref: 412345678902"
        val result = parser.parse("HDFC", body)

        assertNotNull(result)
        assertEquals("412345678902", result.upiRef)
        assertEquals(100000L, result.amountPaise)
        assertFalse(result.isExpense)
        assertEquals("friend@icici", result.senderVpa)
        assertEquals("You", result.receiverName)
    }
}

class IciciParserTest {

    private val parser = IciciParser()

    @Test
    fun testCanParseIcici() {
        assertTrue(parser.canParse("ICICI", "UPI Rs. 100 sent to user@upi"))
        assertTrue(parser.canParse("ICICIBANK", "UPI Rs. 500 received from merchant@paytm"))
        assertFalse(parser.canParse("HDFC", "UPI transaction"))
    }

    @Test
    fun testParseIciciSent() {
        val body = "UPI transaction of Rs. 150.00 sent to John Doe john@upi on 15-12-2024 14:30:00. UPI Ref: 412345678903"
        val result = parser.parse("ICICI", body)

        assertNotNull(result)
        assertEquals("412345678903", result.upiRef)
        assertEquals(15000L, result.amountPaise)
        assertTrue(result.isExpense)
        assertEquals("ICICI Bank", result.bankName)
        assertEquals("John Doe", result.receiverName)
        assertEquals("john@upi", result.receiverVpa)
    }

    @Test
    fun testParseIciciReceived() {
        val body = "UPI transaction of Rs. 2000.00 received from Jane Smith jane@paytm on 15-12-2024 10:15:00. UPI Ref: 412345678904"
        val result = parser.parse("ICICI", body)

        assertNotNull(result)
        assertEquals("412345678904", result.upiRef)
        assertEquals(200000L, result.amountPaise)
        assertFalse(result.isExpense)
        assertEquals("Jane Smith", result.senderName)
        assertEquals("jane@paytm", result.senderVpa)
    }
}

class SbiParserTest {

    private val parser = SbiParser()

    @Test
    fun testCanParseSbi() {
        assertTrue(parser.canParse("SBI", "UPI Rs. 100 debited to user@upi"))
        assertTrue(parser.canParse("STATE BANK", "UPI Rs. 500 credited from merchant@paytm"))
        assertFalse(parser.canParse("HDFC", "UPI transaction"))
    }

    @Test
    fun testParseSbiSent() {
        val body = "UPI Rs. 300.00 debited to Shop Name shop@upi on 15/12/2024 14:30. UPI Ref: 412345678905"
        val result = parser.parse("SBI", body)

        assertNotNull(result)
        assertEquals("412345678905", result.upiRef)
        assertEquals(30000L, result.amountPaise)
        assertTrue(result.isExpense)
        assertEquals("State Bank of India", result.bankName)
        assertEquals("Shop Name", result.receiverName)
        assertEquals("shop@upi", result.receiverVpa)
    }
}

class GenericUpiParserTest {

    private val parser = GenericUpiParser()

    @Test
    fun testCanParseGeneric() {
        assertTrue(parser.canParse("UNKNOWN", "UPI transaction of Rs. 100"))
        assertTrue(parser.canParse("ANYBANK", "upi payment received"))
        assertFalse(parser.canParse("BANK", "NEFT transfer"))
    }

    @Test
    fun testParseGenericSent() {
        val body = "Rs. 500 sent to merchant@upi via UPI. Ref: 412345678906"
        val result = parser.parse("UNKNOWN", body)

        assertNotNull(result)
        assertEquals("412345678906", result.upiRef)
        assertEquals(50000L, result.amountPaise)
        assertTrue(result.isExpense)
        assertEquals("You", result.senderName)
        assertEquals("merchant@upi", result.receiverVpa)
    }

    @Test
    fun testParseGenericReceived() {
        val body = "Rs. 1000 received from friend@paytm via UPI. Ref: 412345678907"
        val result = parser.parse("ANYBANK", body)

        assertNotNull(result)
        assertEquals("412345678907", result.upiRef)
        assertEquals(100000L, result.amountPaise)
        assertFalse(result.isExpense)
        assertEquals("friend@paytm", result.senderVpa)
        assertEquals("You", result.receiverName)
    }
}

class ParserManagerTest {

    private val hdfcParser = HdfcParser()
    private val iciciParser = IciciParser()
    private val sbiParser = SbiParser()
    private val axisParser = AxisParser()
    private val kotakParser = KotakParser()
    private val genericParser = GenericUpiParser()
    private val manager = ParserManager(
        hdfcParser,
        iciciParser,
        sbiParser,
        axisParser,
        kotakParser,
        GooglePayParser(),
        PhonePeParser(),
        PaytmParser(),
        genericParser
    )

    @Test
    fun testRoutesToHdfc() {
        val body = "Rs. 100 debited via UPI to merchant@paytm. Ref: 412345678901"
        val result = manager.parse("HDFC", body)
        assertNotNull(result)
        assertEquals("HDFC Bank", result.bankName)
    }

    @Test
    fun testRoutesToIcici() {
        val body = "UPI Rs. 200 sent to user@upi. Ref: 412345678902"
        val result = manager.parse("ICICI", body)
        assertNotNull(result)
        assertEquals("ICICI Bank", result.bankName)
    }

    @Test
    fun testRoutesToGeneric() {
        val body = "UPI Rs. 300 received from friend@upi. Ref: 412345678903"
        val result = manager.parse("UNKNOWN_BANK", body)
        assertNotNull(result)
        assertEquals("Unknown Bank", result.bankName)
    }
}