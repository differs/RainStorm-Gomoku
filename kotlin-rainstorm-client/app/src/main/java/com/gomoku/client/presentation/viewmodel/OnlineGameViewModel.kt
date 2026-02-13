package com.gomoku.client.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.data.dto.ClientMessage
import com.gomoku.client.data.preferences.PreferencesManager
import com.gomoku.client.data.repository.GameHistoryRepository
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
import timber.log.Timber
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
    private val _stateRepository: GameStateRepository,
    private val networkRepository: GameNetworkRepository,
    private val preferencesManager: PreferencesManager,
    private val historyRepository: GameHistoryRepository
) : ViewModel() {

    companion object {
        private const val TAG = "OnlineGameVM"
    }

    // Expose stateRepository for external access (e.g., MatchmakingScreen)
    val stateRepository: GameStateRepository get() = _stateRepository

    // ========== 从 StateRepository 暴露的状态 ==========

    val currentGame: StateFlow<GameRoom?> = _stateRepository.currentGame
    val gameStatus: StateFlow<GameStatus> = _stateRepository.gameStatus
    val matchmakingState: StateFlow<MatchmakingState> = _stateRepository.matchmakingState
    val player: StateFlow<Player?> = _stateRepository.player
    val connectionState: StateFlow<ConnectionState> = _stateRepository.connectionState
    val spectatorGame: StateFlow<SpectatorGameRoom?> = _stateRepository.spectatorGame
    val turnTimeRemaining: StateFlow<Long?> = _stateRepository.turnTimeRemaining
    val turnTimeLimit: StateFlow<Int> = _stateRepository.turnTimeLimit
    val isMyTurnTimer: StateFlow<Boolean> = _stateRepository.isMyTurnTimer

    // 对手信息 - 响应式更新
    val opponentInfo: StateFlow<OpponentInfo?> = currentGame.map { game ->
        game?.let {
            val countryCode = it.opponentCountry ?: "XX"
            Log.d(TAG, "opponentInfo: nickname=${it.opponentNickname}, id=${it.opponentId}")
            OpponentInfo(
                id = it.opponentId,
                elo = it.opponentElo,
                nickname = it.opponentNickname,
                rankName = it.opponentRankName,
                country = it.opponentCountry,
                countryCode = countryCode
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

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

    // 检测是否有未完成的游戏
    val hasActiveGame: Boolean
        get() = currentGame.value != null && 
                gameStatus.value == GameStatus.IN_PROGRESS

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
                    is OnlineGameEvent -> {
                        // 保存联网游戏历史
                        if (event is OnlineGameEvent.GameOverWithHistory) {
                            viewModelScope.launch {
                                historyRepository.addGameResult(
                                    gameRoom = event.gameRoom,
                                    outcome = event.outcome,
                                    eloChange = event.eloChange,
                                    gameMode = GameMode.ONLINE
                                )
                            }
                        }
                        _onlineGameEvents.emit(event)
                    }
                    is UiEvent -> _uiEvents.emit(event)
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
     * 请求广告奖励
     */
    fun requestAdBonus() {
        viewModelScope.launch {
            val result = ensureConnected()
            if (result.isSuccess) {
                networkRepository.requestAdBonus()
            }
        }
    }

    /**
     * 断开连接
     */
    fun disconnect() {
        stateRepository.clearGame()
        networkRepository.disconnect()
    }

    // ========== 匹配操作 ==========

    fun quickMatch(variant: GameVariant = GameVariant.FREESTYLE): Boolean {
        // 检查是否有未完成的游戏
        if (hasActiveGame) {
            Log.w(TAG, "Cannot start new match: game in progress")
            return false
        }
        
        Log.d(TAG, "quickMatch called with variant=$variant")
        clearGame() // 清理之前的游戏状态
        viewModelScope.launch {
            // 先确保已连接服务器
            Log.d(TAG, "Calling ensureConnected()...")
            val result = ensureConnected()
            Log.d(TAG, "ensureConnected() result: ${result.isSuccess}")
            if (result.isFailure) {
                Log.e(TAG, "Failed to connect: ${result.exceptionOrNull()?.message}")
                return@launch
            }
            Log.d(TAG, "Calling networkRepository.quickMatch()...")
            stateRepository.updateGameStatus(GameStatus.MATCHMAKING)
            networkRepository.quickMatch(variant)
        }
        return true
    }

    fun cancelMatch() {
        viewModelScope.launch {
            networkRepository.cancelMatch()
            stateRepository.updateGameStatus(GameStatus.IDLE)
        }
    }

    fun createRoom(variant: GameVariant = GameVariant.FREESTYLE): Boolean {
        // 检查是否有未完成的游戏
        if (hasActiveGame) {
            Log.w(TAG, "Cannot create room: game in progress")
            return false
        }
        clearGame()
        networkRepository.createRoom(variant)
        return true
    }

    fun joinRoom(roomId: String): Boolean {
        // 检查是否有未完成的游戏
        if (hasActiveGame) {
            Log.w(TAG, "Cannot join room: game in progress")
            return false
        }
        clearGame()
        networkRepository.joinRoom(roomId)
        return true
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
                // ========== 乐观更新：先在本地显示落子 ==========
                val optimisticBoard = game.board.placeStone(point, game.myColor)
                val optimisticMoveNumbers = game.moveNumbers.toMutableMap().apply {
                    put(point, game.moveNumber + 1)
                }
                val optimisticLastMoves = (game.lastMovesHistory + point).takeLast(2)
                // 轮次切换到对手
                val optimisticNextPlayer = game.opponentColor
                
                val optimisticGame = game.copy(
                    board = optimisticBoard,
                    moveNumber = game.moveNumber + 1,
                    lastMove = point,
                    nextPlayer = optimisticNextPlayer,
                    moveNumbers = optimisticMoveNumbers,
                    lastMovesHistory = optimisticLastMoves
                )
                _stateRepository.updateCurrentGame(optimisticGame)
                Timber.tag(TAG).d("🎳 makeMove: optimistic update applied, point=(${point.x}, ${point.y})")
                
                // 然后发送落子消息到服务器
                networkRepository.sendMove(point.x, point.y)
                Timber.tag(TAG).d("🎳 makeMove: sent move to server")
                
            } catch (e: Exception) {
                // 如果发送失败，回滚本地状态
                _stateRepository.updateCurrentGame(game)
                _uiEvents.emit(UiEvent.ShowError("Move failed: ${e.message}"))
            }
        }
    }

    fun resign() {
        val game = currentGame.value ?: return

        viewModelScope.launch {
            try {
                networkRepository.resign()
                _onlineGameEvents.emit(OnlineGameEvent.GameResigned)
            } catch (e: Exception) {
                _uiEvents.emit(UiEvent.ShowError("Resign failed: ${e.message}"))
            }
        }
    }

    // ========== Pending Games ==========

    fun listPendingGames() {
        Timber.tag(TAG).d("listPendingGames: Sending ListPendingGames message")
        networkRepository.listPendingGames()
    }

    fun reconnect(gameId: String) {
        Timber.tag(TAG).d("reconnect: gameId=$gameId")
        networkRepository.reconnect(gameId)
        // Navigate to game screen - caller should handle navigation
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
        _stateRepository.clearGame()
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

        // Use opponentCountry as countryCode; fallback to "XX" for LAN users
        val countryCode = game.opponentCountry ?: "XX"

        Log.d(TAG, "getOpponentInfo: myColor=${game.myColor}, opponentId=${game.opponentId}, opponentNickname=${game.opponentNickname}, opponentElo=${game.opponentElo}")

        return OpponentInfo(
            id = game.opponentId,
            elo = game.opponentElo,
            nickname = game.opponentNickname,
            rankName = game.opponentRankName,
            country = game.opponentCountry,
            countryCode = countryCode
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
        // 只清除游戏状态，不关闭 Singleton Repository
        // 关闭 Repository 会导致：
        // 1. 协程被取消
        // 2. WebSocket 连接被断开
        // 3. 无法接收服务器消息
        stateRepository.clearGame()
        Log.d(TAG, "onCleared: game cleared, repositories kept alive")
    }
}
