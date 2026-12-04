package com.prasoon.ledgerly.ui.lock

import com.prasoon.ledgerly.domain.enums.AppLockManager
import com.prasoon.ledgerly.domain.enums.AuthenticationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates app lock session state in the UI layer, delegating lock/PIN/auth
 * operations to [AppLockManager] from `domain/` and enforcing the 30-second
 * background timeout.
 */
@Singleton
class AppLockCoordinator @Inject constructor(
    private val appLockManager: AppLockManager
) {
    companion object {
        const val BACKGROUND_LOCK_TIMEOUT_MS = 30_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _isSessionUnlocked = MutableStateFlow(false)
    private var backgroundedAtMs: Long = 0L

    val isLockEnabled: StateFlow<Boolean> = appLockManager.isLockEnabled
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), false)

    val isLockRequired: StateFlow<Boolean> = combine(
        appLockManager.isLockEnabled,
        _isSessionUnlocked
    ) { enabled, unlocked ->
        enabled && !unlocked
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), false)

    fun onAppBackground(nowMs: Long = System.currentTimeMillis()) {
        backgroundedAtMs = nowMs
        appLockManager.onAppBackground()
    }

    fun onAppForeground(nowMs: Long = System.currentTimeMillis()) {
        appLockManager.onAppForeground()
        val elapsed = if (backgroundedAtMs > 0L) nowMs - backgroundedAtMs else 0L
        backgroundedAtMs = 0L
        if (elapsed >= BACKGROUND_LOCK_TIMEOUT_MS) {
            scope.launch {
                if (appLockManager.isLockEnabled.first()) {
                    _isSessionUnlocked.value = false
                    appLockManager.lockNow()
                }
            }
        }
    }

    suspend fun completeBiometricUnlock(): AuthenticationResult {
        val result = appLockManager.authenticate("Unlock Ledgerly")
        if (result is AuthenticationResult.Success) {
            appLockManager.unlock()
            _isSessionUnlocked.value = true
        }
        return result
    }

    suspend fun verifyPinAndUnlock(pin: String): Boolean {
        val valid = appLockManager.verifyPin(pin)
        if (valid) {
            appLockManager.unlock()
            _isSessionUnlocked.value = true
        }
        return valid
    }

    suspend fun createPinAndUnlock(pin: String): Boolean {
        val created = appLockManager.setPin(pin)
        if (created) {
            appLockManager.unlock()
            _isSessionUnlocked.value = true
        }
        return created
    }

    suspend fun enableAppLock() {
        _isSessionUnlocked.value = true
        appLockManager.enableLock()
    }

    suspend fun disableAppLock() {
        appLockManager.disableLock()
        _isSessionUnlocked.value = true
    }
}
