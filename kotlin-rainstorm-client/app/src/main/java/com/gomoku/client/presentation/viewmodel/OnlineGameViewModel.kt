package com.gomoku.client.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.data.preferences.PreferencesManager
import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.data.repository.GameStateRepository
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.model.GameUiState
import com.gomoku.client.presentation.ui.theme.AppTheme
import com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent
import com.gomoku.client.presentation.viewmodel.events.OpponentInfo
import com.gomoku.client.presentation.viewmodel.events.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

/**
 * 在线游戏 ViewModel
 *
 * 职责：
 * - 协调 GameStateRepository 和 GameNetworkRepository
 * - 暴露 UI 所需的状态
 * - 处理 UI 事件和用户交互
 *
 * 不负责：
 * - 网络通信（委托给 GameNetworkRepository）
 * - 游戏状态管理（委托给 GameStateRepository）
 */
@HiltViewModel
class OnlineGameViewModel @Inject constructor(
    private val stateRepository: GameStateRepository,
    private val networkRepository: GameNetworkRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    companion object {
        private const val TAG = "OnlineGameVM"
    }

    // ========== 从 StateRepository 暴露的状态 ==========

    val currentGame: StateFlow<GameRoom?> = stateRepository.currentGame
    val gameStatus: StateFlow<GameStatus> = stateRepository.gameStatus
    val matchmakingState: StateFlow<MatchmakingState> = stateRepository.matchmakingState
    val player: StateFlow<Player?> = stateRepository.player
    val connectionState: StateFlow<ConnectionState> = stateRepository.connectionState
    val spectatorGame: StateFlow<SpectatorGameRoom?> = stateRepository.spectatorGame
    val turnTimeRemaining: StateFlow<Long?> = stateRepository.turnTimeRemaining
    val turnTimeLimit: StateFlow<Int> = stateRepository.turnTimeLimit
    val isMyTurnTimer: StateFlow<Boolean> = stateRepository.isMyTurnTimer

    // ========== 用户信息 ==========

    val userNickname: StateFlow<String> = preferencesManager.userNickname
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    // ========== 主题状态 ==========

    val appTheme: StateFlow<AppTheme> = preferencesManager.appTheme
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppTheme.CLASSIC
        )

    // ========== UI 状态 ==========

    private val _gameUiState = MutableStateFlow(GameUiState.initial())
    val gameUiState: StateFlow<GameUiState> = _gameUiState.asStateFlow()

    // ========== UI 事件 ==========

    private val _onlineGameEvents = MutableSharedFlow<OnlineGameEvent>()
    val onlineGameEvents: SharedFlow<OnlineGameEvent> = _onlineGameEvents.asSharedFlow()

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    init {
        observeRepositoryEvents()
    }

    private fun observeRepositoryEvents() {
        viewModelScope.launch {
            stateRepository.uiEvents.collect { event ->
                when (event) {
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.EnterSpectatorMode -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.HandshakeComplete -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.YourTurn -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.MoveMade -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.GameResigned -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.GameWon -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.GameLost -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.GameDraw -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.Reconnected -> {
                        _onlineGameEvents.emit(event)
                    }
                    is com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.GameOverWithHistory -> {
                        _onlineGameEvents.emit(event)
                    }
                    else -> {}
                }
            }
        }
    }

    // ========== 连接操作 ==========

    /**
     * 确保已连接服务器
     */
    suspend fun ensureConnected(): Result<Unit> {
        return try {
            networkRepository.ensureConnected()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 刷新玩家统计信息
     */
    fun refreshPlayerStats() {
        networkRepository.requestPlayerStats()
    }

    /**
     * 断开连接
     */
    fun disconnect() {
        stateRepository.clearGame()
        networkRepository.disconnect()
    }

    // ========== 匹配操作 ==========

    fun quickMatch(variant: GameVariant = GameVariant.FREESTYLE) {
        viewModelScope.launch {
            stateRepository.updateGameStatus(GameStatus.MATCHMAKING)
            networkRepository.quickMatch(variant)
        }
    }

    fun cancelMatch() {
        viewModelScope.launch {
            networkRepository.cancelMatch()
            stateRepository.updateGameStatus(GameStatus.IDLE)
        }
    }

    fun createRoom(variant: GameVariant = GameVariant.FREESTYLE) {
        networkRepository.createRoom(variant)
    }

    fun joinRoom(roomId: String) {
        networkRepository.joinRoom(roomId)
    }

    // ========== 游戏操作 ==========

    fun makeMove(point: Point) {
        val game = currentGame.value ?: return

        if (!game.isMyTurn) {
            viewModelScope.launch {
                _uiEvents.emit(UiEvent.ShowError("Not your turn"))
            }
            return
        }

        if (getStoneAt(point) != Stone.EMPTY) {
            viewModelScope.launch {
                _uiEvents.emit(UiEvent.ShowError("Position already occupied"))
            }
            return
        }

        viewModelScope.launch {
            try {
                networkRepository.sendMove(game.id, point.x, point.y)

                // 乐观更新 UI
                val newMoveNumber = game.moveNumber + 1
                _gameUiState.value = _gameUiState.value.withNewMove(point, newMoveNumber)
                _onlineGameEvents.emit(OnlineGameEvent.MoveMade)
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowError("Move failed: ${e.message}"))
            }
        }
    }

    fun resign() {
        val game = currentGame.value ?: return

        viewModelScope.launch {
            try {
                networkRepository.resign(game.id)
                _onlineGameEvents.emit(OnlineGameEvent.GameResigned)
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowError("Resign failed: ${e.message}"))
            }
        }
    }

    // ========== UI 状态操作 ==========

    fun updateUiState(update: (GameUiState) -> GameUiState) {
        _gameUiState.value = update(_gameUiState.value)
    }

    fun setPreviewPoint(point: Point?) {
        _gameUiState.value = _gameUiState.value.withPreview(point)
    }

    // ========== 游戏清理 ==========

    fun clearGame() {
        stateRepository.clearGame()
        _gameUiState.value = GameUiState.initial()
    }

    // ========== 工具方法 ==========

    fun isMyTurn(): Boolean {
        return currentGame.value?.isMyTurn ?: false
    }

    fun getGameMode(): GameMode {
        return GameMode.ONLINE
    }

    fun getOpponentInfo(): OpponentInfo? {
        val game = currentGame.value ?: return null

        return OpponentInfo(
            id = game.opponentId,
            elo = game.opponentElo,
            rankName = game.opponentRankName,
            country = game.opponentCountry,
            countryCode = game.opponentCountryCode
        )
    }

    private fun getStoneAt(point: Point): Stone {
        val board = currentGame.value?.board ?: return Stone.EMPTY
        return if (point.x in 0 until board.size && point.y in 0 until board.size) {
            board.cells.getOrNull(point.y)?.getOrNull(point.x) ?: Stone.EMPTY
        } else {
            Stone.EMPTY
        }
    }

    /**
     * 退出到菜单
     */
    fun exitToMenu() {
        stateRepository.clearGame()
    }

    /**
     * 清除本地游戏
     */
    fun clearLocalGame() {
        // 本地游戏由 LocalGameViewModel 处理
    }

    /**
     * 清除所有游戏
     */
    fun clearAllGames() {
        stateRepository.clearGame()
    }

    override fun onCleared() {
        super.onCleared()
        networkRepository.close()
        stateRepository.close()
        Log.d(TAG, "OnlineGameViewModel cleared")
    }
}
