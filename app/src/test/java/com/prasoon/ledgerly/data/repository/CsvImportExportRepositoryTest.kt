package com.prasoon.ledgerly.data.repository

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.prasoon.ledgerly.data.db.AppDatabase
import com.prasoon.ledgerly.domain.enums.TransactionType
import com.prasoon.ledgerly.domain.model.Transaction
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.FileOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertTrue


class CsvImportExportRepositoryTest {

    @get:Rule
    val instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var database: AppDatabase
    private lateinit var repository: CsvImportExportRepository
    private lateinit var transactionDao: com.prasoon.ledgerly.data.dao.TransactionDao

    @Before
    fun setup() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        transactionDao = database.transactionDao()
        repository = CsvImportExportRepository(transactionDao, ApplicationProvider.getApplicationContext())
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun testParseStandardCsv() = runBlocking {
        val csvWithHeaders = """Date,Description,Debit,Credit,Balance
2024-01-15,Swiggy,250.00,,5000.00
2024-01-16,Uber,150.00,,4850.00
2024-01-17,Salary,,50000.00,9850.00"""

        val mapping = CsvImportExportRepository.CsvColumnMapping(
            dateIndex = 0,
            descriptionIndex = 1,
            debitIndex = 2,
            creditIndex = 3,
            balanceIndex = 4
        )

        // Write CSV to temp file
        val tempFile = File.createTempFile("test_csv", ".csv")
        tempFile.writeText(csvWithHeaders)

        val result = repository.previewImport(android.net.Uri.fromFile(tempFile), mapping)
        assertEquals(3, result.rowCount)
        assertTrue(result.headers.isNotEmpty())

        tempFile.delete()
    }

    @Test
    fun testParseCsvWithDifferentDateFormats() = runBlocking {
        // Test Indian date format parsing
        val indianDateCsv = """Date,Description,Debit,Credit
15-01-2024,Amazon,1500.00,
01/02/2024,Netflix,399.00,
2024-03-15,PhonePe,UPI,1000.00,"""

        val tempFile = File.createTempFile("test_csv_indian", ".csv")
        tempFile.writeText(indianDateCsv)

        val mapping = CsvImportExportRepository.CsvColumnMapping(
            dateIndex = 0,
            descriptionIndex = 1,
            debitIndex = 2,
            creditIndex = 3
        )

        val result = repository.previewImport(android.net.Uri.fromFile(tempFile), mapping)
        assertEquals(3, result.rowCount)

        tempFile.delete()
    }

    @Test
    fun testCommitImportWithDeduplication() = runBlocking {
        val csvWithHeaders = """Date,Description,Debit,Credit
2024-01-15,Swiggy,250.00,
2024-01-16,Uber,150.00,
2024-01-17,Amazon,2000.00,"""

        val tempFile = File.createTempFile("test_csv_import", ".csv")
        tempFile.writeText(csvWithHeaders)

        val mapping = CsvImportExportRepository.CsvColumnMapping(
            dateIndex = 0,
            descriptionIndex = 1,
            debitIndex = 2,
            creditIndex = 3
        )

        // First import should succeed
        val result1 = repository.commitImport(android.net.Uri.fromFile(tempFile), mapping)
        assertEquals(3, result1.insertedCount)
        assertEquals(0, result1.skippedCount)
        assertEquals(0, result1.duplicateCount)

        // Second import should skip duplicates
        val result2 = repository.commitImport(android.net.Uri.fromFile(tempFile), mapping)
        assertEquals(0, result2.insertedCount)
        assertEquals(3, result2.skippedCount)

        tempFile.delete()
    }

    @Test
    fun testExportToCsv() = runBlocking {
        // Insert test transactions
        val tx1 = Transaction(
            amountPaise = 25000, // ₹250
            type = TransactionType.DEBIT,
            timestamp = 1705312800000, // 2024-01-15
            merchantClean = "Swiggy",
            source = "TEST"
        )
        val tx2 = Transaction(
            amountPaise = 500000, // ₹5000
            type = TransactionType.CREDIT,
            timestamp = 1704544800000, // 2024-01-06
            merchantClean = "Salary",
            source = "TEST"
        )

        transactionDao.insert(tx1.toEntity())
        transactionDao.insert(tx2.toEntity())

        // Export to CSV
        val tempFile = File.createTempFile("test_csv_export", ".csv")
        val outputStream = FileOutputStream(tempFile)

        repository.exportToCsv(outputStream, 0L, System.currentTimeMillis())
        outputStream.close()

        val content = tempFile.readText()
        assertTrue(content.contains("Date,Description,Debit,Credit,Amount"))
        assertTrue(content.contains("Swiggy"))
        assertTrue(content.contains("Salary"))

        tempFile.delete()
    }

    @Test
    fun testParseAmountFromVariousFormats() = runBlocking {
        val testCases = listOf(
            "250.00" to 25000L,
            "1,234.50" to 123450L,
            "₹500" to 50000L,
            "0.99" to 99L
        )

        testCases.forEach { (input, expected) ->
            val result = Transaction.parseAmount(input)
            assertEquals(expected, result, "Failed for input: $input")
        }
    }

    @Test
    fun testFormatAmount() = runBlocking {
        val testCases = listOf(
            25000L to "₹250.00",
            500000L to "₹5000.00",
            99L to "₹0.99"
        )

        testCases.forEach { (paise, expected) ->
            val result = Transaction.formatAmount(paise)
            assertEquals(expected, result, "Failed for paise: $paise")
        }
    }

    @Test
    fun testImportWithTypeColumn() = runBlocking {
        // CSV with Type column for proper income/expense classification
        val csvWithType = """Date,Description,Debit,Credit
2024-01-15,Swiggy,250.00,
2024-01-16,Salary,,50000.00
2024-01-17,Uber,150.00,"""

        val tempFile = File.createTempFile("test_type_csv", ".csv")
        tempFile.writeText(csvWithType)

        val mapping = CsvImportExportRepository.CsvColumnMapping(
            dateIndex = 0,
            descriptionIndex = 1,
            debitIndex = 2,
            creditIndex = 3
        )

        val result = repository.previewImport(android.net.Uri.fromFile(tempFile), mapping)
        assertEquals(3, result.rowCount)

        tempFile.delete()
    }

    private fun Transaction.toEntity(): com.prasoon.ledgerly.data.entity.TransactionEntity {
        return com.prasoon.ledgerly.data.entity.TransactionEntity(
            id = id,
            upiRefNo = null,
            amountPaise = amountPaise,
            currency = currency,
            type = type,
            timestamp = timestamp,
            merchantRaw = merchantRaw,
            merchantClean = merchantClean,
            categoryId = categoryId,
            accountLast4 = accountLast4,
            paymentApp = paymentApp,
            source = source,
            note = note,
            isRecurring = isRecurring,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }
}