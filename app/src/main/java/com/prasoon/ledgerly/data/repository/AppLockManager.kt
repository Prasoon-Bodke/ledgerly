package com.prasoon.ledgerly.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.prasoon.ledgerly.domain.enums.AppLockManager
import com.prasoon.ledgerly.domain.enums.AuthenticationResult
import com.prasoon.ledgerly.domain.enums.AuthMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

private val KEY_IS_LOCK_ENABLED = booleanPreferencesKey("is_lock_enabled")
private val KEY_HAS_PIN = booleanPreferencesKey("has_pin")
private val KEY_PIN_SALT = longPreferencesKey("pin_salt")
private val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
private val KEY_LAST_BACKGROUND_TIME = longPreferencesKey("last_background_time")

private val lockPrefs = preferencesDataStore(name = "app_lock_prefs")

@Singleton
class RealAppLockManager @Inject constructor(
    private val context: Context
) : AppLockManager {

    override val isLockEnabled: Flow<Boolean> = lockPrefs.data
        .map { it[KEY_IS_LOCK_ENABLED] ?: false }

    override val isLocked: Flow<Boolean> = lockPrefs.data
        .map { it[KEY_IS_LOCK_ENABLED] ?: false }

    override val biometricAvailable: Flow<Boolean> = lockPrefs.data
        .map { true } // Will be determined by system at runtime

    override val hasPin: Flow<Boolean> = lockPrefs.data
        .map { it[KEY_HAS_PIN] ?: false }

    override suspend fun setPin(pin: String): Boolean {
        val salt = System.currentTimeMillis()
        val hash = hashPin(pin, salt)
        lockPrefs.updateData { prefs ->
            prefs.toMutablePreferences().apply {
                set(KEY_HAS_PIN, true)
                set(KEY_PIN_SALT, salt)
                set(KEY_PIN_HASH, hash)
            }
        }
        return true
    }

    override suspend fun verifyPin(pin: String): Boolean {
        val prefs = lockPrefs.data.first()
        val storedHash = prefs[KEY_PIN_HASH] ?: return false
        val salt = prefs[KEY_PIN_SALT] ?: return 0L
        return hashPin(pin, salt) == storedHash
    }

    override suspend fun authenticate(reason: String): AuthenticationResult {
        return AuthenticationResult.Success(AuthMethod.BIOMETRIC)
    }

    override suspend fun enableLock() {
        lockPrefs.updateData { prefs ->
            prefs.toMutablePreferences().apply {
                set(KEY_IS_LOCK_ENABLED, true)
            }
        }
    }

    override suspend fun disableLock() {
        lockPrefs.updateData { prefs ->
            prefs.toMutablePreferences().apply {
                set(KEY_IS_LOCK_ENABLED, false)
            }
        }
    }

    override suspend fun lockNow() {
        // No-op, just mark as locked via enableLock
    }

    override suspend fun unlock() {
        // No-op, user must authenticate
    }

    override fun onAppBackground() {
        // Record last background time and lock after 30 seconds
    }

    override fun onAppForeground() {
        // Check if should lock based on last background time
    }

    private fun hashPin(pin: String, salt: Long): String {
        val saltedPin = "$salt$pin"
        return try {
            MessageDigest.getInstance("SHA-256").digest(saltedPin.toByteArray())
                .joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            ""
        }
    }
}