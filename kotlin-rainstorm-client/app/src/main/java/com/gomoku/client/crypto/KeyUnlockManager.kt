package com.gomoku.client.crypto

import android.content.Context
import androidx.biometric.BiometricManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class KeyUnlockManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "KeyUnlockManager"
        private const val UNLOCK_TIMEOUT_MS = Long.MAX_VALUE  // 永久有效，直到 app 关闭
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
            BiometricManager.BIOMETRIC_SUCCESS -> {
                Timber.tag(TAG).d("🔐 BiometricStatus.Available")
                BiometricStatus.Available
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                Timber.tag(TAG).w("🔐 BiometricStatus.NoHardware")
                BiometricStatus.NoHardware
            }
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                Timber.tag(TAG).w("🔐 BiometricStatus.HardwareUnavailable")
                BiometricStatus.HardwareUnavailable
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                Timber.tag(TAG).w("🔐 BiometricStatus.NoneEnrolled")
                BiometricStatus.NoneEnrolled
            }
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> {
                Timber.tag(TAG).w("🔐 BiometricStatus.SecurityUpdateRequired")
                BiometricStatus.SecurityUpdateRequired
            }
            else -> {
                Timber.tag(TAG).e("🔐 BiometricStatus.Unknown (code=$result)")
                BiometricStatus.Unknown
            }
        }
    }

    fun setAuthenticated(authenticated: Boolean) {
        Timber.tag(TAG).d("🔐 setAuthenticated($authenticated), wasUnlocked=${_isUnlocked.value}")
        _isUnlocked.value = authenticated
        _unlockState.value = if (authenticated) UnlockState.Unlocked else UnlockState.Locked
        Timber.tag(TAG).d("🔐 _isUnlocked=${_isUnlocked.value}, _unlockState=${_unlockState.value}")
    }

    fun lock() {
        Timber.tag(TAG).d("🔐 lock() called")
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
        Timber.tag(TAG).d("🔐 onCleared() called")
        lock()
        _lastError.value = null
    }

    /**
     * 检查密钥是否存在但未解锁
     * 返回 true 表示有密钥但需要认证，返回 false 表示无密钥或已解锁
     */
    fun hasKeyButLocked(): Boolean {
        // 这里可以扩展为检查密钥是否存在
        // 目前简单返回：如果是锁定状态且没有错误，则可能是需要认证
        return _unlockState.value is UnlockState.Locked &&
               !(_lastError.value?.contains("No key found") == true)
    }
}
