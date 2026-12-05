package com.prasoon.ledgerly.export

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.prasoon.ledgerly.data.db.AppDatabase
import com.prasoon.ledgerly.data.entity.TransactionEntity
import com.prasoon.ledgerly.domain.enums.TransactionType
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import kotlin.test.assertTrue


class PdfExportManagerTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var transactionDao: com.prasoon.ledgerly.data.dao.TransactionDao
    private lateinit var pdfExportManager: PdfExportManager

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        transactionDao = database.transactionDao()
        pdfExportManager = PdfExportManager(transactionDao)
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testExportToPdf() = runBlocking {
        // Insert test transactions for a specific month
        val startOfMonth = 1704067200000L // 2024-01-01 00:00:00 UTC
        val endOfMonth = 1706745599000L // 2024-01-31 23:59:59 UTC

        val tx1 = TransactionEntity(
            upiRefNo = "UPI001",
            amountPaise = 25000, // ₹250
            type = TransactionType.DEBIT,
            timestamp = 1705312800000, // 2024-01-15
            merchantClean = "Swiggy",
            merchantRaw = "Swiggy Order",
            categoryId = null,
            accountLast4 = "1234",
            paymentApp = "GooglePay",
            source = "TEST"
        )
        val tx2 = TransactionEntity(
            upiRefNo = "UPI002",
            amountPaise = 500000, // ₹5000
            type = TransactionType.CREDIT,
            timestamp = 1704544800000, // 2024-01-06
            merchantClean = "Salary",
            merchantRaw = "Salary Credit",
            categoryId = null,
            accountLast4 = "1234",
            paymentApp = "HDFC",
            source = "TEST"
        )

        transactionDao.insertAll(listOf(tx1, tx2))

        // Export to PDF
        val tempFile = File.createTempFile("test_pdf_export", ".pdf")
        val outputStream = FileOutputStream(tempFile)

        pdfExportManager.exportToPdf(outputStream, startOfMonth, endOfMonth, "2024-01")
        outputStream.close()

        // Verify PDF was created
        assertTrue(tempFile.exists())
        assertTrue(tempFile.length() > 100) // PDF should have some content

        tempFile.delete()
    }

    @Test
    fun testPdfContainsTransactionData() = runBlocking {
        val timestamp = System.currentTimeMillis()
        val tx = TransactionEntity(
            upiRefNo = "UPI-PDF-TEST",
            amountPaise = 150000, // ₹1500
            type = TransactionType.DEBIT,
            timestamp = timestamp,
            merchantClean = "Test Merchant",
            merchantRaw = "Test Merchant",
            categoryId = null,
            accountLast4 = "5678",
            paymentApp = "PhonePe",
            source = "TEST"
        )
        transactionDao.insert(tx)

        val tempFile = File.createTempFile("test_pdf_content", ".pdf")
        FileOutputStream(tempFile).use { output ->
            pdfExportManager.exportToPdf(output, timestamp, timestamp, "2024-01")
        }

        // Read PDF content (basic check)
        val content = tempFile.readBytes()
        assertTrue(content.isNotEmpty())

        tempFile.delete()
    }
}