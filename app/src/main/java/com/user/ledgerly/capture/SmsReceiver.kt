package com.user.ledgerly.capture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsMessage
import android.util.Log
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.user.ledgerly.parser.SmsFilterRules
import com.user.ledgerly.parser.StrictSmsResult
import com.user.ledgerly.worker.TransactionProcessWorker

/**
 * Live SMS receiver using strict allowlist parsing and PDU timestamp.
 * Never logs SMS sender, body, or message content.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        try {
            if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

            val smsBundle = intent.extras ?: return
            val pdus = smsBundle.get("pdus") as? Array<*> ?: return
            val format = smsBundle.getString("format")

            for (rawPdu in pdus) {
                try {
                    val pduBytes = rawPdu as? ByteArray ?: continue
                    val message = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        SmsMessage.createFromPdu(pduBytes, format)
                    } else {
                        @Suppress("DEPRECATION")
                        SmsMessage.createFromPdu(pduBytes)
                    } ?: continue

                    val sender = message.originatingAddress ?: continue
                    val body = message.messageBody ?: continue
                    val pduTimestamp = message.timestampMillis
                    if (pduTimestamp <= 0L) {
                        // Never substitute current time for a missing SMS timestamp
                        continue
                    }

                    val result = SmsFilterRules.evaluate(
                        sender = sender,
                        body = body,
                        smsTimestamp = pduTimestamp,
                        allowAllSenders = SmsSenderFilterConfig.bypassSenderFilter,
                        debugAllowedNumbers = SmsSenderFilterConfig.debugAllowedNumbers,
                        requireTodayTransactionDate = true,
                        nowMs = System.currentTimeMillis()
                    )

                    if (result is StrictSmsResult.Accepted) {
                        val workRequest = OneTimeWorkRequest.Builder(TransactionProcessWorker::class.java)
                            .setInputData(TransactionProcessWorker.createInputData(result))
                            .build()
                        WorkManager.getInstance(context.applicationContext).enqueue(workRequest)
                    }
                } catch (e: Exception) {
                    // Never log SMS sender or body content
                    Log.e(TAG, "Failed to process SMS PDU: ${e::class.java.simpleName}")
                }
            }
        } catch (e: Exception) {
            // Never log SMS content or extras
            Log.e(TAG, "SmsReceiver error: ${e::class.java.simpleName}")
        }
    }

    companion object {
        const val TAG = "SmsReceiver"
    }
}
