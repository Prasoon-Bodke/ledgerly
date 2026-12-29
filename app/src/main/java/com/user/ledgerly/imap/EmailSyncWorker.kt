package com.user.ledgerly.imap

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface EmailSyncWorkerEntryPoint {
    fun emailAccountRepository(): EmailAccountRepository
}

/**
 * Periodic WorkManager background sync for connected email accounts.
 */
class EmailSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                EmailSyncWorkerEntryPoint::class.java
            )
            entryPoint.emailAccountRepository().syncEmails(daysBack = 30)
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "EmailSyncWorker failed: ${e::class.java.simpleName}")
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "EmailSyncWorker"
        const val UNIQUE_WORK_NAME = "periodic_email_sync"

        fun schedule(context: Context) {
            try {
                val request = PeriodicWorkRequestBuilder<EmailSyncWorker>(6, TimeUnit.HOURS).build()
                WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                    UNIQUE_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to schedule email sync: ${e::class.java.simpleName}")
            }
        }

        fun cancel(context: Context) {
            try {
                WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to cancel email sync: ${e::class.java.simpleName}")
            }
        }
    }
}
