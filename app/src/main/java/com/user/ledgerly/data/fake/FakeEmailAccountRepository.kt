package com.user.ledgerly.data.fake

import com.user.ledgerly.imap.EmailAccountRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * In-memory fake implementation of [EmailAccountRepository] for development and UI verification.
 * Stores credentials only as a boolean presence flag; never exposes passwords.
 */
@Singleton
class FakeEmailAccountRepository @Inject constructor() : EmailAccountRepository {

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: Flow<Boolean> = _isConnected.asStateFlow()

    private val _emailAddress = MutableStateFlow<String?>(null)
    override val emailAddress: Flow<String?> = _emailAddress.asStateFlow()

    private val _provider = MutableStateFlow<String?>(null)
    override val provider: Flow<String?> = _provider.asStateFlow()

    private val _lastSyncTime = MutableStateFlow(0L)
    override val lastSyncTime: Flow<Long> = _lastSyncTime.asStateFlow()

    private val _syncStatus = MutableStateFlow<EmailAccountRepository.SyncStatus>(
        EmailAccountRepository.SyncStatus.Idle
    )
    override val syncStatus: Flow<EmailAccountRepository.SyncStatus> = _syncStatus.asStateFlow()

    private var hasStoredSecret: Boolean = false

    override suspend fun connect(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        _syncStatus.value = EmailAccountRepository.SyncStatus.Syncing
        delay(600L)

        if (credentials.emailAddress.isBlank() || credentials.appPassword.isBlank()) {
            _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(
                "Invalid email or app password."
            )
            return false
        }

        // Simulate failure when testing error states via "fail@" prefix
        if (credentials.emailAddress.trim().startsWith("fail@", ignoreCase = true)) {
            _syncStatus.value = EmailAccountRepository.SyncStatus.Failure(
                "Authentication failed. Check your app password and IMAP access."
            )
            return false
        }

        saveCredentials(credentials)
        _isConnected.value = true
        _lastSyncTime.value = System.currentTimeMillis()
        _syncStatus.value = EmailAccountRepository.SyncStatus.Success(
            messagesFetched = 4,
            transactionsInserted = 2,
            duplicatesSkipped = 1
        )
        return true
    }

    override suspend fun disconnect() {
        clearCredentials()
        _isConnected.value = false
        _lastSyncTime.value = 0L
        _syncStatus.value = EmailAccountRepository.SyncStatus.Idle
    }

    override suspend fun saveCredentials(credentials: EmailAccountRepository.EmailCredentials) {
        _emailAddress.value = credentials.emailAddress.trim()
        _provider.value = credentials.provider.lowercase()
        hasStoredSecret = credentials.appPassword.isNotBlank()
    }

    override suspend fun clearCredentials() {
        _emailAddress.value = null
        _provider.value = null
        hasStoredSecret = false
    }

    override suspend fun hasStoredCredentials(): Boolean = hasStoredSecret

    override suspend fun syncEmails(daysBack: Int): EmailAccountRepository.EmailSyncResult {
        if (!_isConnected.value) {
            return EmailAccountRepository.EmailSyncResult.Failure("No email account connected.")
        }
        _syncStatus.value = EmailAccountRepository.SyncStatus.Syncing
        delay(500L)
        val previousFetched = (_syncStatus.value as? EmailAccountRepository.SyncStatus.Success)
            ?.messagesFetched ?: 4
        val result = EmailAccountRepository.EmailSyncResult.Success(
            messagesFetched = previousFetched + 1,
            transactionsInserted = 1,
            duplicatesSkipped = 0
        )
        _lastSyncTime.value = System.currentTimeMillis()
        _syncStatus.value = EmailAccountRepository.SyncStatus.Success(
            messagesFetched = result.messagesFetched,
            transactionsInserted = result.transactionsInserted,
            duplicatesSkipped = result.duplicatesSkipped
        )
        return result
    }
}
