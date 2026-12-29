package com.user.ledgerly.imap

import android.content.Context
import com.user.ledgerly.domain.usecase.EmailValidation
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RealEmailAccountRepository @Inject constructor(
    private val imapManager: ImapManager,
    private val credentialStore: EmailCredentialStore,
    @ApplicationContext private val appContext: Context
) : EmailAccountRepository {

    private val _isConnected = MutableStateFlow(false)
    private val _emailAddress = MutableStateFlow<String?>(null)
    private val _provider = MutableStateFlow<String?>(null)

    override val isConnected: Flow<Boolean> = _isConnected.asStateFlow()
    override val emailAddress: Flow<String?> = _emailAddress.asStateFlow()
    override val provider: Flow<String?> = _provider.asStateFlow()
    override val lastSyncTime: Flow<Long> = imapManager.lastSyncTime
    override val syncStatus: Flow<EmailAccountRepository.SyncStatus> = imapManager.syncStatus
    override val lastSyncReport: Flow<SyncReport?> = imapManager.lastSyncReport

    init {
        val stored = credentialStore.read()
        if (stored != null) {
            _isConnected.value = true
            _emailAddress.value = stored.emailAddress
            _provider.value = stored.provider
        }
    }

    override suspend fun connect(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        val normalized = credentials.copy(
            emailAddress = credentials.emailAddress.trim(),
            appPassword = EmailValidation.normalizeAppPassword(credentials.appPassword),
            provider = credentials.provider.trim().lowercase().ifBlank { "gmail" }
        )
        val connected = imapManager.connect(normalized)
        if (connected) {
            credentialStore.save(normalized)
            _isConnected.value = true
            _emailAddress.value = normalized.emailAddress
            _provider.value = normalized.provider
            EmailSyncWorker.schedule(appContext)
        } else {
            _isConnected.value = false
        }
        return connected
    }

    override suspend fun disconnect() {
        imapManager.disconnect()
        credentialStore.clear()
        EmailSyncWorker.cancel(appContext)
        _isConnected.value = false
        _emailAddress.value = null
        _provider.value = null
    }

    override suspend fun saveCredentials(credentials: EmailAccountRepository.EmailCredentials) {
        val normalized = credentials.copy(
            emailAddress = credentials.emailAddress.trim(),
            appPassword = EmailValidation.normalizeAppPassword(credentials.appPassword),
            provider = credentials.provider.trim().lowercase().ifBlank { "gmail" }
        )
        credentialStore.save(normalized)
        _emailAddress.value = normalized.emailAddress
        _provider.value = normalized.provider
    }

    override suspend fun clearCredentials() {
        credentialStore.clear()
        EmailSyncWorker.cancel(appContext)
        _isConnected.value = false
        _emailAddress.value = null
        _provider.value = null
    }

    override suspend fun hasStoredCredentials(): Boolean = credentialStore.hasCredentials()

    override suspend fun syncEmails(daysBack: Int): EmailAccountRepository.EmailSyncResult {
        return imapManager.syncEmails(daysBack = daysBack)
    }
}
