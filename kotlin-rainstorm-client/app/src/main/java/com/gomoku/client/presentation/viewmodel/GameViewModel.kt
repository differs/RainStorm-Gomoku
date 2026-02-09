package com.gomoku.client.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.ai.GomokuAI
import com.gomoku.client.crypto.ConnectionManager
import com.gomoku.client.crypto.CryptoService
import com.gomoku.client.crypto.KeyPairResult
import com.gomoku.client.data.preferences.PreferencesManager
import com.gomoku.client.data.repository.GameHistoryRepository
import com.gomoku.client.data.repository.GameRepository
import com.gomoku.client.domain.model.*
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.domain.model.GameRoom
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.domain.usecase.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@HiltViewModel
class GameViewModel @Inject constructor(
    private val connectToServerUseCase: ConnectToServerUseCase,
    private val sendHandshakeUseCase: SendHandshakeUseCase,
    private val quickMatchUseCase: QuickMatchUseCase,
    private val cancelMatchUseCase: CancelMatchUseCase,
    private val makeMoveUseCase: MakeMoveUseCase,
    private val resignUseCase: ResignUseCase,
    private val getCurrentGameUseCase: GetCurrentGameUseCase,
    private val getGameStatusUseCase: GetGameStatusUseCase,
    private val getMatchmakingStateUseCase: GetMatchmakingStateUseCase,
    private val getPlayerUseCase: GetPlayerUseCase,
    private val getConnectionStateUseCase: GetConnectionStateUseCase,
    private val clearGameUseCase: ClearGameUseCase,
    private val repository: GameRepository,
    private val historyRepository: GameHistoryRepository,
    private val cryptoService: CryptoService,
    private val connectionManager: ConnectionManager,
    private val preferencesManager: PreferencesManager,
    private val ai: GomokuAI
) : ViewModel() {

    companion object {
        private const val TAG = "GameViewModel"
    }

    val currentGame: StateFlow<GameRoom?> = getCurrentGameUseCase()
    val gameStatus: StateFlow<GameStatus> = getGameStatusUseCase()
    val matchmakingState: StateFlow<MatchmakingState> = getMatchmakingStateUseCase()
    val player: StateFlow<Player?> = getPlayerUseCase()
    val connectionState: StateFlow<ConnectionState> = getConnectionStateUseCase()
    val gameHistory: StateFlow<List<GameHistoryItem>> = historyRepository.gameHistory

    // Turn timer state from repository
    val turnTimeRemaining: StateFlow<Long?> = repository.turnTimeRemaining
    val turnTimeLimit: StateFlow<Int> = repository.turnTimeLimit
    val isMyTurnTimer: StateFlow<Boolean> = repository.isMyTurnTimer

    private val _uiEvents = MutableSharedFlow<UiEvent>()
    val uiEvents: SharedFlow<UiEvent> = _uiEvents.asSharedFlow()

    private val _keyGenerationState = MutableStateFlow<KeyGenerationState>(KeyGenerationState.Idle)
    val keyGenerationState: StateFlow<KeyGenerationState> = _keyGenerationState.asStateFlow()

    private val _hasKeyPair = MutableStateFlow(false)
    val hasKeyPair: StateFlow<Boolean> = _hasKeyPair.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    val currentServerUrl: StateFlow<String> = preferencesManager.serverUrl
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "ws://192.168.1.188:8765/ws")

    val appTheme: StateFlow<com.gomoku.client.presentation.ui.theme.AppTheme> = preferencesManager.appTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.gomoku.client.presentation.ui.theme.AppTheme.CLASSIC)

    val userNickname: StateFlow<String> = preferencesManager.userNickname
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    fun setAppTheme(theme: com.gomoku.client.presentation.ui.theme.AppTheme) {
        viewModelScope.launch {
            preferencesManager.setAppTheme(theme)
        }
    }

    fun getDefaultServerUrl(): String = "ws://192.168.1.188:8765/ws"

    fun connectToServer() {
        viewModelScope.launch {
            val url = currentServerUrl.value
            Log.d(TAG, "Connecting to: $url")
            connectToServerUseCase(url)
        }
    }

    fun enableNickname() {
        repository.enableNickname()
    }

    fun setNicknameWithSignature(nickname: String) {
        Log.d(TAG, "setNicknameWithSignature: nickname=$nickname")

        viewModelScope.launch {
            try {
                // Ensure connection and wait for handshake
                val result = connectionManager.ensureReady()
                if (result.isFailure) {
                    Log.e(TAG, "Connection failed: ${result.exceptionOrNull()?.message}")
                    _uiEvents.emit(UiEvent.ShowError("Connection failed: ${result.exceptionOrNull()?.message}"))
                    return@launch
                }

                val currentPlayerId = player.value?.id
                Log.d(TAG, "Ready, playerId=$currentPlayerId")

                if (currentPlayerId == null) {
                    _uiEvents.emit(UiEvent.ShowError("Player ID not available"))
                    return@launch
                }

                val signature = cryptoService.signMessage("nickname:$nickname")
                if (signature == null) {
                    _uiEvents.emit(UiEvent.ShowError("Failed to sign message"))
                    return@launch
                }

                Log.d(TAG, "Signature: ${signature.take(32)}...")
                repository.setNickname(nickname, signature)
            } catch (e: Exception) {
                Log.e(TAG, "Error: ${e.message}")
                _uiEvents.emit(UiEvent.ShowMessage("发生错误", isError = true))
            }
        }
    }

    private val _currentGameMode = MutableStateFlow(GameMode.ONLINE)
    val currentGameMode: StateFlow<GameMode> = _currentGameMode.asStateFlow()

    private val _localGameState = MutableStateFlow(LocalGameState())
    val localGameState: StateFlow<LocalGameState> = _localGameState.asStateFlow()

    private val _aiDifficulty = MutableStateFlow(com.gomoku.client.domain.model.AIDifficulty.MEDIUM)
    val aiDifficulty: StateFlow<com.gomoku.client.domain.model.AIDifficulty> = _aiDifficulty.asStateFlow()

    private val _isAITurn = MutableStateFlow(false)
    val isAITurn: StateFlow<Boolean> = _isAITurn.asStateFlow()

    val spectatorGame: StateFlow<SpectatorGameRoom?> = repository.spectatorGame

    init {
        checkExistingKey()
        observeConnectionEvents()
        observePendingGames()
        observeSpectatorEvents()
        observeUserNickname()
        observeGameEvents()  // 新增：监听游戏事件
    }

    /**
     * 监听游戏事件（游戏结束、历史记录保存等）
     */
    private fun observeGameEvents() {
        viewModelScope.launch {
            repository.uiEvents.collect { event ->
                when (event) {
                    is UiEvent.GameWon -> {
                        Log.d(TAG, "GameWon event received")
                    }
                    is UiEvent.GameLost -> {
                        Log.d(TAG, "GameLost event received")
                    }
                    is UiEvent.GameDraw -> {
                        Log.d(TAG, "GameDraw event received")
                    }
                    is UiEvent.GameOverWithHistory -> {
                        Log.d(TAG, "GameOverWithHistory: outcome=${event.outcome}, eloChange=${event.eloChange}")
                        // 保存到历史记录
                        saveGameToHistory(event.gameRoom, event.outcome, event.eloChange)
                        Log.d(TAG, "Game history saved successfully")
                    }
                    else -> {}
                }
            }
        }
    }

    fun setUserNickname(nickname: String) {
        viewModelScope.launch {
            preferencesManager.setUserNickname(nickname)
        }
    }

    private fun observeUserNickname() {
        viewModelScope.launch {
            repository.userNickname.collect { nickname ->
                if (nickname.isNotBlank()) {
                    preferencesManager.setUserNickname(nickname)
                }
            }
        }
    }

    private fun observePendingGames() {
        viewModelScope.launch {
            repository.uiEvents.collect { event ->
                if (event is UiEvent.ShowPendingGames) {
                    Log.d(TAG, "Pending games detected: ${event.games.size}")
                    _uiEvents.emit(event)
                }
            }
        }
    }

    private fun observeSpectatorEvents() {
        viewModelScope.launch {
            repository.uiEvents.collect { event ->
                if (event is UiEvent.EnterSpectatorMode) {
                    Log.d(TAG, "Entering spectator mode: ${event.gameRoom.id}")
                    _currentGameMode.value = GameMode.SPECTATOR
                    _uiEvents.emit(event)
                }
            }
        }
    }

    private fun observeConnectionEvents() {
        viewModelScope.launch {
            // Sync status with actual connection state on start
            if (connectionManager.isReady()) {
                Log.d(TAG, "observeConnectionEvents: already ready, syncing status")
                _connectionStatus.value = ConnectionStatus.READY
            }

            connectionManager.connectionEvents.collect { event ->
                Log.d(TAG, "Connection event: $event")
                when (event) {
                    is ConnectionManager.ConnectionEvent.Ready -> {
                        _connectionStatus.value = ConnectionStatus.READY
                        _uiEvents.emit(UiEvent.Connected)
                    }
                    is ConnectionManager.ConnectionEvent.Disconnected -> {
                        _connectionStatus.value = ConnectionStatus.DISCONNECTED
                    }
                    is ConnectionManager.ConnectionEvent.Error -> {
                        _connectionStatus.value = ConnectionStatus.DISCONNECTED
                        _uiEvents.emit(UiEvent.ShowError(event.message))
                    }
                }
            }
        }
    }

    private fun checkExistingKey() {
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

    fun setGameMode(mode: GameMode) {
        _currentGameMode.value = mode
        if (mode == GameMode.ONLINE) {
            clearLocalGame()
        }
    }

    fun setAIDifficulty(difficulty: com.gomoku.client.domain.model.AIDifficulty) {
        _aiDifficulty.value = difficulty
        _localGameState.value = _localGameState.value.copy(aiDifficulty = difficulty)
    }

    fun selectLocalPlayerColor(color: Stone) {
        android.util.Log.d("GAME", "========== selectLocalPlayerColor ==========")
        android.util.Log.d("GAME", "color=$color")
        android.util.Log.d("GAME", "before: selectedColor=${_localGameState.value.selectedColor}")
        _localGameState.value = _localGameState.value.copy(selectedColor = color)
        android.util.Log.d("GAME", "after: selectedColor=${_localGameState.value.selectedColor}")
    }

    fun setAIFirstMove() {
        android.util.Log.d("GAME", "========== setAIFirstMove ==========")
        android.util.Log.d("GAME", "selectedColor=${_localGameState.value.selectedColor}")
        android.util.Log.d("GAME", "currentPlayer=${_localGameState.value.currentPlayer}")
        android.util.Log.d("GAME", "moveHistorySize=${_localGameState.value.moveHistory.size}")

        _isAITurn.value = true
        viewModelScope.launch {
            android.util.Log.d("GAME", "AI thinking...")
            delay(300)

            val currentState = _localGameState.value
            android.util.Log.d("GAME", "AI state check: historySize=${currentState.moveHistory.size}")

            val playerColor = currentState.selectedColor ?: Stone.WHITE
            val aiColor = if (playerColor == Stone.BLACK) Stone.WHITE else Stone.BLACK
            val difficulty = _aiDifficulty.value

            android.util.Log.d("GAME", "AI placing: playerColor=$playerColor, aiColor=$aiColor, difficulty=$difficulty")

            var bestMove = ai.findBestMove(currentState.board, aiColor, difficulty)
            android.util.Log.d("GAME", "AI bestMove=$bestMove")

            // 如果最佳移动无效，尝试找到有效移动
            if (currentState.board.getStone(bestMove) != Stone.EMPTY) {
                android.util.Log.d("GAME", "Best move invalid, searching for valid move...")
                val size = currentState.board.size
                for (y in 0 until size) {
                    for (x in 0 until size) {
                        val testPoint = Point(x, y)
                        if (currentState.board.isValidMove(testPoint)) {
                            bestMove = testPoint
                            android.util.Log.d("GAME", "Found valid move: $bestMove")
                            break
                        }
                    }
                    if (currentState.board.isValidMove(bestMove)) break
                }
            }

            if (!currentState.board.isValidMove(bestMove)) {
                android.util.Log.d("GAME", "No valid move found, skipping")
                _isAITurn.value = false
                return@launch
            }

            val newState = currentState.placeStone(bestMove)
            _localGameState.value = newState
            _isAITurn.value = false

            android.util.Log.d("GAME", "AI DONE: newCurrentPlayer=${newState.currentPlayer}, historySize=${newState.moveHistory.size}")

            if (newState.isGameOver) {
                android.util.Log.d("GAME", "AI GAME OVER: ${newState.gameResult}")
                val result = when (newState.gameResult) {
                    LocalGameResult.BLACK_WIN -> UiEvent.GameWon
                    LocalGameResult.WHITE_WIN -> UiEvent.GameLost
                    LocalGameResult.DRAW -> UiEvent.GameDraw
                    null -> UiEvent.GameLost
                }
                _uiEvents.emit(result)
            }
        }
    }

    fun setLocalAIDifficulty(difficulty: AIDifficulty) {
        _aiDifficulty.value = difficulty
        _localGameState.value = _localGameState.value.copy(aiDifficulty = difficulty)
    }

    fun startLocalGame(mode: GameMode = GameMode.LOCAL_PVP, difficulty: com.gomoku.client.domain.model.AIDifficulty = com.gomoku.client.domain.model.AIDifficulty.MEDIUM) {
        android.util.Log.d("GAME", "========== startLocalGame ==========")
        android.util.Log.d("GAME", "mode=$mode, difficulty=$difficulty")

        _currentGameMode.value = mode
        _aiDifficulty.value = difficulty
        _localGameState.value = LocalGameState(aiDifficulty = difficulty)
        _isAITurn.value = false

        android.util.Log.d("GAME", "state: selectedColor=${_localGameState.value.selectedColor}")
        android.util.Log.d("GAME", "state: currentPlayer=${_localGameState.value.currentPlayer}")
        android.util.Log.d("GAME", "state: moveHistorySize=${_localGameState.value.moveHistory.size}")
    }

    fun makeLocalMove(point: Point) {
        android.util.Log.d("GAME", "========== makeLocalMove ==========")
        android.util.Log.d("GAME", "point=$point")
        android.util.Log.d("GAME", "gameMode=${_currentGameMode.value}")
        android.util.Log.d("GAME", "isGameOver=${_localGameState.value.isGameOver}")
        android.util.Log.d("GAME", "selectedColor=${_localGameState.value.selectedColor}")
        android.util.Log.d("GAME", "currentPlayer=${_localGameState.value.currentPlayer}")
        android.util.Log.d("GAME", "isAITurn=$_isAITurn")
        android.util.Log.d("GAME", "moveHistorySize=${_localGameState.value.moveHistory.size}")

        if (_currentGameMode.value == GameMode.ONLINE) {
            android.util.Log.d("GAME", "ONLINE mode - calling makeMove")
            makeMoveUseCase(point)
            return
        }

        if (_localGameState.value.isGameOver) {
            android.util.Log.d("GAME", "BLOCKED: game over")
            return
        }

        val currentState = _localGameState.value

        if (_currentGameMode.value == GameMode.LOCAL_AI) {
            val selectedColor = currentState.selectedColor
            if (selectedColor != null && currentState.currentPlayer != selectedColor) {
                android.util.Log.d("GAME", "BLOCKED: not player's turn (player=$selectedColor, current=${currentState.currentPlayer})")
                return
            }
            if (_isAITurn.value) {
                android.util.Log.d("GAME", "BLOCKED: AI's turn")
                return
            }
        }

        android.util.Log.d("GAME", "PLACING STONE at $point")
        val newState = currentState.placeStone(point)
        _localGameState.value = newState
        android.util.Log.d("GAME", "DONE: newCurrentPlayer=${newState.currentPlayer}, historySize=${newState.moveHistory.size}")

        if (newState.isGameOver) {
            android.util.Log.d("GAME", "GAME OVER: ${newState.gameResult}")
            val result = when (newState.gameResult) {
                LocalGameResult.BLACK_WIN -> UiEvent.GameWon
                LocalGameResult.WHITE_WIN -> UiEvent.GameLost
                LocalGameResult.DRAW -> UiEvent.GameDraw
                null -> UiEvent.GameLost
            }
            viewModelScope.launch {
                _uiEvents.emit(result)
            }
        } else if (_currentGameMode.value == GameMode.LOCAL_AI && !newState.isGameOver) {
            android.util.Log.d("GAME", "Triggering AI move")
            _isAITurn.value = true
            makeAIMove()
        }
    }

    private fun makeAIMove() {
        viewModelScope.launch {
            android.util.Log.d("GAME", "========== makeAIMove ==========")
            delay(300)

            val currentState = _localGameState.value
            android.util.Log.d("GAME", "state: historySize=${currentState.moveHistory.size}")

            val playerColor = currentState.selectedColor ?: Stone.BLACK
            val aiColor = if (playerColor == Stone.BLACK) Stone.WHITE else Stone.BLACK
            val difficulty = _aiDifficulty.value

            android.util.Log.d("GAME", "AI: player=$playerColor, ai=$aiColor, difficulty=$difficulty")

            var bestMove = ai.findBestMove(currentState.board, aiColor, difficulty)
            android.util.Log.d("GAME", "AI bestMove=$bestMove")

            // 如果最佳移动无效，尝试找到有效移动
            if (currentState.board.getStone(bestMove) != Stone.EMPTY) {
                android.util.Log.d("GAME", "Best move invalid, searching for valid move...")
                val size = currentState.board.size
                for (y in 0 until size) {
                    for (x in 0 until size) {
                        val testPoint = Point(x, y)
                        if (currentState.board.isValidMove(testPoint)) {
                            bestMove = testPoint
                            android.util.Log.d("GAME", "Found valid move: $bestMove")
                            break
                        }
                    }
                    if (currentState.board.isValidMove(bestMove)) break
                }
            }

            if (!currentState.board.isValidMove(bestMove)) {
                android.util.Log.d("GAME", "No valid move found, skipping")
                _isAITurn.value = false
                return@launch
            }

            val newState = currentState.placeStone(bestMove)
            _localGameState.value = newState
            _isAITurn.value = false

            android.util.Log.d("GAME", "AI DONE: newCurrentPlayer=${newState.currentPlayer}, historySize=${newState.moveHistory.size}")

            if (newState.isGameOver) {
                android.util.Log.d("GAME", "AI GAME OVER: ${newState.gameResult}")
                val result = when (newState.gameResult) {
                    LocalGameResult.BLACK_WIN -> UiEvent.GameWon
                    LocalGameResult.WHITE_WIN -> UiEvent.GameLost
                    LocalGameResult.DRAW -> UiEvent.GameDraw
                    null -> UiEvent.GameLost
                }
                _uiEvents.emit(result)
            }
        }
    }

    fun passTurnLocal() {
        if (_currentGameMode.value == GameMode.ONLINE) return
        if (_localGameState.value.isGameOver) return

        val newState = _localGameState.value.passTurn()
        _localGameState.value = newState

        if (_currentGameMode.value == GameMode.LOCAL_AI && !newState.isGameOver) {
            _isAITurn.value = true
            makeAIMove()
        }
    }

    fun clearLocalGame() {
        _localGameState.value = LocalGameState()
        _isAITurn.value = false
    }

    fun undoLocalMove() {
        android.util.Log.d("UNDO", "========== undoLocalMove ==========")
        val currentState = _localGameState.value
        val history = currentState.moveHistory
        android.util.Log.d("UNDO", "historySize=${history.size}, isGameOver=${currentState.isGameOver}")

        if (history.isEmpty() || currentState.isGameOver) {
            android.util.Log.d("UNDO", "BLOCKED: empty history or game over")
            return
        }

        val gameMode = _currentGameMode.value
        android.util.Log.d("UNDO", "gameMode=$gameMode")

        if (gameMode == GameMode.LOCAL_PVP) {
            if (history.isEmpty()) {
                android.util.Log.d("UNDO", "BLOCKED: PvP history empty")
                return
            }
            android.util.Log.d("UNDO", "PvP: undo last move")

            var newBoard = Board(size = 15)
            for (record in history.dropLast(1)) {
                newBoard = newBoard.placeStone(record.point, record.player)
            }

            val lastPlayer = if (history.isNotEmpty()) history.last().player else Stone.BLACK
            val nextPlayer = if (lastPlayer == Stone.BLACK) Stone.WHITE else Stone.BLACK

            _localGameState.value = LocalGameState(
                board = newBoard,
                currentPlayer = nextPlayer,
                moveHistory = history.dropLast(1),
                gameResult = null,
                isGameOver = false,
                selectedColor = currentState.selectedColor,
                aiDifficulty = currentState.aiDifficulty,
                bonusMode = currentState.bonusMode,
                bonusUsed = currentState.bonusUsed
            )
            android.util.Log.d("UNDO", "PvP undo done: currentPlayer=$nextPlayer, historySize=${_localGameState.value.moveHistory.size}")
        } else {
            if (history.size < 2) {
                android.util.Log.d("UNDO", "BLOCKED: PvE needs at least 2 moves to undo")
                return
            }
            android.util.Log.d("UNDO", "PvE: undo player + AI move (1 round)")
            android.util.Log.d("UNDO", "Before undo: selectedColor=${currentState.selectedColor}, currentPlayer=${currentState.currentPlayer}")

            var newBoard = Board(size = 15)
            for (record in history.dropLast(2)) {
                newBoard = newBoard.placeStone(record.point, record.player)
            }

            val playerColor = currentState.selectedColor ?: Stone.WHITE

            _localGameState.value = LocalGameState(
                board = newBoard,
                currentPlayer = playerColor,
                moveHistory = history.dropLast(2),
                gameResult = null,
                isGameOver = false,
                selectedColor = currentState.selectedColor,
                aiDifficulty = currentState.aiDifficulty,
                bonusMode = currentState.bonusMode,
                bonusUsed = currentState.bonusUsed
            )

            android.util.Log.d("UNDO", "After undo: selectedColor=${_localGameState.value.selectedColor}, currentPlayer=${_localGameState.value.currentPlayer}")

            _isAITurn.value = false
        }

        android.util.Log.d("UNDO", "After undo: currentPlayer=${_localGameState.value.currentPlayer}, historySize=${_localGameState.value.moveHistory.size}")
    }

    fun undoLocalMoveDouble() {
        val currentState = _localGameState.value
        val history = currentState.moveHistory
        if (history.size < 2 || currentState.isGameOver) return

        if (_currentGameMode.value == GameMode.LOCAL_AI && _isAITurn.value) return

        var newBoard = Board(size = 15)
        for (record in history.dropLast(2)) {
            newBoard = newBoard.placeStone(record.point, record.player)
        }

        val lastPlayer = if (history.size >= 2) history[history.size - 2].player else Stone.BLACK
        val nextPlayer = if (lastPlayer == Stone.BLACK) Stone.WHITE else Stone.BLACK

        _localGameState.value = LocalGameState(
            board = newBoard,
            currentPlayer = nextPlayer,
            moveHistory = history.dropLast(2),
            gameResult = null,
            isGameOver = false,
            selectedColor = currentState.selectedColor,
            aiDifficulty = currentState.aiDifficulty,
            bonusMode = currentState.bonusMode,
            bonusUsed = currentState.bonusUsed
        )

        if (_currentGameMode.value == GameMode.LOCAL_AI && !_isAITurn.value && nextPlayer == Stone.WHITE) {
            _isAITurn.value = true
            makeAIMove()
        } else if (_currentGameMode.value == GameMode.LOCAL_AI && _isAITurn.value) {
            _isAITurn.value = false
        }
    }

    fun enableBonusMode() {
        android.util.Log.d("GAME", "Bonus mode enabled!")
        _localGameState.value = _localGameState.value.copy(
            bonusMode = true,
            bonusUsed = true
        )
    }

    fun applyAdBonus() {
        repository.requestAdBonus()
    }

    fun clearGame() {
        clearGameUseCase()
        clearLocalGame()
    }

    /**
     * 保存游戏状态用于恢复（生命周期: 返回主页）
     */
    fun saveGameStateForRestore() {
        Log.d(TAG, "💾 [RESTORE] 保存游戏状态")
        repository.saveGameStateForRestore()
    }

    /**
     * 检查是否有可恢复的游戏状态
     */
    fun hasRestoreState(): Boolean = repository.hasRestoreState()

    /**
     * 获取可恢复的游戏房间ID
     */
    fun getRestorableRoomId(): String? = repository.getRestorableRoomId()

    /**
     * 清除恢复状态
     */
    fun clearRestoreState() {
        repository.clearRestoreState()
    }

    /**
     * 返回主页（保留恢复能力）
     * @return true 如果成功保存状态，可以恢复
     */
    fun exitToMenu(): Boolean {
        Log.d(TAG, "🚪 [EXIT] exitToMenu called")
        return repository.exitToMenu()
    }

    /**
     * 生命周期: 应用暂停
     */
    fun onAppPaused() {
        Log.d(TAG, "⏸️ [LIFECYCLE] 应用暂停，保存游戏状态")
        repository.saveGameStateForRestore()
        repository.onAppPaused()
    }

    /**
     * 生命周期: 应用恢复
     */
    fun onAppResumed() {
        Log.d(TAG, "▶️ [LIFECYCLE] 应用恢复")
        repository.onAppResumed()
    }

    /**
     * 生命周期: 应用被杀死前
     */
    fun onAppSavingState() {
        Log.d(TAG, "💾 [LIFECYCLE] 应用状态保存")
        repository.saveGameStateForRestore()
        repository.onAppSavingState()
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

    fun makeMove(point: Point) {
        makeMoveUseCase(point)
    }

    fun resign() {
        resignUseCase()
    }

    fun cancelMatch() {
        cancelMatchUseCase()
    }

    fun setGameStatus(status: com.gomoku.client.domain.model.GameStatus) {
        repository.updateGameStatus(status)
    }

    fun requestMatch(variant: com.gomoku.client.domain.model.GameVariant) {
        viewModelScope.launch {
            Log.d(TAG, "requestMatch: variant=$variant, connectionStatus=${_connectionStatus.value}, isReady=${connectionManager.isReady()}")

            // Check isReady directly to avoid race condition with Flow observer
            if (connectionManager.isReady()) {
                Log.d(TAG, "Already ready, sending match request")
                quickMatchUseCase(variant)
                return@launch
            }

            Log.d(TAG, "Ensuring ready before match request...")
            val result = connectionManager.ensureReady()
            result.fold(
                onSuccess = {
                    Log.d(TAG, "Ready, sending match request")
                    quickMatchUseCase(variant)
                },
                onFailure = { error ->
                    Log.e(TAG, "Connection failed: ${error.message}")
                    _uiEvents.emit(UiEvent.ShowError("Connection failed: ${error.message}"))
                }
            )
        }
    }

    fun generateNewKeyPair() {
        viewModelScope.launch {
            _keyGenerationState.value = KeyGenerationState.Generating
            val result = cryptoService.generateKeyPair()
            when (result) {
                is com.gomoku.client.crypto.KeyPairResult.Success -> {
                    _keyGenerationState.value = KeyGenerationState.Success(result.publicKey)
                    _hasKeyPair.value = true
                    _uiEvents.emit(UiEvent.KeyGenerated)
                }
                is com.gomoku.client.crypto.KeyPairResult.Error -> {
                    _keyGenerationState.value = KeyGenerationState.Error(result.message)
                }
            }
        }
    }

    fun exportPrivateKey(): String? = cryptoService.exportPrivateKey()

    fun exportPublicKey(): String? = cryptoService.exportPublicKey()

    fun importPrivateKey(base64Key: String): Boolean {
        val success = cryptoService.importPrivateKey(base64Key)
        if (success) {
            val publicKey = cryptoService.getPublicKey()
            _hasKeyPair.value = true
            _keyGenerationState.value = KeyGenerationState.Success(publicKey ?: "")
        }
        return success
    }

    fun deleteKeyPair() {
        cryptoService.deleteKeyPair()
        _hasKeyPair.value = false
        _keyGenerationState.value = KeyGenerationState.Idle
    }

    fun connect() {
        viewModelScope.launch {
            val url = currentServerUrl.value
            Log.d(TAG, "connect: url=$url, isReady=${connectionManager.isReady()}")
            val result = connectionManager.ensureReady()
            result.fold(
                onSuccess = {
                    Log.d(TAG, "connect: ready, updating connection status")
                    _connectionStatus.value = ConnectionStatus.READY
                    _uiEvents.emit(UiEvent.Connected)
                },
                onFailure = { error ->
                    Log.e(TAG, "connect: failed - ${error.message}")
                    _uiEvents.emit(UiEvent.ShowError("Connection failed: ${error.message}"))
                }
            )
        }
    }

    fun connectIfNeeded() {
        viewModelScope.launch {
            // Check isReady directly to avoid race condition
            if (connectionManager.isReady()) {
                Log.d(TAG, "connectIfNeeded: already ready")
                return@launch
            }

            Log.d(TAG, "connectIfNeeded: currentStatus=${_connectionStatus.value}, isReady=${connectionManager.isReady()}, ensuring ready...")
            val result = connectionManager.ensureReady()
            result.fold(
                onSuccess = {
                    Log.d(TAG, "connectIfNeeded: ready, updating connection status")
                    _connectionStatus.value = ConnectionStatus.READY
                    _uiEvents.emit(UiEvent.Connected)
                },
                onFailure = { error ->
                    Log.e(TAG, "connectIfNeeded: failed - ${error.message}")
                    _uiEvents.emit(UiEvent.ShowError("Connection failed: ${error.message}"))
                }
            )
        }
    }

    suspend fun ensureConnected(): Result<Unit> {
        return connectionManager.ensureReady()
    }

    fun refreshPlayerStats() {
        repository.requestPlayerStats()
    }

    fun listPendingGames() {
        repository.listPendingGames()
    }

    fun reconnectToGame(gameId: String) {
        repository.reconnect(gameId)
    }

    fun showPendingGamesDialog(games: List<com.gomoku.client.data.dto.PendingGameInfo>) {
        viewModelScope.launch {
            _uiEvents.emit(UiEvent.ShowPendingGames(games))
        }
    }

    fun exitSpectatorMode() {
        repository.exitSpectatorMode()
        _currentGameMode.value = GameMode.ONLINE
    }

    sealed class UiEvent {
        data class ShowError(val message: String) : UiEvent()
        data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent()
        data class ShowPendingGames(val games: List<com.gomoku.client.data.dto.PendingGameInfo>) : UiEvent()
        data class EnterSpectatorMode(val gameRoom: SpectatorGameRoom) : UiEvent()
        data object YourTurn : UiEvent()
        data object MoveMade : UiEvent()
        data object GameResigned : UiEvent()
        data object GameWon : UiEvent()
        data object GameLost : UiEvent()
        data object GameDraw : UiEvent()
        data object KeyGenerated : UiEvent()
        data object Connected : UiEvent()
        data object Reconnected : UiEvent()
        // 游戏结束事件，包含完整数据用于保存历史
        data class GameOverWithHistory(
            val gameRoom: GameRoom,
            val outcome: GameOutcome,
            val eloChange: Int?
        ) : UiEvent()
    }

    sealed class KeyGenerationState {
        data object Idle : KeyGenerationState()
        data object Generating : KeyGenerationState()
        data class Success(val publicKey: String) : KeyGenerationState()
        data class Error(val message: String) : KeyGenerationState()
    }

    fun saveGameToHistory(
        gameRoom: GameRoom,
        outcome: GameOutcome,
        eloChange: Int?
    ) {
        viewModelScope.launch {
            historyRepository.addGameResult(gameRoom, outcome, eloChange, _currentGameMode.value)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
        }
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch {
            historyRepository.deleteItem(id)
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.close()
        Log.d(TAG, "GameViewModel onCleared: repository closed")
    }
}

data class OpponentInfo(
    val id: String,
    val elo: Int,
    val rankName: String,
    val country: String?,
    val countryCode: String?
)
