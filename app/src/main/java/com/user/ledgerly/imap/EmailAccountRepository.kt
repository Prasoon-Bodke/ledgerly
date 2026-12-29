package com.user.ledgerly.imap

import kotlinx.coroutines.flow.Flow

/**
 * Repository for managing IMAP email account configuration and sync state.
 * Handles credential storage via Android Keystore and sync status tracking.
 */
interface EmailAccountRepository {
    // Account status flows
    val isConnected: Flow<Boolean>
    val emailAddress: Flow<String?>
    val provider: Flow<String?>
    val lastSyncTime: Flow<Long>
    val syncStatus: Flow<SyncStatus>
    val lastSyncReport: Flow<SyncReport?> get() = kotlinx.coroutines.flow.flowOf(null)

    // Connection actions
    suspend fun connect(credentials: EmailCredentials): Boolean
    suspend fun disconnect()

    // Credential management
    suspend fun saveCredentials(credentials: EmailCredentials)
    suspend fun clearCredentials()
    suspend fun hasStoredCredentials(): Boolean

    // Sync actions
    suspend fun syncEmails(daysBack: Int = 7): EmailSyncResult

    data class EmailCredentials(
        val appPassword: String,      // App-specific password from Keystore
        val emailAddress: String,
        val provider: String          // "gmail", "outlook", "other"
    )

    sealed class SyncStatus {
        object Idle : SyncStatus()
        object Syncing : SyncStatus()
        data class Success(
            val messagesFetched: Int,
            val transactionsInserted: Int,
            val duplicatesSkipped: Int
        ) : SyncStatus()
        data class Failure(val error: String) : SyncStatus()
    }

    sealed class EmailSyncResult {
        object Idle : EmailSyncResult()
        data class Success(
            val messagesFetched: Int,
            val transactionsInserted: Int,
            val duplicatesSkipped: Int
        ) : EmailSyncResult()
        data class Failure(val error: String) : EmailSyncResult()
    }
}