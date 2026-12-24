package com.user.ledgerly.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.user.ledgerly.domain.enums.CaptureRepository
import com.user.ledgerly.domain.enums.MerchantRuleRepository
import com.user.ledgerly.domain.enums.PermissionStatus
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.model.MerchantRule
import com.user.ledgerly.domain.usecase.ObserveReviewQueue
import com.user.ledgerly.imap.EmailAccountRepository
import com.user.ledgerly.ui.lock.AppLockCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data object Empty : SettingsUiState
    data class Error(val message: String) : SettingsUiState
    data class Content(
        val selectedTheme: Int,
        val isAppLockEnabled: Boolean,
        val isBiometricEnabled: Boolean,
        val isSmsCaptureEnabled: Boolean,
        val isNotificationAccessGranted: Boolean,
        val smsPermissionStatus: PermissionStatus,
        val defaultMonthlyBudgetPaise: Long,
        val ruleCount: Int,
        val isEmailConnected: Boolean = false,
        val connectedEmail: String? = null,
        val pendingReviewCount: Int = 0
    ) : SettingsUiState
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val captureRepository: CaptureRepository,
    merchantRuleRepository: MerchantRuleRepository,
    private val appLockCoordinator: AppLockCoordinator,
    emailAccountRepository: EmailAccountRepository,
    observeReviewQueue: ObserveReviewQueue
) : ViewModel() {

    private val emailStatusFlow = combine(
        emailAccountRepository.isConnected,
        emailAccountRepository.emailAddress
    ) { connected, email -> connected to email }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.selectedTheme,
        appLockCoordinator.isLockEnabled,
        settingsRepository.isBiometricEnabled,
        settingsRepository.isSmsPermissionGranted,
        settingsRepository.isNotificationPermissionGranted,
        captureRepository.smsPermissionStatus,
        settingsRepository.defaultMonthlyBudgetPaise,
        merchantRuleRepository.getAllActive(),
        emailStatusFlow,
        observeReviewQueue.observeCount()
    ) { values ->
        val theme = values[0] as Int
        val appLockEnabled = values[1] as Boolean
        val biometricEnabled = values[2] as Boolean
        val smsEnabled = values[3] as Boolean
        val notifGranted = values[4] as Boolean
        val smsStatus = values[5] as PermissionStatus
        val budgetPaise = values[6] as Long
        @Suppress("UNCHECKED_CAST")
        val rules = values[7] as List<MerchantRule>
        @Suppress("UNCHECKED_CAST")
        val emailStatus = values[8] as Pair<Boolean, String?>
        val pendingReviewCount = values[9] as Int

        SettingsUiState.Content(
            selectedTheme = theme,
            isAppLockEnabled = appLockEnabled,
            isBiometricEnabled = biometricEnabled,
            isSmsCaptureEnabled = smsEnabled,
            isNotificationAccessGranted = notifGranted,
            smsPermissionStatus = smsStatus,
            defaultMonthlyBudgetPaise = budgetPaise,
            ruleCount = rules.size,
            isEmailConnected = emailStatus.first,
            connectedEmail = emailStatus.second,
            pendingReviewCount = pendingReviewCount
        ) as SettingsUiState
    }
        .catch { throwable ->
            emit(SettingsUiState.Error(throwable.message ?: "Unable to load settings"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SettingsUiState.Loading
        )

    fun onToggleAppLock(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                appLockCoordinator.enableAppLock()
            } else {
                appLockCoordinator.disableAppLock()
            }
        }
    }

    fun onToggleBiometricUnlock(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setBiometricEnabled(enabled)
            if (enabled) {
                appLockCoordinator.enableAppLock()
            }
        }
    }

    fun onToggleSmsCapture(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSmsPermissionGranted(enabled)
            if (enabled) {
                captureRepository.startSmsCapture()
            } else {
                captureRepository.stopSmsCapture()
            }
        }
    }

    fun onSmsPermissionResult(granted: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSmsPermissionGranted(granted)
            captureRepository.refreshPermissionStatus()
            if (granted) {
                captureRepository.startSmsCapture()
            }
        }
    }

    fun onNotificationAccessUpdated(granted: Boolean) {
        viewModelScope.launch {
            settingsRepository.setNotificationPermissionGranted(granted)
            captureRepository.refreshPermissionStatus()
            if (granted) {
                captureRepository.startNotificationCapture()
            }
        }
    }

    fun onThemeSelected(theme: Int) {
        viewModelScope.launch {
            settingsRepository.setTheme(theme.coerceIn(0, 2))
        }
    }
}
