package com.prasoon.ledgerly.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.AppLockManager
import com.prasoon.ledgerly.domain.enums.AuthenticationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface LockUiState {
    data object Loading : LockUiState
    data object Empty : LockUiState
    data class Error(val message: String) : LockUiState
    data class Content(
        val biometricAvailable: Boolean,
        val hasPin: Boolean,
        val showPinEntry: Boolean,
        val pinInput: String,
        val errorMessage: String? = null,
        val isAuthenticating: Boolean = false
    ) : LockUiState
}

@HiltViewModel
class LockViewModel @Inject constructor(
    appLockManager: AppLockManager,
    private val coordinator: AppLockCoordinator
) : ViewModel() {

    private val showPinEntry = MutableStateFlow(false)
    private val pinInput = MutableStateFlow("")
    private val errorMessage = MutableStateFlow<String?>(null)
    private val isAuthenticating = MutableStateFlow(false)

    val uiState: StateFlow<LockUiState> = combine(
        appLockManager.biometricAvailable,
        appLockManager.hasPin,
        showPinEntry,
        pinInput,
        errorMessage,
        isAuthenticating
    ) { values ->
        val bioAvailable = values[0] as Boolean
        val hasPin = values[1] as Boolean
        val pinMode = values[2] as Boolean
        val pin = values[3] as String
        val err = values[4] as String?
        val authInProgress = values[5] as Boolean

        LockUiState.Content(
            biometricAvailable = bioAvailable,
            hasPin = hasPin,
            showPinEntry = pinMode || !bioAvailable,
            pinInput = pin,
            errorMessage = err,
            isAuthenticating = authInProgress
        ) as LockUiState
    }
        .catch { throwable ->
            emit(LockUiState.Error(throwable.message ?: "Unable to initialize app lock"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = LockUiState.Loading
        )

    fun switchToPinMode() {
        errorMessage.value = null
        pinInput.value = ""
        showPinEntry.value = true
    }

    fun switchToBiometricMode() {
        errorMessage.value = null
        pinInput.value = ""
        showPinEntry.value = false
    }

    fun onBiometricSucceeded() {
        viewModelScope.launch {
            isAuthenticating.value = true
            when (val result = coordinator.completeBiometricUnlock()) {
                is AuthenticationResult.Success -> {
                    errorMessage.value = null
                }

                is AuthenticationResult.Failure -> {
                    errorMessage.value = result.error
                }

                AuthenticationResult.Canceled -> {
                    errorMessage.value = null
                }

                AuthenticationResult.NotAvailable -> {
                    showPinEntry.value = true
                    errorMessage.value = "Biometric authentication unavailable. Enter PIN."
                }
            }
            isAuthenticating.value = false
        }
    }

    fun onBiometricError(message: String, switchToPin: Boolean) {
        if (switchToPin) {
            showPinEntry.value = true
            errorMessage.value = null
        } else {
            errorMessage.value = message
        }
    }

    fun onPinDigitEntered(digit: Char, hasPin: Boolean) {
        if (pinInput.value.length >= 4) return
        errorMessage.value = null
        val updated = pinInput.value + digit
        pinInput.value = updated
        if (updated.length == 4) {
            submitPin(updated, hasPin)
        }
    }

    fun onPinBackspace() {
        if (pinInput.value.isNotEmpty()) {
            pinInput.value = pinInput.value.dropLast(1)
            errorMessage.value = null
        }
    }

    private fun submitPin(pin: String, hasPin: Boolean) {
        viewModelScope.launch {
            isAuthenticating.value = true
            val ok = if (hasPin) {
                coordinator.verifyPinAndUnlock(pin)
            } else {
                coordinator.createPinAndUnlock(pin)
            }
            if (!ok) {
                pinInput.value = ""
                errorMessage.value = "Incorrect PIN. Try again."
            } else {
                pinInput.value = ""
                errorMessage.value = null
            }
            isAuthenticating.value = false
        }
    }
}
