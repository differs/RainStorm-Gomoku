package com.gomoku.client.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.data.repository.GameStateRepository
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent
import com.gomoku.client.presentation.viewmodel.events.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

/**
 * 观战模式 ViewModel
 *
 * 负责管理观战功能：
 * - 进入观战
 * - 观察游戏
 * - 退出观战
 *
 * 遵循单一职责原则，专注于观战场景。
 *
 * 使用新架构：
 * - [GameNetworkRepository]: 网络通信
 * - [GameStateRepository]: 游戏状态
 */
@HiltViewModel
class SpectatorViewModel @Inject constructor(
    private val networkRepository: GameNetworkRepository,
    private val stateRepository: GameStateRepository
) : ViewModel() {

    companion object {
        private const val TAG = "SpectatorVM"
    }

    // ========== 观战状态 ==========

    val spectatorGame: StateFlow<SpectatorGameRoom?> = stateRepository.spectatorGame

    val gameStatus: StateFlow<GameStatus> = stateRepository.gameStatus

    // ========== UI 事件 ==========

    private val _onlineGameEvents = MutableSharedFlow<OnlineGameEvent>()
    val onlineGameEvents: SharedFlow<OnlineGameEvent> = _onlineGameEvents.asSharedFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    init {
        observeSpectatorEvents()
    }

    private fun observeSpectatorEvents() {
        viewModelScope.launch {
            stateRepository.uiEvents.collect { event ->
                when (event) {
                    is OnlineGameEvent.EnterSpectatorMode -> {
                        Log.d(TAG, "Entering spectator mode: ${event.gameRoom.id}")
                        _onlineGameEvents.emit(event)
                    }
                    else -> {}
                }
            }
        }
    }

    // ========== 观战操作 ==========

    /**
     * 进入观战模式
     */
    fun enterSpectatorMode(gameId: String) {
        Log.d(TAG, "Entering spectator mode for game: $gameId")
        networkRepository.watchRoom(gameId)
        stateRepository.updateGameStatus(GameStatus.IN_PROGRESS)
    }

    /**
     * 退出观战模式
     */
    fun exitSpectatorMode() {
        Log.d(TAG, "Exiting spectator mode")
        stateRepository.updateSpectatorGame(null)
        stateRepository.updateGameStatus(GameStatus.IDLE)
    }

    /**
     * 刷新观战列表
     */
    fun refreshGame() {
        Log.d(TAG, "Refreshing spectator game")
    }

    // ========== 工具方法 ==========

    /**
     * 检查是否正在观战中
     */
    fun isInSpectatorMode(): Boolean {
        return spectatorGame.value != null
    }

    /**
     * 获取观战游戏的棋盘
     */
    fun getBoard(): Board? {
        return spectatorGame.value?.board
    }

    /**
     * 获取观战游戏的下一手
     */
    fun getNextPlayer(): Stone? {
        return spectatorGame.value?.nextPlayer
    }

    /**
     * 检查游戏是否结束
     */
    fun isGameOver(): Boolean {
        return spectatorGame.value?.isGameOver ?: false
    }

    /**
     * 获取获胜者
     */
    fun getWinner(): Stone? {
        return spectatorGame.value?.winner
    }

    override fun onCleared() {
        super.onCleared()
        Log.d(TAG, "SpectatorViewModel cleared")
    }
}
