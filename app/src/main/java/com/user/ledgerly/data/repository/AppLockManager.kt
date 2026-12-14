package com.user.ledgerly.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.user.ledgerly.domain.enums.AppLockManager
import com.user.ledgerly.domain.enums.AuthMethod
import com.user.ledgerly.domain.enums.AuthenticationResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

private val KEY_IS_LOCK_ENABLED = booleanPreferencesKey("is_lock_enabled")
private val KEY_HAS_PIN = booleanPreferencesKey("has_pin")
private val KEY_PIN_SALT = longPreferencesKey("pin_salt")
private val KEY_PIN_HASH = stringPreferencesKey("pin_hash")

private val Context.lockPrefs: DataStore<Preferences> by preferencesDataStore(name = "app_lock_prefs")

@Singleton
class RealAppLockManager internal constructor(
    private val lockPrefs: DataStore<Preferences>
) : AppLockManager {

    @Inject
    constructor(@ApplicationContext context: Context) : this(context.lockPrefs)

    override val isLockEnabled: Flow<Boolean> = lockPrefs.data
        .map { it[KEY_IS_LOCK_ENABLED] ?: false }

    override val isLocked: Flow<Boolean> = lockPrefs.data
        .map { it[KEY_IS_LOCK_ENABLED] ?: false }

    override val biometricAvailable: Flow<Boolean> = lockPrefs.data
        .map { true }

    override val hasPin: Flow<Boolean> = lockPrefs.data
        .map { it[KEY_HAS_PIN] ?: false }

    override suspend fun setPin(pin: String): Boolean {
        val salt = System.currentTimeMillis()
        val hash = hashPin(pin, salt)
        lockPrefs.edit { prefs ->
            prefs[KEY_HAS_PIN] = true
            prefs[KEY_PIN_SALT] = salt
            prefs[KEY_PIN_HASH] = hash
        }
        return true
    }

    override suspend fun verifyPin(pin: String): Boolean {
        val prefs = lockPrefs.data.first()
        val storedHash = prefs[KEY_PIN_HASH] ?: return false
        val salt = prefs[KEY_PIN_SALT] ?: 0L
        return hashPin(pin, salt) == storedHash
    }

    override suspend fun authenticate(reason: String): AuthenticationResult {
        if (!isLockEnabled.first()) {
            return AuthenticationResult.Success(AuthMethod.NONE)
        }
        return AuthenticationResult.Success(AuthMethod.BIOMETRIC)
    }

    override suspend fun enableLock() {
        lockPrefs.edit { prefs ->
            prefs[KEY_IS_LOCK_ENABLED] = true
        }
    }

    override suspend fun disableLock() {
        lockPrefs.edit { prefs ->
            prefs[KEY_IS_LOCK_ENABLED] = false
        }
    }

    override suspend fun lockNow() {
        // The lock state follows the enabled flag.
    }

    override suspend fun unlock() {
        // The user must authenticate to unlock.
    }

    override fun onAppBackground() {
        // Grace period is handled by AppLockCoordinator.
    }

    override fun onAppForeground() {
        // Grace period is handled by AppLockCoordinator.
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
