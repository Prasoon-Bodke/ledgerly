package com.user.ledgerly.export

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.user.ledgerly.data.dao.TransactionDao
import com.user.ledgerly.domain.model.Transaction
import com.user.ledgerly.domain.model.TransactionType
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

    private val margin = 72f
    private val lineHeight = 18f
    private val headerHeight = 36f

    private fun newPageInfo(): PdfDocument.PageInfo =
        PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4

    suspend fun exportToPdf(
        outputStream: OutputStream,
        startTime: Long,
        endTime: Long,
        yearMonth: String
    ) {
        val transactions = transactionDao.getByDateRange(startTime, endTime).first()
        val document = PdfDocument()

        try {
            var page = document.startPage(newPageInfo())
            var canvas = page.canvas

            val textPaint = Paint().apply { textSize = 12f }
            val headerPaint = Paint().apply {
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            var yPos = margin

            canvas.drawText("Ledgerly - $yearMonth Report", margin, yPos, headerPaint)
            yPos += headerHeight

            val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
                .withZone(ZoneId.systemDefault())
            canvas.drawText(
                "From: ${formatter.format(Instant.ofEpochMilli(startTime))}",
                margin,
                yPos,
                textPaint
            )
            yPos += lineHeight
            canvas.drawText(
                "To: ${formatter.format(Instant.ofEpochMilli(endTime))}",
                margin,
                yPos,
                textPaint
            )
            yPos += headerHeight

            val totalIncome = transactions
                .filter { it.type == TransactionType.CREDIT }
                .sumOf { kotlin.math.abs(it.amountPaise) }
            val totalExpense = transactions
                .filter { it.type == TransactionType.DEBIT }
                .sumOf { kotlin.math.abs(it.amountPaise) }

            canvas.drawText(
                "Total Income: ${Transaction.formatAmount(totalIncome)}",
                margin,
                yPos,
                textPaint
            )
            yPos += lineHeight
            canvas.drawText(
                "Total Expense: ${Transaction.formatAmount(totalExpense)}",
                margin,
                yPos,
                textPaint
            )
            yPos += headerHeight

            canvas.drawText(
                "Date       Description                            Debit    Credit   Amount",
                margin,
                yPos,
                textPaint
            )
            yPos += lineHeight * 1.5f

            transactions.forEach { tx ->
                if (yPos > page.canvas.height - margin) {
                    document.finishPage(page)
                    page = document.startPage(newPageInfo())
                    canvas = page.canvas
                    yPos = margin
                }

                val date = formatter.format(Instant.ofEpochMilli(tx.timestamp))
                val description = (tx.merchantClean ?: tx.merchantRaw ?: "N/A").take(45)
                val amount = Transaction.formatAmount(kotlin.math.abs(tx.amountPaise))
                val line = String.format(
                    "%-10s %-45s %-8s %-8s %s",
                    date,
                    description,
                    if (tx.type == TransactionType.DEBIT) amount else "",
                    if (tx.type == TransactionType.CREDIT) amount else "",
                    amount
                )
                canvas.drawText(line, margin, yPos, textPaint)
                yPos += lineHeight
            }

            document.finishPage(page)
            document.writeTo(outputStream)
        } finally {
            document.close()
        }
    }
}
