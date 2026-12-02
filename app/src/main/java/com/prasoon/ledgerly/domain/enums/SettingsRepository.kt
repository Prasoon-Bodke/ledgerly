package com.prasoon.ledgerly.domain.enums

import kotlinx.coroutines.flow.Flow

sealed interface SettingsRepository {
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

    // Notifications
    val dailySummaryEnabled: Flow<Boolean>
    val budgetAlertEnabled: Flow<Boolean>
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
    suspend fun setDailySummaryEnabled(enabled: Boolean)
    suspend fun setBudgetAlertEnabled(enabled: Boolean)
    suspend fun setWeeklyReportEnabled(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
}