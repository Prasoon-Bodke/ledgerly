package com.user.ledgerly.domain.enums

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    // App preferences
    val isBiometricEnabled: Flow<Boolean>
    val isAutoCategorizeEnabled: Flow<Boolean>
    val isSmsPermissionGranted: Flow<Boolean>
    val isNotificationPermissionGranted: Flow<Boolean>
    val selectedTheme: Flow<Int> // 0=system, 1=light, 2=dark
    val selectedCurrency: Flow<String>
    val selectedLanguage: Flow<String>

    // Budget defaults
    val defaultMonthlyBudgetPaise: Flow<Long>

    // Learned spending limit
    val savingsCutPercent: Flow<Int>            // 0..50, default 10
    val spendingLimitMonths: Flow<Int>          // 1..12, default 3
    val spendingLimitOverridePaise: Flow<Long>  // 0 = use the learned average

    // Notifications
    val dailySummaryEnabled: Flow<Boolean>
    val budgetAlertEnabled: Flow<Boolean>
    val budgetAlertsEnabled: Flow<Boolean> get() = budgetAlertEnabled
    val warnThresholdPercent: Flow<Int> get() = kotlinx.coroutines.flow.flowOf(80)
    val weeklyReportEnabled: Flow<Boolean>

    // Onboarding
    val isOnboardingCompleted: Flow<Boolean>

    // Actions
    suspend fun setBiometricEnabled(enabled: Boolean)
    suspend fun setAutoCategorizeEnabled(enabled: Boolean)
    suspend fun setSmsPermissionGranted(granted: Boolean)
    suspend fun setNotificationPermissionGranted(granted: Boolean)
    suspend fun setTheme(theme: Int)
    suspend fun setCurrency(currency: String)
    suspend fun setLanguage(language: String)
    suspend fun setDefaultMonthlyBudget(budgetPaise: Long)
    suspend fun setSavingsCutPercent(percent: Int)
    suspend fun setSpendingLimitMonths(months: Int)
    suspend fun setSpendingLimitOverride(limitPaise: Long)
    suspend fun setDailySummaryEnabled(enabled: Boolean)
    suspend fun setBudgetAlertEnabled(enabled: Boolean)
    suspend fun setBudgetAlertsEnabled(enabled: Boolean) { setBudgetAlertEnabled(enabled) }
    suspend fun setWarnThresholdPercent(percent: Int) {}
    suspend fun setWeeklyReportEnabled(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
}