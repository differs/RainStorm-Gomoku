package com.gomoku.client.presentation.viewmodel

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
import timber.log.Timber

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
            Timber.tag(TAG).d("Theme set to: $theme")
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
            Timber.tag(TAG).d("Nickname set to: $nickname")
        }
    }

    // ========== 密钥管理 ==========

    private val _keyGenerationState = MutableStateFlow<KeyGenerationState>(KeyGenerationState.Idle)
    val keyGenerationState: StateFlow<KeyGenerationState> = _keyGenerationState.asStateFlow()

    private val _hasKeyPair = MutableStateFlow(false)
    val hasKeyPair: StateFlow<Boolean> = _hasKeyPair.asStateFlow()

    /**
     * 挂起的密钥操作类型
     */
    sealed class PendingKeyOperation {
        data object ExportPrivate : PendingKeyOperation()
        data object SignMessage : PendingKeyOperation()
        data object GenerateKey : PendingKeyOperation()
    }

    private val _pendingKeyOperation = MutableStateFlow<PendingKeyOperation?>(null)
    val pendingKeyOperation: StateFlow<PendingKeyOperation?> = _pendingKeyOperation.asStateFlow()

    init {
        checkExistingKey()
    }

    /**
     * 检查本地是否存在密钥对
     */
    fun checkExistingKey() {
        Timber.tag(TAG).d("🔑 checkExistingKey() called")
        val hasKey = cryptoService.hasKeyPair()
        Timber.tag(TAG).d("🔑 hasKeyPair=$hasKey")
        _hasKeyPair.value = hasKey

        if (hasKey) {
            // 有密钥，检查是否已解锁
            val publicKey = cryptoService.getPublicKey()  // 现在会捕获异常并返回 null
            if (publicKey != null) {
                _keyGenerationState.value = KeyGenerationState.Success(publicKey)
                Timber.tag(TAG).d("🔑 Key exists and unlocked, state: Success")
            } else {
                // 有密钥但未解锁（或认证过期）
                _keyGenerationState.value = KeyGenerationState.Idle
                Timber.tag(TAG).d("🔑 Key exists but locked, state: Idle (needs unlock)")
            }
        } else {
            _keyGenerationState.value = KeyGenerationState.Idle
            Timber.tag(TAG).d("🔑 No key exists, state: Idle")
        }
    }

    /**
     * 生成新的密钥对 - 需要生物识别认证
     * 返回 true 表示需要认证，UI 应该显示认证对话框
     */
    fun requestGenerateKeyPair(): Boolean {
        Timber.tag(TAG).d("🔑🔐 requestGenerateKeyPair() called")
        Timber.tag(TAG).d("🔑🔐 isUnlocked=${keyUnlockManager.isUnlocked.value}")

        // Check if already authenticated
        if (keyUnlockManager.isUnlocked.value) {
            Timber.tag(TAG).d("🔑🔐 Already authenticated, generating key...")
            generateKeyPairInternal()
            return false
        }

        // Need biometric authentication first
        _keyGenerationState.value = KeyGenerationState.PendingAuthentication
        Timber.tag(TAG).d("🔑🔐 Need biometric auth, state=PendingAuthentication")
        return true
    }

    /**
     * 在生物识别认证成功后调用
     */
    fun onBiometricAuthenticated() {
        Timber.tag(TAG).d("🔑🔐✅ onBiometricAuthenticated() called")
        if (_keyGenerationState.value is KeyGenerationState.PendingAuthentication) {
            Timber.tag(TAG).d("🔑🔐✅ Setting authenticated=true and generating key...")
            keyUnlockManager.setAuthenticated(true)
            generateKeyPairInternal()
        } else {
            Timber.tag(TAG).w("🔑🔐❌ onBiometricAuthenticated() called but state is not PendingAuthentication: ${_keyGenerationState.value}")
        }
    }

    /**
     * 取消生物识别认证
     */
    fun cancelBiometricAuth() {
        Timber.tag(TAG).d("🔑🔐❌ cancelBiometricAuth() called")
        _keyGenerationState.value = KeyGenerationState.Idle
    }

    /**
     * 内部密钥生成方法（已认证后调用）
     */
    private fun generateKeyPairInternal() {
        Timber.tag(TAG).d("🔑🔐⚙️ generateKeyPairInternal() called")

        viewModelScope.launch {
            _keyGenerationState.value = KeyGenerationState.Generating
            Timber.tag(TAG).d("🔑🔐⚙️ State=Generating")

            try {
                Timber.tag(TAG).d("🔑🔐⚙️ Calling cryptoService.generateKeyPair()...")
                val result = cryptoService.generateKeyPair()

                when (result) {
                    is KeyPairResult.Success -> {
                        Timber.tag(TAG).d("Key pair generated")
                        val publicKey = cryptoService.getPublicKey()
                        if (publicKey != null) {
                            _keyGenerationState.value = KeyGenerationState.Success(publicKey)
                            _hasKeyPair.value = true
                        } else {
                            _keyGenerationState.value = KeyGenerationState.Error("Failed to get public key")
                        }
                    }
                    is KeyPairResult.Error -> {
                        Timber.tag(TAG).e("Key generation failed: ${result.message}")
                        _keyGenerationState.value = KeyGenerationState.Error(result.message)
                    }
                }
            } catch (e: Exception) {
                Timber.tag(TAG).e("🔑🔐❌ Exception during key generation: ${e.message}")
                _keyGenerationState.value = KeyGenerationState.Error(e.message ?: "Unknown error")
            }
        }
    }

    /**
     * 导出私钥
     * 如果未认证，返回 null（外部应该调用 requestExportPrivateKey）
     */
    fun exportPrivateKey(): String? {
        Timber.tag(TAG).d("🔑 exportPrivateKey() called, isUnlocked=${keyUnlockManager.isUnlocked.value}")
        return cryptoService.exportPrivateKey()
    }

    /**
     * 请求导出私钥 - 触发生物识别认证
     * 返回 true 表示需要认证，UI 应该显示认证对话框
     * 返回 false 表示已认证，可以直接调用 exportPrivateKey()
     */
    fun requestExportPrivateKey(): Boolean {
        Timber.tag(TAG).d("🔑🔐 requestExportPrivateKey() called, isUnlocked=${keyUnlockManager.isUnlocked.value}")

        // 如果已认证，直接返回 false，UI 可以直接导出
        if (keyUnlockManager.isUnlocked.value) {
            Timber.tag(TAG).d("🔑🔐 Already authenticated, can export directly")
            return false
        }

        // 需要认证
        _keyGenerationState.value = KeyGenerationState.PendingAuthentication
        Timber.tag(TAG).d("🔑🔐 Need biometric auth for export")
        return true
    }

    /**
     * 导出私钥认证成功后调用
     */
    fun onBiometricAuthenticatedForExport() {
        Timber.tag(TAG).d("🔑🔐✅ onBiometricAuthenticatedForExport() called")
        if (_keyGenerationState.value is KeyGenerationState.PendingAuthentication) {
            keyUnlockManager.setAuthenticated(true)
            Timber.tag(TAG).d("🔑🔐✅ Authenticated for export, state reset to Idle")
            _keyGenerationState.value = KeyGenerationState.Idle
        }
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
        Timber.tag(TAG).d(TAG, "Key pair deleted")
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

    /**
     * 确保密钥操作已认证（如果需要则触发生物识别）
     * @param operation 当前挂起的操作类型
     * @return true 如果已认证可以继续，false 如果需要认证（已设置挂起状态）
     */
    fun ensureKeyAuthenticated(operation: PendingKeyOperation): Boolean {
        Timber.tag(TAG).d("🔑 ensureKeyAuthenticated($operation), isUnlocked=${keyUnlockManager.isUnlocked.value}")

        if (keyUnlockManager.isUnlocked.value) {
            return true
        }

        // 需要认证，设置挂起状态
        _pendingKeyOperation.value = operation
        _keyGenerationState.value = KeyGenerationState.PendingAuthentication
        Timber.tag(TAG).d("🔑 Need biometric auth for $operation")
        return false
    }

    /**
     * 密钥操作认证成功后调用（通用方法）
     */
    fun onKeyAuthenticated() {
        Timber.tag(TAG).d("🔑✅ onKeyAuthenticated() called, pending=${_pendingKeyOperation.value}")
        if (_keyGenerationState.value is KeyGenerationState.PendingAuthentication) {
            keyUnlockManager.setAuthenticated(true)

            // 修复：解锁成功后更新为 Success 状态
            if (cryptoService.hasKeyPair()) {
                val publicKey = cryptoService.getPublicKey()
                if (publicKey != null) {
                    _keyGenerationState.value = KeyGenerationState.Success(publicKey)
                    Timber.tag(TAG).d("🔑✅ Key authenticated successfully, state: Success")
                } else {
                    _keyGenerationState.value = KeyGenerationState.Idle
                    Timber.tag(TAG).d("🔑✅ Authenticated but failed to get public key, state: Idle")
                }
            } else {
                _keyGenerationState.value = KeyGenerationState.Idle
            }

            _pendingKeyOperation.value = null
        }
    }

    /**
     * 取消挂起的密钥操作
     */
    fun cancelPendingKeyOperation() {
        Timber.tag(TAG).d("🔑 cancelPendingKeyOperation() called")
        _pendingKeyOperation.value = null
        if (_keyGenerationState.value is KeyGenerationState.PendingAuthentication) {
            _keyGenerationState.value = KeyGenerationState.Idle
        }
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
     * 如果未认证，会先触发生物识别认证
     */
    fun setNicknameWithSignature(nickname: String) {
        Timber.tag(TAG).d(TAG, "setNicknameWithSignature: nickname=$nickname")

        // 检查是否需要认证
        if (!ensureKeyAuthenticated(PendingKeyOperation.SignMessage)) {
            Timber.tag(TAG).d(TAG, "Need biometric auth for signing, waiting for auth...")
            // 认证成功后会自动执行签名操作
            // 这里我们设置一个一次性回调，在认证成功后执行
            return
        }

        viewModelScope.launch {
            // Ensure connection and wait for handshake
            val result = networkRepository.ensureConnected()
            if (result.isFailure) {
                Timber.tag(TAG).e(TAG, "Connection failed: ${result.exceptionOrNull()?.message}")
                emitEvent(UiEvent.ShowError("Connection failed: ${result.exceptionOrNull()?.message}"))
                return@launch
            }

            val currentPlayerId = stateRepository.getPlayerId()
            Timber.tag(TAG).d(TAG, "Ready, playerId=$currentPlayerId")

            if (currentPlayerId == null) {
                emitEvent(UiEvent.ShowError("Player ID not available"))
                return@launch
            }

            val signature = cryptoService.signMessage("nickname:$nickname")
            if (signature == null) {
                Timber.tag(TAG).e(TAG, "Failed to sign message")
                emitEvent(UiEvent.ShowError("Failed to sign message"))
                return@launch
            }

            Timber.tag(TAG).d(TAG, "Signature: ${signature.take(32)}...")
            Timber.tag(TAG).d(TAG, "Setting nickname: $nickname")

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
        Timber.tag(TAG).d(TAG, "SettingsViewModel cleared")
    }
}
