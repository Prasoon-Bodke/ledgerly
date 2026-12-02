package com.prasoon.ledgerly.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CaptureRepository
import com.prasoon.ledgerly.domain.enums.PermissionStatus
import com.prasoon.ledgerly.domain.enums.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class OnboardingStep(val index: Int) {
    WELCOME(0),
    SMS_ACCESS(1),
    NOTIFICATION_ACCESS(2)
}

sealed interface OnboardingUiState {
    data object Loading : OnboardingUiState
    data class Error(val message: String) : OnboardingUiState
    data class Content(
        val step: OnboardingStep = OnboardingStep.WELCOME,
        val smsPermissionStatus: PermissionStatus = PermissionStatus.NOT_REQUESTED,
        val notificationPermissionStatus: PermissionStatus = PermissionStatus.NOT_REQUESTED,
        val smsDeniedMessage: String? = null,
        val smsPermanentlyDenied: Boolean = false,
        val notificationDeniedMessage: String? = null,
        val isCompleted: Boolean = false
    ) : OnboardingUiState
}

private data class OnboardingLocalState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val smsDeniedMessage: String? = null,
    val smsPermanentlyDenied: Boolean = false,
    val notificationDeniedMessage: String? = null,
    val smsOverrideStatus: PermissionStatus? = null,
    val notificationOverrideStatus: PermissionStatus? = null
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val captureRepository: CaptureRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val localState = MutableStateFlow(OnboardingLocalState())

    val uiState: StateFlow<OnboardingUiState> = combine(
        localState,
        captureRepository.smsPermissionStatus,
        captureRepository.notificationPermissionStatus,
        settingsRepository.isOnboardingCompleted
    ) { local, smsStatus, notifStatus, isCompleted ->
        OnboardingUiState.Content(
            step = local.step,
            smsPermissionStatus = local.smsOverrideStatus ?: smsStatus,
            notificationPermissionStatus = local.notificationOverrideStatus ?: notifStatus,
            smsDeniedMessage = local.smsDeniedMessage,
            smsPermanentlyDenied = local.smsPermanentlyDenied,
            notificationDeniedMessage = local.notificationDeniedMessage,
            isCompleted = isCompleted
        ) as OnboardingUiState
    }
        .catch { throwable ->
            emit(OnboardingUiState.Error(throwable.message ?: "Unable to load onboarding"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OnboardingUiState.Loading
        )

    fun onGetStarted() {
        localState.update { it.copy(step = OnboardingStep.SMS_ACCESS) }
    }

    fun onBack() {
        localState.update { state ->
            val previous = when (state.step) {
                OnboardingStep.WELCOME -> OnboardingStep.WELCOME
                OnboardingStep.SMS_ACCESS -> OnboardingStep.WELCOME
                OnboardingStep.NOTIFICATION_ACCESS -> OnboardingStep.SMS_ACCESS
            }
            state.copy(step = previous)
        }
    }

    fun onSmsPermissionResult(granted: Boolean, shouldShowRationale: Boolean) {
        viewModelScope.launch {
            if (granted) {
                captureRepository.requestSmsPermission()
                captureRepository.startSmsCapture()
                settingsRepository.setSmsPermissionGranted(true)
                localState.update {
                    it.copy(
                        smsOverrideStatus = PermissionStatus.GRANTED,
                        smsDeniedMessage = null,
                        smsPermanentlyDenied = false,
                        step = OnboardingStep.NOTIFICATION_ACCESS
                    )
                }
            } else {
                settingsRepository.setSmsPermissionGranted(false)
                val permanentlyDenied = !shouldShowRationale
                localState.update {
                    it.copy(
                        smsOverrideStatus = if (permanentlyDenied) {
                            PermissionStatus.PERMANENTLY_DENIED
                        } else {
                            PermissionStatus.DENIED
                        },
                        smsPermanentlyDenied = permanentlyDenied,
                        smsDeniedMessage = if (permanentlyDenied) {
                            "SMS permission is permanently denied. Open App Settings to enable SMS access, or skip and add transactions manually."
                        } else {
                            "SMS permission was denied. Ledgerly needs SMS access to read bank alerts, or you can skip and add transactions manually."
                        }
                    )
                }
            }
        }
    }

    fun onSkipSms() {
        localState.update {
            it.copy(
                smsDeniedMessage = null,
                step = OnboardingStep.NOTIFICATION_ACCESS
            )
        }
    }

    fun onNotificationAccessResult(granted: Boolean, userReturnedFromSettings: Boolean) {
        viewModelScope.launch {
            captureRepository.refreshPermissionStatus()
            if (granted) {
                captureRepository.requestNotificationPermission()
                captureRepository.startNotificationCapture()
                settingsRepository.setNotificationPermissionGranted(true)
                localState.update {
                    it.copy(
                        notificationOverrideStatus = PermissionStatus.GRANTED,
                        notificationDeniedMessage = null
                    )
                }
                settingsRepository.setOnboardingCompleted(true)
            } else if (userReturnedFromSettings) {
                settingsRepository.setNotificationPermissionGranted(false)
                localState.update {
                    it.copy(
                        notificationOverrideStatus = PermissionStatus.DENIED,
                        notificationDeniedMessage = "Notification access is not enabled yet. Tap Allow to open Notification access settings, or skip to add manually."
                    )
                }
            }
        }
    }

    fun onSkipOnboarding() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(true)
        }
    }
}
