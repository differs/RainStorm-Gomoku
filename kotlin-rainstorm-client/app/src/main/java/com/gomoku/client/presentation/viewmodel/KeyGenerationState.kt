package com.gomoku.client.presentation.viewmodel

/**
 * 密钥生成状态
 */
sealed class KeyGenerationState {
    data object Idle : KeyGenerationState()
    data object PendingAuthentication : KeyGenerationState()
    data object Generating : KeyGenerationState()
    data class Success(val publicKey: String) : KeyGenerationState()
    data class Error(val message: String) : KeyGenerationState()
}
