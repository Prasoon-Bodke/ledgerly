package com.user.ledgerly.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.user.ledgerly.domain.usecase.EvaluateBudgetAlertsUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface BudgetWorkerEntryPoint {
    fun evaluateBudgetAlerts(): EvaluateBudgetAlertsUseCase
}

/**
 * Daily lightweight WorkManager fallback check for budget alerts.
 * Delegates to [EvaluateBudgetAlertsUseCase] so all sources share one rule engine.
 */
class BudgetWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "BudgetWorker"
        const val KEY_MONTH = "month"

        fun createInputData(month: String): androidx.work.Data {
            return androidx.work.Data.Builder()
                .putString(KEY_MONTH, month)
                .build()
        }
    }

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                BudgetWorkerEntryPoint::class.java
            )
            entryPoint.evaluateBudgetAlerts().invoke()
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "BudgetWorker failed: ${e::class.java.simpleName}")
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
