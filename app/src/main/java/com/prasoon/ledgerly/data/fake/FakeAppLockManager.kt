package com.prasoon.ledgerly.data.fake

import com.prasoon.ledgerly.domain.enums.AppLockManager
import com.prasoon.ledgerly.domain.enums.AuthenticationResult
import com.prasoon.ledgerly.domain.enums.AuthMethod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeAppLockManager @Inject constructor() : AppLockManager {

    private val _isLockEnabled = MutableStateFlow(false)
    private val _isLocked = MutableStateFlow(false)
    private val _biometricAvailable = MutableStateFlow(true)

    override val isLockEnabled: Flow<Boolean> = _isLockEnabled
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val isLocked: Flow<Boolean> = _isLocked
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), false)

    override val biometricAvailable: Flow<Boolean> = _biometricAvailable
        .distinctUntilChanged()
        .shareIn(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main.immediate), SharingStarted.WhileSubscribed(), true)

    override suspend fun authenticate(reason: String): AuthenticationResult {
        delay(500)
        if (!_biometricAvailable.value) {
            return AuthenticationResult.NotAvailable
        }
        if (!_isLockEnabled.value) {
            return AuthenticationResult.Success(AuthMethod.NONE)
        }
        // In fake, always succeed with biometric
        _isLocked.value = false
        return AuthenticationResult.Success(AuthMethod.BIOMETRIC)
    }

    override suspend fun enableLock() {
        delay(100)
        _isLockEnabled.value = true
        _isLocked.value = true
    }

    override suspend fun disableLock() {
        delay(100)
        _isLockEnabled.value = false
        _isLocked.value = false
    }

    override suspend fun lockNow() {
        delay(50)
        if (_isLockEnabled.value) {
            _isLocked.value = true
        }
    }

    override suspend fun unlock() {
        delay(50)
        _isLocked.value = false
    }

    override fun onAppBackground() {
        if (_isLockEnabled.value) {
            _isLocked.value = true
        }
    }

    override fun onAppForeground() {
        // Don't auto-unlock, require authentication
    }
}