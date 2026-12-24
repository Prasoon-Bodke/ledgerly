package com.user.ledgerly.ui.email

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.user.ledgerly.domain.usecase.EmailValidation
import com.user.ledgerly.imap.EmailAccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class EmailProviderOption(val key: String, val label: String) {
    GMAIL("gmail", "Gmail"),
    OUTLOOK("outlook", "Outlook"),
    OTHER("other", "Other IMAP");

    companion object {
        fun fromKey(key: String?): EmailProviderOption =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: GMAIL
    }
}

sealed interface ConnectEmailUiState {
    data object Loading : ConnectEmailUiState
    data class Error(val message: String) : ConnectEmailUiState
    data class Content(
        val selectedProvider: EmailProviderOption = EmailProviderOption.GMAIL,
        val emailInput: String = "",
        val appPasswordInput: String = "",
        val emailError: String? = null,
        val passwordError: String? = null,
        val submitError: String? = null,
        val isConnecting: Boolean = false,
        val isSyncing: Boolean = false,
        val isConnected: Boolean = false,
        val connectedEmail: String? = null,
        val connectedProvider: EmailProviderOption = EmailProviderOption.GMAIL,
        val lastSyncTimeMillis: Long = 0L,
        val emailsReadToday: Int = 0,
        val statusMessage: String? = null
    ) : ConnectEmailUiState
}

@HiltViewModel
class ConnectEmailViewModel @Inject constructor(
    private val emailAccountRepository: EmailAccountRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ConnectEmailUiState>(ConnectEmailUiState.Loading)
    val uiState: StateFlow<ConnectEmailUiState> = _uiState.asStateFlow()

    init {
        observeEmailAccount()
    }

    private fun observeEmailAccount() {
        viewModelScope.launch {
            combine(
                emailAccountRepository.isConnected,
                emailAccountRepository.emailAddress,
                emailAccountRepository.provider,
                emailAccountRepository.lastSyncTime,
                emailAccountRepository.syncStatus
            ) { connected, email, providerKey, lastSync, syncStatus ->
                Triple(
                    Triple(connected, email, EmailProviderOption.fromKey(providerKey)),
                    lastSync,
                    syncStatus
                )
            }
                .catch { throwable ->
                    _uiState.value = ConnectEmailUiState.Error(
                        throwable.message ?: "Unable to load email settings"
                    )
                }
                .collect { (accountInfo, lastSync, syncStatus) ->
                    val (connected, email, provider) = accountInfo
                    val fetched = when (syncStatus) {
                        is EmailAccountRepository.SyncStatus.Success -> syncStatus.messagesFetched
                        else -> (_uiState.value as? ConnectEmailUiState.Content)?.emailsReadToday ?: 0
                    }
                    val syncFailure = (syncStatus as? EmailAccountRepository.SyncStatus.Failure)?.error
                    val current = _uiState.value as? ConnectEmailUiState.Content
                    if (current != null) {
                        _uiState.value = current.copy(
                            isConnected = connected,
                            connectedEmail = email,
                            connectedProvider = provider,
                            lastSyncTimeMillis = lastSync,
                            emailsReadToday = if (connected) fetched else 0,
                            isSyncing = syncStatus is EmailAccountRepository.SyncStatus.Syncing && connected,
                            submitError = syncFailure ?: current.submitError
                        )
                    } else {
                        _uiState.value = ConnectEmailUiState.Content(
                            selectedProvider = provider,
                            emailInput = email.orEmpty(),
                            isConnected = connected,
                            connectedEmail = email,
                            connectedProvider = provider,
                            lastSyncTimeMillis = lastSync,
                            emailsReadToday = if (connected) fetched else 0,
                            isSyncing = syncStatus is EmailAccountRepository.SyncStatus.Syncing && connected,
                            submitError = syncFailure
                        )
                    }
                }
        }
    }

    fun onProviderSelected(provider: EmailProviderOption) {
        updateContent {
            it.copy(
                selectedProvider = provider,
                passwordError = null,
                submitError = null
            )
        }
    }

    fun onEmailChanged(email: String) {
        updateContent {
            it.copy(
                emailInput = email,
                emailError = null,
                submitError = null,
                statusMessage = null
            )
        }
    }

    fun onAppPasswordChanged(password: String) {
        updateContent {
            it.copy(
                appPasswordInput = password,
                passwordError = null,
                submitError = null,
                statusMessage = null
            )
        }
    }

    fun onConnect() {
        val current = _uiState.value as? ConnectEmailUiState.Content ?: return
        if (current.isConnecting) return

        val emailError = EmailValidation.validateEmail(current.emailInput)
        val passwordError = EmailValidation.validateAppPassword(
            raw = current.appPasswordInput,
            provider = current.selectedProvider.key
        )
        if (emailError != null || passwordError != null) {
            updateContent {
                it.copy(
                    emailError = emailError,
                    passwordError = passwordError,
                    submitError = null
                )
            }
            return
        }

        val normalizedPassword = EmailValidation.normalizeAppPassword(current.appPasswordInput)
        val credentials = EmailAccountRepository.EmailCredentials(
            appPassword = normalizedPassword,
            emailAddress = current.emailInput.trim(),
            provider = current.selectedProvider.key
        )

        // Immediately clear password from UI state upon submission so it is never shown after entry
        updateContent {
            it.copy(
                appPasswordInput = "",
                isConnecting = true,
                emailError = null,
                passwordError = null,
                submitError = null,
                statusMessage = null
            )
        }

        viewModelScope.launch {
            runCatching {
                emailAccountRepository.connect(credentials)
            }.onSuccess { success ->
                updateContent {
                    it.copy(
                        isConnecting = false,
                        appPasswordInput = "",
                        submitError = if (success) {
                            null
                        } else {
                            it.submitError ?: "Could not connect. Check your email and app password."
                        },
                        statusMessage = if (success) "Email connected" else null
                    )
                }
            }.onFailure { throwable ->
                updateContent {
                    it.copy(
                        isConnecting = false,
                        appPasswordInput = "",
                        submitError = throwable.message ?: "Connection failed. Please try again."
                    )
                }
            }
        }
    }

    fun onSyncNow() {
        val current = _uiState.value as? ConnectEmailUiState.Content ?: return
        if (current.isSyncing || !current.isConnected) return

        updateContent { it.copy(isSyncing = true, submitError = null, statusMessage = null) }

        viewModelScope.launch {
            when (val result = emailAccountRepository.syncEmails(daysBack = 7)) {
                is EmailAccountRepository.EmailSyncResult.Success -> {
                    updateContent {
                        it.copy(
                            isSyncing = false,
                            emailsReadToday = result.messagesFetched,
                            statusMessage = "Synced ${result.messagesFetched} emails"
                        )
                    }
                }
                is EmailAccountRepository.EmailSyncResult.Failure -> {
                    updateContent {
                        it.copy(
                            isSyncing = false,
                            submitError = result.error
                        )
                    }
                }
                EmailAccountRepository.EmailSyncResult.Idle -> {
                    updateContent { it.copy(isSyncing = false) }
                }
            }
        }
    }

    fun onDisconnect() {
        viewModelScope.launch {
            emailAccountRepository.disconnect()
            updateContent {
                it.copy(
                    appPasswordInput = "",
                    isConnected = false,
                    connectedEmail = null,
                    lastSyncTimeMillis = 0L,
                    emailsReadToday = 0,
                    submitError = null,
                    statusMessage = "Email disconnected"
                )
            }
        }
    }

    fun onStatusMessageConsumed() {
        updateContent { it.copy(statusMessage = null) }
    }

    private inline fun updateContent(
        transform: (ConnectEmailUiState.Content) -> ConnectEmailUiState.Content
    ) {
        _uiState.update { state ->
            if (state is ConnectEmailUiState.Content) transform(state) else state
        }
    }
}
