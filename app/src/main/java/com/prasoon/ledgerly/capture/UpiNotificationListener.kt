package com.prasoon.ledgerly.capture

import android.app.Notification
import android.content.Context
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.prasoon.ledgerly.parser.ParserManager
import com.prasoon.ledgerly.worker.TransactionProcessWorker
import javax.inject.Inject

class UpiNotificationListener : NotificationListenerService() {

    @Inject
    lateinit var parserManager: ParserManager

    override fun onCreate() {
        super.onCreate()
        // Hilt injection for NotificationListenerService requires manual setup
        // For now, we'll use a simpler approach
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val notification = sbn.notification
        val packageName = sbn.packageName
        val sender = getSenderName(packageName)
        val body = getNotificationText(notification)

        if (isUpiNotification(sender, body)) {
            val parsed = parserManager.parse(sender, body)
            parsed?.let { transaction ->
                val workRequest = OneTimeWorkRequest.Builder(TransactionProcessWorker::class.java)
                    .setInputData(TransactionProcessWorker.createInputData(transaction))
                    .build()
                WorkManager.getInstance(this).enqueue(workRequest)
            }
        }
    }

    private fun getSenderName(packageName: String): String {
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (e: Exception) {
            packageName
        }
    }

    private fun getNotificationText(notification: Notification): String {
        val bundle = notification.extras
        val title = bundle.getString(Notification.EXTRA_TITLE) ?: ""
        val text = bundle.getString(Notification.EXTRA_TEXT) ?: ""
        val bigText = bundle.getString(Notification.EXTRA_BIG_TEXT) ?: ""
        val lines = bundle.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.joinToString(" ") ?: ""
        return "$title $text $bigText $lines"
    }

    private fun isUpiNotification(sender: String, body: String): Boolean {
        val senderUpper = sender.uppercase()
        val bankKeywords = listOf(
            "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "PNB", "BOB", "CANARA",
            "UNION", "INDUSIND", "YES", "IDFC", "FEDERAL", "RBL", "PAYTM",
            "PHONEPE", "GPAY", "GOOGLE", "AMAZON", "BANK", "UPI", "BHIM"
        )
        val bodyUpper = body.uppercase()

        return bankKeywords.any { senderUpper.contains(it) || bodyUpper.contains(it) } &&
               (bodyUpper.contains("UPI") || bodyUpper.contains("DEBIT") || bodyUpper.contains("CREDIT") ||
                bodyUpper.contains("SENT") || bodyUpper.contains("RECEIVED") || bodyUpper.contains("PAID"))
    }

    companion object {
        const val TAG = "UpiNotificationListener"
    }
}