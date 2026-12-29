package com.user.ledgerly.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.user.ledgerly.domain.enums.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.ledgerlySettingsPrefs by preferencesDataStore(name = "ledgerly_settings")

/**
 * Real DataStore-backed [SettingsRepository]. Persists preferences across restarts.
 */
@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : SettingsRepository {

    private val ds get() = context.ledgerlySettingsPrefs

    override val isBiometricEnabled: Flow<Boolean> = ds.data.map { it[KEY_BIOMETRIC] ?: false }
    override val isAutoCategorizeEnabled: Flow<Boolean> = ds.data.map { it[KEY_AUTO_CAT] ?: true }
    override val isSmsPermissionGranted: Flow<Boolean> = ds.data.map { it[KEY_SMS_PERM] ?: false }
    override val isNotificationPermissionGranted: Flow<Boolean> = ds.data.map { it[KEY_NOTIF_PERM] ?: false }
    override val selectedTheme: Flow<Int> = ds.data.map { it[KEY_THEME] ?: 0 }
    override val selectedCurrency: Flow<String> = ds.data.map { it[KEY_CURRENCY] ?: "INR" }
    override val selectedLanguage: Flow<String> = ds.data.map { it[KEY_LANGUAGE] ?: "en" }
    override val defaultMonthlyBudgetPaise: Flow<Long> = ds.data.map { it[KEY_DEFAULT_BUDGET] ?: 0L }
    override val savingsCutPercent: Flow<Int> = ds.data.map { it[KEY_SAVINGS_CUT] ?: 10 }
    override val spendingLimitMonths: Flow<Int> = ds.data.map { it[KEY_LIMIT_MONTHS] ?: 3 }
    override val spendingLimitOverridePaise: Flow<Long> = ds.data.map { it[KEY_LIMIT_OVERRIDE] ?: 0L }
    override val dailySummaryEnabled: Flow<Boolean> = ds.data.map { it[KEY_DAILY_SUMMARY] ?: true }
    override val budgetAlertEnabled: Flow<Boolean> = ds.data.map { it[KEY_BUDGET_ALERTS] ?: true }
    override val warnThresholdPercent: Flow<Int> = ds.data.map { (it[KEY_WARN_PERCENT] ?: 80).coerceIn(50, 95) }
    override val weeklyReportEnabled: Flow<Boolean> = ds.data.map { it[KEY_WEEKLY_REPORT] ?: false }
    override val isOnboardingCompleted: Flow<Boolean> = ds.data.map { it[KEY_ONBOARDED] ?: false }

    /** Additive email sync lookback days: 7, 30, or 90 (default 30). */
    val emailLookbackDays: Flow<Int> = ds.data.map { (it[KEY_EMAIL_LOOKBACK_DAYS] ?: 30).let { d -> if (d in setOf(7, 30, 90)) d else 30 } }

    suspend fun setEmailLookbackDays(days: Int) {
        val valid = if (days in setOf(7, 30, 90)) days else 30
        ds.edit { it[KEY_EMAIL_LOOKBACK_DAYS] = valid }
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) { ds.edit { it[KEY_BIOMETRIC] = enabled } }
    override suspend fun setAutoCategorizeEnabled(enabled: Boolean) { ds.edit { it[KEY_AUTO_CAT] = enabled } }
    override suspend fun setSmsPermissionGranted(granted: Boolean) { ds.edit { it[KEY_SMS_PERM] = granted } }
    override suspend fun setNotificationPermissionGranted(granted: Boolean) { ds.edit { it[KEY_NOTIF_PERM] = granted } }
    override suspend fun setTheme(theme: Int) { ds.edit { it[KEY_THEME] = theme.coerceIn(0, 2) } }
    override suspend fun setCurrency(currency: String) { ds.edit { it[KEY_CURRENCY] = currency } }
    override suspend fun setLanguage(language: String) { ds.edit { it[KEY_LANGUAGE] = language } }
    override suspend fun setDefaultMonthlyBudget(budgetPaise: Long) { ds.edit { it[KEY_DEFAULT_BUDGET] = budgetPaise.coerceAtLeast(0L) } }
    override suspend fun setSavingsCutPercent(percent: Int) { ds.edit { it[KEY_SAVINGS_CUT] = percent.coerceIn(0, 50) } }
    override suspend fun setSpendingLimitMonths(months: Int) { ds.edit { it[KEY_LIMIT_MONTHS] = months.coerceIn(1, 12) } }
    override suspend fun setSpendingLimitOverride(limitPaise: Long) { ds.edit { it[KEY_LIMIT_OVERRIDE] = limitPaise.coerceAtLeast(0L) } }
    override suspend fun setDailySummaryEnabled(enabled: Boolean) { ds.edit { it[KEY_DAILY_SUMMARY] = enabled } }
    override suspend fun setBudgetAlertEnabled(enabled: Boolean) { ds.edit { it[KEY_BUDGET_ALERTS] = enabled } }
    override suspend fun setWarnThresholdPercent(percent: Int) { ds.edit { it[KEY_WARN_PERCENT] = percent.coerceIn(50, 95) } }
    override suspend fun setWeeklyReportEnabled(enabled: Boolean) { ds.edit { it[KEY_WEEKLY_REPORT] = enabled } }
    override suspend fun setOnboardingCompleted(completed: Boolean) { ds.edit { it[KEY_ONBOARDED] = completed } }

    companion object {
        private val KEY_BIOMETRIC = booleanPreferencesKey("is_biometric_enabled")
        private val KEY_AUTO_CAT = booleanPreferencesKey("is_auto_categorize_enabled")
        private val KEY_SMS_PERM = booleanPreferencesKey("is_sms_permission_granted")
        private val KEY_NOTIF_PERM = booleanPreferencesKey("is_notification_permission_granted")
        private val KEY_THEME = intPreferencesKey("selected_theme")
        private val KEY_CURRENCY = stringPreferencesKey("selected_currency")
        private val KEY_LANGUAGE = stringPreferencesKey("selected_language")
        private val KEY_DEFAULT_BUDGET = longPreferencesKey("default_monthly_budget_paise")
        private val KEY_SAVINGS_CUT = intPreferencesKey("savings_cut_percent")
        private val KEY_LIMIT_MONTHS = intPreferencesKey("spending_limit_months")
        private val KEY_LIMIT_OVERRIDE = longPreferencesKey("spending_limit_override_paise")
        private val KEY_DAILY_SUMMARY = booleanPreferencesKey("daily_summary_enabled")
        private val KEY_BUDGET_ALERTS = booleanPreferencesKey("budget_alerts_enabled")
        private val KEY_WARN_PERCENT = intPreferencesKey("warn_threshold_percent")
        private val KEY_WEEKLY_REPORT = booleanPreferencesKey("weekly_report_enabled")
        private val KEY_ONBOARDED = booleanPreferencesKey("is_onboarding_completed")
        private val KEY_EMAIL_LOOKBACK_DAYS = intPreferencesKey("email_lookback_days")
    }
}
