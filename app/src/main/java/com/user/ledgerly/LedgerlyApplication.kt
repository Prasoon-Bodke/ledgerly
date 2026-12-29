package com.user.ledgerly

import android.app.Application
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.user.ledgerly.worker.AndroidBudgetAlertNotifier
import com.user.ledgerly.worker.BudgetWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit

@HiltAndroidApp
class LedgerlyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        try {
            AndroidBudgetAlertNotifier(this).ensureChannel()
        } catch (e: Exception) {
            Log.e(TAG, "Channel init failed: ${e::class.java.simpleName}")
        }
        try {
            val dailyCheck = PeriodicWorkRequestBuilder<BudgetWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                DAILY_BUDGET_CHECK_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                dailyCheck
            )
        } catch (e: Exception) {
            Log.e(TAG, "Daily budget check schedule failed: ${e::class.java.simpleName}")
        }
    }

    companion object {
        private const val TAG = "LedgerlyApplication"
        const val DAILY_BUDGET_CHECK_WORK = "daily_budget_alert_check"
    }
}
