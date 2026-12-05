package com.prasoon.ledgerly.export

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfDocument.PageInfo
import com.prasoon.ledgerly.data.dao.TransactionDao
import com.prasoon.ledgerly.domain.model.Transaction
import com.prasoon.ledgerly.domain.model.TransactionType
import kotlinx.coroutines.flow.first
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfExportManager @Inject constructor(
    private val transactionDao: TransactionDao
) {

    private val pageSize = PageInfo(595, 842, 1) // A4
    private val margin = 72f
    private val lineHeight = 18f
    private val headerHeight = 36f

    fun exportToPdf(outputStream: OutputStream, startTime: Long, endTime: Long, yearMonth: String) {
        val transactions = transactionDao.getByDateRange(startTime, endTime).first()

        PdfDocument().use { doc ->
            val page = doc.startPage(pageSize)
            val canvas = page.canvas

            val textPaint = Paint().apply {
                textSize = 12f
            }
            val headerPaint = Paint().apply {
                textSize = 18f
                isFakeBold = true
            }

            var yPos = margin

            // Title
            canvas.drawText("Ledgerly - $yearMonth Report", margin, yPos, headerPaint)
            yPos += headerHeight

            // Date range
            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
                .withZone(ZoneId.systemDefault())
            canvas.drawText("From: ${formatter.format(Instant.ofEpochMilli(startTime))}", margin, yPos, textPaint)
            yPos += lineHeight
            canvas.drawText("To: ${formatter.format(Instant.ofEpochMilli(endTime))}", margin, yPos, textPaint)
            yPos += headerHeight

            // Summary totals
            val totalIncome = transactions.filter { it.type == TransactionType.CREDIT }.sumOf { kotlin.math.abs(it.amountPaise) }
            val totalExpense = transactions.filter { it.type == TransactionType.DEBIT }.sumOf { kotlin.math.abs(it.amountPaise) }

            canvas.drawText("Total Income: ₹${Transaction.formatAmount(totalIncome)}", margin, yPos, textPaint)
            yPos += lineHeight
            canvas.drawText("Total Expense: ₹${Transaction.formatAmount(totalExpense)}", margin, yPos, textPaint)
            yPos += headerHeight

            // Header row
            canvas.drawText("Date       Description                            Debit    Credit   Amount", margin, yPos, textPaint)
            yPos += lineHeight * 1.5f

            // Transaction rows
            transactions.forEach { tx ->
                if (yPos > page.canvas.height - margin) {
                    doc.finishPage(page)
                    page = doc.startPage(pageSize)
                    yPos = margin
                }

                val date = formatter.format(Instant.ofEpochMilli(tx.timestamp))
                val desc = (tx.merchantClean ?: tx.merchantRaw ?: "N/A").take(45)
                val amount = Transaction.formatAmount(kotlin.math.abs(tx.amountPaise))

                val line = String.format("%-10s %-45s %-8s %-8s %s",
                    date, desc,
                    if (tx.type == TransactionType.DEBIT) Transaction.formatAmount(kotlin.math.abs(tx.amountPaise)) else "",
                    if (tx.type == TransactionType.CREDIT) Transaction.formatAmount(kotlin.math.abs(tx.amountPaise)) else "",
                    amount
                )
                canvas.drawText(line, margin, yPos, textPaint)
                yPos += lineHeight
            }

            doc.finishPage(page)
            doc.writeTo(outputStream)
        }
    }
}