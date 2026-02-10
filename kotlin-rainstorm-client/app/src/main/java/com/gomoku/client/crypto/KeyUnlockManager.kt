package com.gomoku.client.crypto

import android.content.Context
import androidx.biometric.BiometricManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KeyUnlockManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val UNLOCK_TIMEOUT_MS = 5 * 60 * 1000L
    }

    private val biometricManager = BiometricManager.from(context)

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _unlockState = MutableStateFlow<UnlockState>(UnlockState.Locked)
    val unlockState: StateFlow<UnlockState> = _unlockState.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    sealed class UnlockState {
        data object Locked : UnlockState()
        data object Authenticating : UnlockState()
        data object Unlocked : UnlockState()
        data class Error(val message: String) : UnlockState()
    }

    fun checkBiometricAvailability(): BiometricStatus {
        val result = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return when (result) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.Available
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricStatus.NoHardware
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricStatus.HardwareUnavailable
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NoneEnrolled
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricStatus.SecurityUpdateRequired
            else -> BiometricStatus.Unknown
        }
    }

    fun setAuthenticated(authenticated: Boolean) {
        _isUnlocked.value = authenticated
        _unlockState.value = if (authenticated) UnlockState.Unlocked else UnlockState.Locked
    }

    fun lock() {
        _isUnlocked.value = false
        _unlockState.value = UnlockState.Locked
    }

    fun clearError() {
        _lastError.value = null
    }

    sealed class AuthResult {
        data object Success : AuthResult()
        data object Failed : AuthResult()
        data class Error(val errorCode: Int, val message: String) : AuthResult()
        data object Cancelled : AuthResult()
    }

    enum class BiometricStatus {
        Available,
        NoHardware,
        HardwareUnavailable,
        NoneEnrolled,
        SecurityUpdateRequired,
        Unknown
    }

    /**
     * 清理资源 - 重置解锁状态
     * 当应用退出或需要重新认证时调用
     */
    fun onCleared() {
        lock()
        _lastError.value = null
    }
}
