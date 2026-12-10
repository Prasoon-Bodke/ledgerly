package com.user.ledgerly.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.user.ledgerly.R
import com.user.ledgerly.data.db.AppDatabase
import com.user.ledgerly.data.repository.BudgetRepositoryImpl
import com.user.ledgerly.domain.model.BudgetProgress
import kotlinx.coroutines.flow.first
import java.util.Calendar

private const val CHANNEL_ID = "budget_alerts"
private const val CHANNEL_NAME = "Budget Alerts"
private const val CHANNEL_DESC = "Notifications for budget limit warnings"

private const val NOTIF_ID_80 = 1001
private const val NOTIF_ID_100 = 1002

private val Context.budgetNotifPrefs by preferencesDataStore(name = "budget_notif_prefs")

class BudgetWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        const val KEY_MONTH = "month"

        fun createInputData(month: String): androidx.work.Data {
            return androidx.work.Data.Builder()
                .putString(KEY_MONTH, month)
                .build()
        }
    }

    private val db = AppDatabase.getInstance(applicationContext)
    private val budgetRepository = BudgetRepositoryImpl(db.budgetDao())

    override suspend fun doWork(): Result {
        return try {
            val month = inputData.getString(KEY_MONTH) ?: getCurrentMonth()
            createNotificationChannel()

            val progressList = budgetRepository.getMonthlyBudgetProgress(month)
            checkAndNotifyBudgets(month, progressList)

            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private suspend fun checkAndNotifyBudgets(month: String, progressList: List<BudgetProgress>) {
        val prefs = applicationContext.budgetNotifPrefs.data.first()

        progressList.forEach { progress ->
            val budgetId = progress.budget.id
            val isOver80 = progress.percentUsed >= 80f
            val isOver100 = progress.percentUsed >= 100f

            val keyPrefix = "${budgetId}_$month"
            val key80 = booleanPreferencesKey("${keyPrefix}_80_notified")
            val key100 = booleanPreferencesKey("${keyPrefix}_100_notified")

            if (isOver80 && !(prefs[key80] ?: false)) {
                sendBudgetWarningNotification(
                    budget = progress.budget,
                    percent = progress.percentUsed,
                    isOver100 = isOver100
                )
                applicationContext.budgetNotifPrefs.edit { it[key80] = true }
            } else if (isOver100 && !(prefs[key100] ?: false)) {
                sendBudgetExceededNotification(budget = progress.budget)
                applicationContext.budgetNotifPrefs.edit { it[key100] = true }
            }
        }
    }

    private fun createNotificationChannel() {
        val manager = applicationContext
            .getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESC
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun sendBudgetWarningNotification(
        budget: com.user.ledgerly.domain.model.Budget,
        percent: Float,
        isOver100: Boolean
    ) {
        val categoryName = getCategoryName(budget.categoryId)
        val spent = com.user.ledgerly.domain.model.Transaction.formatAmount(budget.spentPaise)
        val limit = com.user.ledgerly.domain.model.Transaction.formatAmount(budget.limitPaise)

        val title = if (isOver100) "Budget Exceeded!" else "Budget Warning"
        val content = "$categoryName budget is at ${percent.toInt()}% ($spent / $limit)"

        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_budget)
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        appPendingIntent()?.let { builder.setContentIntent(it) }

        val manager = applicationContext
            .getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIF_ID_80, builder.build())
    }

    private fun sendBudgetExceededNotification(
        budget: com.user.ledgerly.domain.model.Budget
    ) {
        val categoryName = getCategoryName(budget.categoryId)
        val spent = com.user.ledgerly.domain.model.Transaction.formatAmount(budget.spentPaise)
        val limit = com.user.ledgerly.domain.model.Transaction.formatAmount(budget.limitPaise)

        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_budget)
            .setContentTitle("Budget Exceeded!")
            .setContentText("You've exceeded the $categoryName budget ($spent / $limit)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        appPendingIntent()?.let { builder.setContentIntent(it) }

        val manager = applicationContext
            .getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIF_ID_100, builder.build())
    }

    private fun appPendingIntent(): PendingIntent? {
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
            ?: return null
        return PendingIntent.getActivity(
            applicationContext,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun getCurrentMonth(): String {
        val cal = Calendar.getInstance()
        return "${cal.get(Calendar.YEAR)}-${String.format("%02d", cal.get(Calendar.MONTH) + 1)}"
    }

    private fun getCategoryName(categoryId: Long): String {
        return when (categoryId) {
            1L -> "Food & Dining"
            2L -> "Transport"
            3L -> "Shopping"
            4L -> "Bills & Utilities"
            5L -> "Entertainment"
            6L -> "Health & Fitness"
            7L -> "Education"
            8L -> "Groceries"
            9L -> "Rent"
            10L -> "Other"
            else -> "Unknown"
        }
    }
}
