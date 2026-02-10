package com.gomoku.client.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.crypto.CryptoService
import com.gomoku.client.crypto.KeyPairResult
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.data.preferences.PreferencesManager
import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.data.repository.GameStateRepository
import com.gomoku.client.domain.model.Player
import com.gomoku.client.presentation.ui.theme.AppTheme
import com.gomoku.client.presentation.viewmodel.events.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 设置 ViewModel
 *
 * 负责管理用户设置：
 * - 主题设置
 * - 昵称设置
 * - 密钥管理
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val cryptoService: CryptoService,
    private val networkRepository: GameNetworkRepository,
    private val stateRepository: GameStateRepository,
    private val keyUnlockManager: KeyUnlockManager
) : ViewModel() {

    companion object {
        private const val TAG = "SettingsVM"
    }

    // ========== 主题设置 ==========

    val appTheme: StateFlow<AppTheme> = preferencesManager.appTheme
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppTheme.CLASSIC
        )

    fun setAppTheme(theme: AppTheme) {
        viewModelScope.launch {
            preferencesManager.setAppTheme(theme)
            Log.d(TAG, "Theme set to: $theme")
        }
    }

    // ========== 昵称设置 ==========

    val userNickname: StateFlow<String> = preferencesManager.userNickname
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    fun setNickname(nickname: String) {
        viewModelScope.launch {
            preferencesManager.setUserNickname(nickname)
            Log.d(TAG, "Nickname set to: $nickname")
        }
    }

    // ========== 密钥管理 ==========

    private val _keyGenerationState = MutableStateFlow<KeyGenerationState>(KeyGenerationState.Idle)
    val keyGenerationState: StateFlow<KeyGenerationState> = _keyGenerationState.asStateFlow()

    private val _hasKeyPair = MutableStateFlow(false)
    val hasKeyPair: StateFlow<Boolean> = _hasKeyPair.asStateFlow()

    init {
        checkExistingKey()
    }

    /**
     * 检查本地是否存在密钥对
     */
    fun checkExistingKey() {
        val hasKey = cryptoService.hasKeyPair()
        _hasKeyPair.value = hasKey

        if (hasKey) {
            val publicKey = cryptoService.getPublicKey()
            if (publicKey != null) {
                _keyGenerationState.value = KeyGenerationState.Success(publicKey)
            } else {
                _keyGenerationState.value = KeyGenerationState.Idle
            }
        } else {
            _keyGenerationState.value = KeyGenerationState.Idle
        }
    }

    /**
     * 生成新的密钥对 - 需要生物识别认证
     * 返回 true 表示需要认证，UI 应该显示认证对话框
     */
    fun requestGenerateKeyPair(): Boolean {
        Log.d(TAG, "Requesting key pair generation with biometric auth")

        // Check if already authenticated
        if (keyUnlockManager.isUnlocked.value) {
            generateKeyPairInternal()
            return false
        }

        // Need biometric authentication first
        _keyGenerationState.value = KeyGenerationState.PendingAuthentication
        return true
    }

    /**
     * 在生物识别认证成功后调用
     */
    fun onBiometricAuthenticated() {
        if (_keyGenerationState.value is KeyGenerationState.PendingAuthentication) {
            keyUnlockManager.setAuthenticated(true)
            generateKeyPairInternal()
        }
    }

    /**
     * 取消生物识别认证
     */
    fun cancelBiometricAuth() {
        _keyGenerationState.value = KeyGenerationState.Idle
    }

    /**
     * 内部密钥生成方法（已认证后调用）
     */
    private fun generateKeyPairInternal() {
        Log.d(TAG, "Generating key pair (authenticated)...")

        viewModelScope.launch {
            _keyGenerationState.value = KeyGenerationState.Generating

            try {
                val result = cryptoService.generateKeyPair()

                when (result) {
                    is KeyPairResult.Success -> {
                        val publicKey = cryptoService.getPublicKey()
                        if (publicKey != null) {
                            _keyGenerationState.value = KeyGenerationState.Success(publicKey)
                            _hasKeyPair.value = true
                            Log.d(TAG, "Key pair generated successfully")
                        } else {
                            _keyGenerationState.value = KeyGenerationState.Error("Failed to get public key")
                        }
                    }
                    is KeyPairResult.Error -> {
                        _keyGenerationState.value = KeyGenerationState.Error(result.message)
                        Log.e(TAG, "Key generation failed: ${result.message}")
                    }
                }
            } catch (e: Exception) {
                _keyGenerationState.value = KeyGenerationState.Error(e.message ?: "Unknown error")
                Log.e(TAG, "Key generation exception: ${e.message}")
            }
        }
    }

    /**
     * 导出私钥
     */
    fun exportPrivateKey(): String? {
        return cryptoService.exportPrivateKey()
    }

    /**
     * 导出公钥
     */
    fun exportPublicKey(): String? {
        return cryptoService.exportPublicKey()
    }

    /**
     * 导入私钥
     */
    fun importPrivateKey(base64Key: String): Boolean {
        val success = cryptoService.importPrivateKey(base64Key)
        if (success) {
            checkExistingKey()
        }
        return success
    }

    /**
     * 删除密钥对
     */
    fun deleteKeyPair() {
        cryptoService.deleteKeyPair()
        _hasKeyPair.value = false
        _keyGenerationState.value = KeyGenerationState.Idle
        Log.d(TAG, "Key pair deleted")
    }

    /**
     * 获取公钥
     */
    fun getPublicKey(): String? {
        return cryptoService.getPublicKey()
    }

    /**
     * 签名消息
     */
    fun signMessage(message: String): String? {
        return cryptoService.signMessage(message)
    }

    // ========== UI 事件 ==========

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    private fun emitEvent(event: UiEvent) {
        viewModelScope.launch {
            _uiEvents.emit(event)
        }
    }

    /**
     * 设置昵称（需要签名验证）
     */
    fun setNicknameWithSignature(nickname: String) {
        Log.d(TAG, "setNicknameWithSignature: nickname=$nickname")

        viewModelScope.launch {
            // Ensure connection and wait for handshake
            val result = networkRepository.ensureConnected()
            if (result.isFailure) {
                Log.e(TAG, "Connection failed: ${result.exceptionOrNull()?.message}")
                emitEvent(UiEvent.ShowError("Connection failed: ${result.exceptionOrNull()?.message}"))
                return@launch
            }

            val currentPlayerId = stateRepository.getPlayerId()
            Log.d(TAG, "Ready, playerId=$currentPlayerId")

            if (currentPlayerId == null) {
                emitEvent(UiEvent.ShowError("Player ID not available"))
                return@launch
            }

            val signature = cryptoService.signMessage("nickname:$nickname")
            if (signature == null) {
                emitEvent(UiEvent.ShowError("Failed to sign message"))
                return@launch
            }

            Log.d(TAG, "Signature: ${signature.take(32)}...")
            Log.d(TAG, "Setting nickname: $nickname")

            // Note: The actual nickname setting would require a ClientMessage.SetNickname
            // For now, just save locally and emit success
            preferencesManager.setUserNickname(nickname)
            updateUserNickname(nickname)
            emitEvent(UiEvent.ShowMessage("Nickname saved successfully"))
        }
    }

    /**
     * 确保连接到服务器（用于在线游戏）
     *
     * @deprecated 改用 [GameNetworkRepository.ensureConnected]
     */
    @Deprecated(
        message = "Use GameNetworkRepository.ensureConnected() instead",
        replaceWith = ReplaceWith("networkRepository.ensureConnected()")
    )
    suspend fun ensureConnected(): Result<Unit> {
        return try {
            networkRepository.ensureConnected()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun updateUserNickname(nickname: String) {
        // Update in state repository as well
        viewModelScope.launch {
            stateRepository.updateUserNickname(nickname)
        }
    }

    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "SettingsViewModel cleared")
    }
}
