package com.prasoon.ledgerly.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CaptureRepository
import com.prasoon.ledgerly.domain.enums.PermissionStatus
import com.prasoon.ledgerly.domain.enums.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface SettingsUiState {
    data object Loading : SettingsUiState
    data object Empty : SettingsUiState
    data class Error(val message: String) : SettingsUiState
    data class Content(
        val selectedTheme: Int,
        val isBiometricEnabled: Boolean,
        val isAutoCategorizeEnabled: Boolean,
        val smsPermissionStatus: PermissionStatus,
        val defaultMonthlyBudgetPaise: Long
    ) : SettingsUiState
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    captureRepository: CaptureRepository
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.selectedTheme,
        settingsRepository.isBiometricEnabled,
        settingsRepository.isAutoCategorizeEnabled,
        captureRepository.smsPermissionStatus,
        settingsRepository.defaultMonthlyBudgetPaise
    ) { theme, biometric, autoCat, smsStatus, budgetPaise ->
        SettingsUiState.Content(
            selectedTheme = theme,
            isBiometricEnabled = biometric,
            isAutoCategorizeEnabled = autoCat,
            smsPermissionStatus = smsStatus,
            defaultMonthlyBudgetPaise = budgetPaise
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
}
