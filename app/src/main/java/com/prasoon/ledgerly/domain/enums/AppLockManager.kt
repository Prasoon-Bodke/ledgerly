package com.prasoon.ledgerly.domain.enums

import kotlinx.coroutines.flow.Flow

sealed interface AppLockManager {
    val isLockEnabled: Flow<Boolean>
    val isLocked: Flow<Boolean>
    val biometricAvailable: Flow<Boolean>

    // PIN management
    val hasPin: Flow<Boolean>
    suspend fun setPin(pin: String): Boolean
    suspend fun verifyPin(pin: String): Boolean

    suspend fun authenticate(reason: String): AuthenticationResult
    suspend fun enableLock()
    suspend fun disableLock()
    suspend fun lockNow()
    suspend fun unlock()
    fun onAppBackground()
    fun onAppForeground()
}

sealed class AuthenticationResult {
    data class Success(val method: AuthMethod) : AuthenticationResult()
    data class Failure(val error: String) : AuthenticationResult()
    object Canceled : AuthenticationResult()
    object NotAvailable : AuthenticationResult()
}

enum class AuthMethod {
    BIOMETRIC,
    DEVICE_CREDENTIAL,
    NONE
}