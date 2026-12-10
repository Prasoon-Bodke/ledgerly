package com.user.ledgerly.ui.savings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.user.ledgerly.domain.enums.SettingsRepository
import com.user.ledgerly.domain.model.SavingTip
import com.user.ledgerly.domain.model.SpendLimit
import com.user.ledgerly.domain.usecase.GetSavingsTips
import com.user.ledgerly.domain.usecase.GetSpendLimit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SavingsTipsUiState {
    data object Loading : SavingsTipsUiState
    data object Error : SavingsTipsUiState
    data class Content(
        val limit: SpendLimit,
        val tips: List<SavingTip>,
        val cutPercent: Int
    ) : SavingsTipsUiState
}

@HiltViewModel
class SavingsTipsViewModel @Inject constructor(
    private val getSpendLimit: GetSpendLimit,
    getSavingsTips: GetSavingsTips,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<SavingsTipsUiState> = combine(
        getSpendLimit(),
        getSavingsTips(),
        settingsRepository.savingsCutPercent
    ) { limit, tips, cutPercent ->
        SavingsTipsUiState.Content(
            limit = limit,
            tips = tips,
            cutPercent = cutPercent
        ) as SavingsTipsUiState
    }
        .catch { emit(SavingsTipsUiState.Error) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SavingsTipsUiState.Loading
        )

    fun onCutSelected(percent: Int) {
        viewModelScope.launch {
            settingsRepository.setSavingsCutPercent(percent)
        }
    }
}
