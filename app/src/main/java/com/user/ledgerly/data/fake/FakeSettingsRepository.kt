package com.user.ledgerly.data.fake

import com.user.ledgerly.domain.enums.SettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val _defaultMonthlyBudgetPaise = MutableStateFlow(0L) // Unset until user configures a manual limit
    private val _savingsCutPercent = MutableStateFlow(10)
    private val _spendingLimitMonths = MutableStateFlow(3)
    private val _spendingLimitOverridePaise = MutableStateFlow(0L)
    private val _dailySummaryEnabled = MutableStateFlow(true)
    private val _budgetAlertEnabled = MutableStateFlow(true)
    private val _warnThresholdPercent = MutableStateFlow(80)
    private val _weeklyReportEnabled = MutableStateFlow(false)
    private val _isOnboardingCompleted = MutableStateFlow(false)

    override val isBiometricEnabled: Flow<Boolean> = _isBiometricEnabled.asStateFlow()
    override val isAutoCategorizeEnabled: Flow<Boolean> = _isAutoCategorizeEnabled.asStateFlow()
    override val isSmsPermissionGranted: Flow<Boolean> = _isSmsPermissionGranted.asStateFlow()
    override val isNotificationPermissionGranted: Flow<Boolean> = _isNotificationPermissionGranted.asStateFlow()
    override val selectedTheme: Flow<Int> = _selectedTheme.asStateFlow()
    override val selectedCurrency: Flow<String> = _selectedCurrency.asStateFlow()
    override val selectedLanguage: Flow<String> = _selectedLanguage.asStateFlow()
    override val defaultMonthlyBudgetPaise: Flow<Long> = _defaultMonthlyBudgetPaise.asStateFlow()
    override val savingsCutPercent: Flow<Int> = _savingsCutPercent.asStateFlow()
    override val spendingLimitMonths: Flow<Int> = _spendingLimitMonths.asStateFlow()
    override val spendingLimitOverridePaise: Flow<Long> = _spendingLimitOverridePaise.asStateFlow()
    override val dailySummaryEnabled: Flow<Boolean> = _dailySummaryEnabled.asStateFlow()
    override val budgetAlertEnabled: Flow<Boolean> = _budgetAlertEnabled.asStateFlow()
    override val warnThresholdPercent: Flow<Int> = _warnThresholdPercent.asStateFlow()
    override val weeklyReportEnabled: Flow<Boolean> = _weeklyReportEnabled.asStateFlow()
    override val isOnboardingCompleted: Flow<Boolean> = _isOnboardingCompleted.asStateFlow()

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

    override suspend fun setSavingsCutPercent(percent: Int) {
        delay(10)
        _savingsCutPercent.value = percent.coerceIn(0, 50)
    }

    override suspend fun setSpendingLimitMonths(months: Int) {
        delay(10)
        _spendingLimitMonths.value = months.coerceIn(1, 12)
    }

    override suspend fun setSpendingLimitOverride(limitPaise: Long) {
        delay(10)
        _spendingLimitOverridePaise.value = limitPaise.coerceAtLeast(0L)
    }

    override suspend fun setDailySummaryEnabled(enabled: Boolean) {
        delay(10)
        _dailySummaryEnabled.value = enabled
    }

    override suspend fun setBudgetAlertEnabled(enabled: Boolean) {
        delay(10)
        _budgetAlertEnabled.value = enabled
    }

    override suspend fun setWarnThresholdPercent(percent: Int) {
        delay(10)
        _warnThresholdPercent.value = percent.coerceIn(50, 95)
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
