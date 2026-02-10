package com.gomoku.client.crypto

import android.util.Log
import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.domain.model.ConnectionStatus
import kotlinx.coroutines.flow.SharedFlow

private const val TAG = "ConnectionManager"

/**
 * 连接管理器
 *
 * 委托给 GameNetworkRepository 处理所有连接逻辑
 */
class ConnectionManager(
    private val networkRepository: GameNetworkRepository,
    private val cryptoService: CryptoService
) {
    val connectionEvents: SharedFlow<GameNetworkRepository.ConnectionEvent>
        get() = networkRepository.connectionEvents

    suspend fun connect(): Result<Unit> {
        return networkRepository.connect()
    }

    fun disconnect() {
        networkRepository.disconnect()
    }

    suspend fun ensureReady(): Result<Unit> {
        return networkRepository.ensureConnected()
    }

    fun getConnectionStatus(): ConnectionStatus {
        return networkRepository.getConnectionStatus()
    }

    fun isReady(): Boolean = networkRepository.getConnectionStatus() == ConnectionStatus.READY
    fun isConnecting(): Boolean = networkRepository.getConnectionStatus() == ConnectionStatus.CONNECTING
}
