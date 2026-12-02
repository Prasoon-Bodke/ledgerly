package com.prasoon.ledgerly.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsMessage
import android.util.Log
import com.prasoon.ledgerly.parser.ParserManager
import com.prasoon.ledgerly.worker.TransactionProcessWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import javax.inject.Inject

class SmsReceiver : BroadcastReceiver() {

    @Inject
    lateinit var parserManager: ParserManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val smsBundle = intent.extras
        if (smsBundle == null) return

        val pdus = smsBundle.get("pdus") as Array<Any>?
        val format = smsBundle.getString("format")

        pdus?.forEach { pdu ->
            val message = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Telephony.Sms.Intents.createFromPdu(pdu as ByteArray, format)
            } else {
                SmsMessage.createFromPdu(pdu as ByteArray)
            }

            val sender = message.originatingAddress ?: return@forEach
            val body = message.messageBody ?: return@forEach

            // Check if it's a bank SMS
            if (isBankSms(sender, body)) {
                val parsed = parserManager.parse(sender, body)
                parsed?.let { transaction ->
                    // Enqueue worker to process transaction
                    val workRequest = OneTimeWorkRequest.Builder(TransactionProcessWorker::class.java)
                        .setInputData(TransactionProcessWorker.createInputData(transaction))
                        .build()
                    WorkManager.getInstance(context).enqueue(workRequest)
                }
            }
        }
    }

    private fun isBankSms(sender: String, body: String): Boolean {
        val senderUpper = sender.uppercase()
        val bankKeywords = listOf(
            "HDFC", "ICICI", "SBI", "AXIS", "KOTAK", "PNB", "BOB", "CANARA",
            "UNION", "INDUSIND", "YES", "IDFC", "FEDERAL", "RBL", "PAYTM",
            "PHONEPE", "GPAY", "GOOGLE", "AMAZON", "BANK"
        )
        val bodyUpper = body.uppercase()

        return bankKeywords.any { senderUpper.contains(it) } &&
               (bodyUpper.contains("UPI") || bodyUpper.contains("DEBIT") || bodyUpper.contains("CREDIT"))
    }

    companion object {
        const val TAG = "SmsReceiver"
    }
}