package com.prasoon.ledgerly.capture

import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.domain.model.TransactionType
import org.junit.Assert.*
import org.junit.Test

class BankSmsParserTest {

    private val hdfcParser = HdfcParser()
    private val iciciParser = IciciParser()
    private val sbiParser = SbiParser()
    private val axisParser = AxisParser()
    private val kotakParser = KotakParser()
    private val genericParser = GenericUpiParser()
    private val parserManager = SmsParserManager(listOf(hdfcParser, iciciParser, sbiParser, axisParser, kotakParser, genericParser))

    @Test
    fun testHdfcParserCanParse() {
        assertTrue(hdfcParser.canParse("HDFC", "UPI transaction"))
        assertTrue(hdfcParser.canParse("HDFCBANK", "upi payment"))
        assertFalse(hdfcParser.canParse("ICICI", "UPI transaction"))
    }

    @Test
    fun testHdfcParserDebited() {
        val sender = "HDFC"
        val body = "Dear Customer, Rs. 250.00 debited from your account via UPI to MERCHANT@PAYTM on 15/12/2024 14:30. UPI Ref: 412345678901"
        val result = hdfcParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(25000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("412345678901", result.upiRef)
        assertEquals("MERCHANT@PAYTM", result.merchantRaw)
        assertEquals("Merchant Paytm", result.merchantClean)
        assertEquals("HDFC", result.rawSender)
    }

    @Test
    fun testHdfcParserCredited() {
        val sender = "HDFC"
        val body = "Dear Customer, Rs. 1000.00 credited to your account via UPI from FRIEND@ICICI on 15/12/2024 10:15. UPI Ref: 412345678902"
        val result = hdfcParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(100000L, result!!.amountPaise)
        assertEquals(TransactionType.CREDIT, result.type)
        assertEquals("412345678902", result.upiRef)
        assertEquals("FRIEND@ICICI", result.merchantRaw)
        assertEquals("Friend Icici", result.merchantClean)
    }

    @Test
    fun testHdfcParserWithSalary() {
        val sender = "HDFC"
        val body = "Rs. 5000.00 credited via UPI from salary@company on 01/01/2024 09:00. UPI Ref: 412345678909"
        val result = hdfcParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(500000L, result!!.amountPaise)
        assertEquals(TransactionType.CREDIT, result.type)
        assertEquals("412345678909", result.upiRef)
    }

    @Test
    fun testIciciParserCanParse() {
        assertTrue(iciciParser.canParse("ICICI", "UPI transaction"))
        assertTrue(iciciParser.canParse("ICICIBANK", "upi payment"))
        assertFalse(iciciParser.canParse("HDFC", "UPI transaction"))
    }

    @Test
    fun testIciciParserSent() {
        val sender = "ICICI"
        val body = "UPI transaction of Rs. 150.00 sent to John Doe john@upi on 15-12-2024 14:30:00. UPI Ref: 412345678903"
        val result = iciciParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(15000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("412345678903", result.upiRef)
        assertEquals("John Doe john@upi", result.merchantRaw)
        assertEquals("John Doe John Upi", result.merchantClean)
    }

    @Test
    fun testIciciParserReceived() {
        val sender = "ICICI"
        val body = "UPI transaction of Rs. 2000.00 received from Jane Smith jane@paytm on 15-12-2024 10:15:00. UPI Ref: 412345678904"
        val result = iciciParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(200000L, result!!.amountPaise)
        assertEquals(TransactionType.CREDIT, result.type)
        assertEquals("412345678904", result.upiRef)
        assertEquals("Jane Smith jane@paytm", result.merchantRaw)
        assertEquals("Jane Smith Jane Paytm", result.merchantClean)
    }

    @Test
    fun testIciciParserPaidTo() {
        val sender = "ICICI"
        val body = "UPI Rs. 1200.00 paid to electricity@board on 10/01/2024 16:45:00. UPI Ref: 412345678910"
        val result = iciciParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(120000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("412345678910", result.upiRef)
        assertEquals("electricity@board", result.merchantRaw)
        assertEquals("Electricity Board", result.merchantClean)
    }

    @Test
    fun testSbiParserCanParse() {
        assertTrue(sbiParser.canParse("SBI", "UPI transaction"))
        assertTrue(sbiParser.canParse("STATE BANK", "upi payment"))
        assertFalse(sbiParser.canParse("HDFC", "UPI transaction"))
    }

    @Test
    fun testSbiParserDebited() {
        val sender = "SBI"
        val body = "UPI Rs. 300.00 debited to Shop Name shop@upi on 15/12/2024 14:30. UPI Ref: 412345678905"
        val result = sbiParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(30000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("412345678905", result.upiRef)
        assertEquals("Shop Name shop@upi", result.merchantRaw)
        assertEquals("Shop Name Shop Upi", result.merchantClean)
    }

    @Test
    fun testAxisParserCanParse() {
        assertTrue(axisParser.canParse("AXIS", "UPI transaction"))
        assertFalse(axisParser.canParse("HDFC", "UPI transaction"))
    }

    @Test
    fun testAxisParserSent() {
        val sender = "AXIS"
        val body = "Rs. 500 sent to merchant@upi via UPI. Ref: 412345678906"
        val result = axisParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(50000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("412345678906", result.upiRef)
        assertEquals("merchant@upi", result.merchantRaw)
        assertEquals("Merchant Upi", result.merchantClean)
    }

    @Test
    fun testKotakParserCanParse() {
        assertTrue(kotakParser.canParse("KOTAK", "UPI transaction"))
        assertFalse(kotakParser.canParse("HDFC", "UPI transaction"))
    }

    @Test
    fun testKotakParserReceived() {
        val sender = "KOTAK"
        val body = "Rs. 1000 received from friend@paytm via UPI. Ref: 412345678907"
        val result = kotakParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(100000L, result!!.amountPaise)
        assertEquals(TransactionType.CREDIT, result.type)
        assertEquals("412345678907", result.upiRef)
        assertEquals("friend@paytm", result.merchantRaw)
        assertEquals("Friend Paytm", result.merchantClean)
    }

    @Test
    fun testGenericParserCanParse() {
        assertTrue(genericParser.canParse("UNKNOWN", "UPI payment"))
        assertTrue(genericParser.canParse("ANYBANK", "upi transaction"))
        assertFalse(genericParser.canParse("BANK", "NEFT transfer"))
    }

    @Test
    fun testGenericParserCompleted() {
        val sender = "UNKNOWN_BANK"
        val body = "UPI payment of Rs. 750.00 to grocery@upi completed. UPI Ref: 412345678908"
        val result = genericParser.parse(sender, body)

        assertNotNull(result)
        assertEquals(75000L, result!!.amountPaise)
        assertEquals(TransactionType.DEBIT, result.type)
        assertEquals("412345678908", result.upiRef)
        assertEquals("grocery@upi", result.merchantRaw)
        assertEquals("Grocery Upi", result.merchantClean)
    }

    @Test
    fun testParserManagerRoutesCorrectly() {
        // HDFC
        val hdfcResult = parserManager.parse("HDFC", "Rs. 250 debited via UPI to MERCHANT@PAYTM. UPI Ref: 412345678901")
        assertNotNull(hdfcResult)
        assertEquals("HDFC", hdfcResult!!.rawSender)

        // ICICI
        val iciciResult = parserManager.parse("ICICI", "UPI Rs. 150 sent to john@upi. UPI Ref: 412345678903")
        assertNotNull(iciciResult)
        assertEquals("ICICI", iciciResult!!.rawSender)

        // SBI
        val sbiResult = parserManager.parse("SBI", "UPI Rs. 300 debited to shop@upi. UPI Ref: 412345678905")
        assertNotNull(sbiResult)
        assertEquals("SBI", sbiResult!!.rawSender)

        // AXIS
        val axisResult = parserManager.parse("AXIS", "Rs. 500 sent to merchant@upi. Ref: 412345678906")
        assertNotNull(axisResult)
        assertEquals("AXIS", axisResult!!.rawSender)

        // KOTAK
        val kotakResult = parserManager.parse("KOTAK", "Rs. 1000 received from friend@paytm. Ref: 412345678907")
        assertNotNull(kotakResult)
        assertEquals("KOTAK", kotakResult!!.rawSender)

        // Generic fallback
        val genericResult = parserManager.parse("UNKNOWN", "UPI payment of Rs. 750 to grocery@upi completed. UPI Ref: 412345678908")
        assertNotNull(genericResult)
        assertEquals("UNKNOWN", genericResult!!.rawSender)
    }

    @Test
    fun testOtpSmsIgnored() {
        val sender = "HDFC"
        val body = "Your OTP is 123456. Do not share with anyone."
        val result = hdfcParser.parse(sender, body)
        assertNull(result)
    }

    @Test
    fun testPromoSmsIgnored() {
        val sender = "HDFC"
        val body = "Congratulations! You won a cashback offer. Click here to claim."
        val result = hdfcParser.parse(sender, body)
        assertNull(result)
    }

    @Test
    fun testBalanceOnlySmsIgnored() {
        val sender = "HDFC"
        val body = "Your account balance is Rs. 10000.00"
        val result = hdfcParser.parse(sender, body)
        assertNull(result)
    }

    @Test
    fun testVerificationCodeIgnored() {
        val sender = "ICICI"
        val body = "Your verification code is 789012 for UPI registration."
        val result = iciciParser.parse(sender, body)
        assertNull(result)
    }

    @Test
    fun testRewardSmsIgnored() {
        val sender = "SBI"
        val body = "You have earned reward points. Check your balance."
        val result = sbiParser.parse(sender, body)
        assertNull(result)
    }

    @Test
    fun testNormalizeMerchantStripsSuffixes() {
        val parser = HdfcParser()
        assertEquals("Merchant Paytm", parser.normalizeMerchant("MERCHANT@PAYTM"))
        assertEquals("Friend Icici", parser.normalizeMerchant("FRIEND@ICICI"))
        assertEquals("Shop Upi", parser.normalizeMerchant("shop@upi"))
        assertEquals("Grocery Upi", parser.normalizeMerchant("grocery@upi"))
        assertEquals("Merchant Okaxis", parser.normalizeMerchant("MERCHANT@OKAXIS"))
        assertEquals("Merchant Ybl", parser.normalizeMerchant("MERCHANT@YBL"))
    }

    @Test
    fun testNormalizePaymentApp() {
        val parser = HdfcParser()
        assertEquals("HDFC", parser.normalizePaymentApp("HDFC"))
        assertEquals("HDFC", parser.normalizePaymentApp("HDFCBANK"))
        assertEquals("ICICI", parser.normalizePaymentApp("ICICI"))
        assertEquals("ICICI", parser.normalizePaymentApp("ICICIBANK"))
        assertEquals("SBI", parser.normalizePaymentApp("SBI"))
        assertEquals("SBI", parser.normalizePaymentApp("STATE BANK"))
        assertEquals("AXIS", parser.normalizePaymentApp("AXIS"))
        assertEquals("KOTAK", parser.normalizePaymentApp("KOTAK"))
        assertEquals("Paytm", parser.normalizePaymentApp("PAYTM"))
        assertEquals("PhonePe", parser.normalizePaymentApp("PHONEPE"))
        assertEquals("Google Pay", parser.normalizePaymentApp("GPAY"))
    }

    @Test
    fun testParseAmount() {
        val parser = HdfcParser()
        assertEquals(25000L, parser.parseAmount("250.00"))
        assertEquals(25000L, parser.parseAmount("250"))
        assertEquals(100000L, parser.parseAmount("1000.00"))
        assertEquals(15000L, parser.parseAmount("150.00"))
        assertEquals(75000L, parser.parseAmount("750.00"))
        assertEquals(50000L, parser.parseAmount("500"))
    }

    @Test
    fun testExtractUpiRef() {
        val parser = HdfcParser()
        assertEquals("412345678901", parser.extractUpiRef("UPI Ref: 412345678901"))
        assertEquals("412345678902", parser.extractUpiRef("Ref: 412345678902"))
        assertEquals("412345678903", parser.extractUpiRef("UPI Ref 412345678903"))
        assertEquals("UTR123456789", parser.extractUpiRef("UTR: UTR123456789"))
        assertNull(parser.extractUpiRef("No ref here"))
    }

    @Test
    fun testExtractVpas() {
        val parser = HdfcParser()
        val vpas = parser.extractVpas("sent to merchant@paytm and friend@upi")
        assertEquals(2, vpas.size)
        assertTrue(vpas.contains("merchant@paytm"))
        assertTrue(vpas.contains("friend@upi"))
    }

    @Test
    fun testTransactionConversion() {
        val sender = "HDFC"
        val body = "Rs. 250.00 debited via UPI to MERCHANT@PAYTM on 15/12/2024 14:30. UPI Ref: 412345678901"
        val parsed = hdfcParser.parse(sender, body)
        assertNotNull(parsed)

        val transaction = parsed!!.toTransaction()
        assertEquals(25000L, transaction.amountPaise)
        assertEquals(TransactionType.DEBIT, transaction.type)
        assertEquals("412345678901", transaction.upiRefNo)
        assertEquals("MERCHANT@PAYTM", transaction.merchantRaw)
        assertEquals("Merchant Paytm", transaction.merchantClean)
        assertEquals("HDFC", transaction.paymentApp)
        assertEquals("SMS", transaction.source)
    }
}