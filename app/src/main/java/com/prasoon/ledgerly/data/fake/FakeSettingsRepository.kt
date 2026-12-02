package com.prasoon.ledgerly.data.fake

import com.prasoon.ledgerly.domain.enums.PermissionStatus
import com.prasoon.ledgerly.domain.enums.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeSettingsRepository @Inject constructor() : SettingsRepository {

    private val _isBiometricEnabled = MutableStateFlow(false)
    private val _isAutoCategorizeEnabled = MutableStateFlow(true)
    private val _isSmsPermissionGranted = MutableStateFlow(false)
    private val _isNotificationPermissionGranted = MutableStateFlow(false)
    private val _selectedTheme = MutableStateFlow(0) // 0=system, 1=light, 2=dark
    private val _selectedCurrency = MutableStateFlow("INR")
    private val _selectedLanguage = MutableStateFlow("en")
    private val _defaultMonthlyBudgetPaise = MutableStateFlow(3000000L) // ₹30,000
    private val _dailySummaryEnabled = MutableStateFlow(true)
    private val _budgetAlertEnabled = MutableStateFlow(true)
    private val _weeklyReportEnabled = MutableStateFlow(false)
    private val _isOnboardingCompleted = MutableStateFlow(false)

    override val isBiometricEnabled: Flow<Boolean> = _isBiometricEnabled
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val isAutoCategorizeEnabled: Flow<Boolean> = _isAutoCategorizeEnabled
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), true)

    override val isSmsPermissionGranted: Flow<Boolean> = _isSmsPermissionGranted
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val isNotificationPermissionGranted: Flow<Boolean> = _isNotificationPermissionGranted
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val selectedTheme: Flow<Int> = _selectedTheme
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 0)

    override val selectedCurrency: Flow<String> = _selectedCurrency
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), "INR")

    override val selectedLanguage: Flow<String> = _selectedLanguage
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), "en")

    override val defaultMonthlyBudgetPaise: Flow<Long> = _defaultMonthlyBudgetPaise
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), 3000000L)

    override val dailySummaryEnabled: Flow<Boolean> = _dailySummaryEnabled
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), true)

    override val budgetAlertEnabled: Flow<Boolean> = _budgetAlertEnabled
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), true)

    override val weeklyReportEnabled: Flow<Boolean> = _weeklyReportEnabled
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val isOnboardingCompleted: Flow<Boolean> = _isOnboardingCompleted
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        delay(10)
        _isBiometricEnabled.value = enabled
    }

    override suspend fun setAutoCategorizeEnabled(enabled: Boolean) {
        delay(10)
        _isAutoCategorizeEnabled.value = enabled
    }

    override suspend fun setSmsPermissionGranted(granted: Boolean) {
        delay(10)
        _isSmsPermissionGranted.value = granted
    }

    override suspend fun setNotificationPermissionGranted(granted: Boolean) {
        delay(10)
        _isNotificationPermissionGranted.value = granted
    }

    override suspend fun setTheme(theme: Int) {
        delay(10)
        _selectedTheme.value = theme
    }

    override suspend fun setCurrency(currency: String) {
        delay(10)
        _selectedCurrency.value = currency
    }

    override suspend fun setLanguage(language: String) {
        delay(10)
        _selectedLanguage.value = language
    }

    override suspend fun setDefaultMonthlyBudget(budgetPaise: Long) {
        delay(10)
        _defaultMonthlyBudgetPaise.value = budgetPaise
    }

    override suspend fun setDailySummaryEnabled(enabled: Boolean) {
        delay(10)
        _dailySummaryEnabled.value = enabled
    }

    override suspend fun setBudgetAlertEnabled(enabled: Boolean) {
        delay(10)
        _budgetAlertEnabled.value = enabled
    }

    override suspend fun setWeeklyReportEnabled(enabled: Boolean) {
        delay(10)
        _weeklyReportEnabled.value = enabled
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        delay(10)
        _isOnboardingCompleted.value = completed
    }
}