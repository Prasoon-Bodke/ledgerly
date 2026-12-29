package com.user.ledgerly.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.user.ledgerly.R
import com.user.ledgerly.ui.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class BudgetAlertLevel(val dbValue: String) {
    WARN("WARN"),
    LIMIT("LIMIT")
}

interface BudgetAlertNotifier {
    fun ensureChannel()
    fun areNotificationsAllowed(): Boolean
    fun postAlert(
        level: BudgetAlertLevel,
        spentPaise: Long,
        limitPaise: Long,
        warnThresholdPercent: Int,
        scopeLabel: String = "Overall"
    ): Boolean
}

@Singleton
class AndroidBudgetAlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context
) : BudgetAlertNotifier {

    override fun ensureChannel() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = CHANNEL_DESC
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create notification channel: ${e::class.java.simpleName}")
        }
    }

    override fun areNotificationsAllowed(): Boolean {
        return try {
            val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            if (!systemEnabled) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    override fun postAlert(
        level: BudgetAlertLevel,
        spentPaise: Long,
        limitPaise: Long,
        warnThresholdPercent: Int,
        scopeLabel: String
    ): Boolean {
        if (!areNotificationsAllowed()) return false
        return try {
            ensureChannel()
            val title = when (level) {
                BudgetAlertLevel.LIMIT -> "$scopeLabel budget reached"
                BudgetAlertLevel.WARN -> "$scopeLabel budget: ${warnThresholdPercent}% used"
            }
            val text = "Rs ${formatIndianRupees(spentPaise)} of Rs ${formatIndianRupees(limitPaise)} spent this month"

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_NAVIGATE_TO_HOME, true)
            }
            val notificationId = (scopeLabel.hashCode() and 0x7fff) +
                if (level == BudgetAlertLevel.LIMIT) NOTIF_ID_LIMIT else NOTIF_ID_WARN
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_budget)
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post budget alert: ${e::class.java.simpleName}")
            false
        }
    }

    companion object {
        private const val TAG = "BudgetAlertNotifier"
        const val CHANNEL_ID = "budget_alerts"
        private const val CHANNEL_NAME = "Budget Alerts"
        private const val CHANNEL_DESC = "Alerts when monthly spending crosses your limit"
        const val EXTRA_NAVIGATE_TO_HOME = "extra_navigate_to_home"
        private const val NOTIF_ID_WARN = 2001
        private const val NOTIF_ID_LIMIT = 2002

        fun formatIndianRupees(paise: Long): String {
            val rupees = kotlin.math.abs(paise) / 100L
            val digits = rupees.toString()
            if (digits.length <= 3) return digits
            val lastThree = digits.takeLast(3)
            val rest = digits.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
            return "$rest,$lastThree"
        }
    }
}
