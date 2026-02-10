package com.gomoku.client.data.repository

import android.util.Log
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.viewmodel.events.GameEvent
import com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "GameStateRepository"

/**
 * 游戏状态仓库
 *
 * 单一职责：管理游戏状态，不包含任何网络操作。
 */
@Singleton
class GameStateRepository @Inject constructor(
    private val historyRepository: GameHistoryRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val stateUpdateMutex = Mutex()

    // ========== UI 事件流 ==========

    private val _uiEvents = MutableSharedFlow<GameEvent>(extraBufferCapacity = 4)
    val uiEvents: SharedFlow<GameEvent> = _uiEvents.asSharedFlow()

    // ========== 核心状态流 ==========

    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    private val _currentGame = MutableStateFlow<GameRoom?>(null)
    val currentGame: StateFlow<GameRoom?> = _currentGame.asStateFlow()

    private val _spectatorGame = MutableStateFlow<SpectatorGameRoom?>(null)
    val spectatorGame: StateFlow<SpectatorGameRoom?> = _spectatorGame.asStateFlow()

    private val _gameStatus = MutableStateFlow(GameStatus.IDLE)
    val gameStatus: StateFlow<GameStatus> = _gameStatus.asStateFlow()

    private val _matchmakingState = MutableStateFlow(MatchmakingState())
    val matchmakingState: StateFlow<MatchmakingState> = _matchmakingState.asStateFlow()

    private val _connectionState = MutableStateFlow(ConnectionState())
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _turnTimeRemaining = MutableStateFlow<Long?>(null)
    val turnTimeRemaining: StateFlow<Long?> = _turnTimeRemaining.asStateFlow()

    private val _turnTimeLimit = MutableStateFlow(60)
    val turnTimeLimit: StateFlow<Int> = _turnTimeLimit.asStateFlow()

    private val _isMyTurnTimer = MutableStateFlow(false)
    val isMyTurnTimer: StateFlow<Boolean> = _isMyTurnTimer.asStateFlow()

    private val _userNickname = MutableStateFlow("")
    val userNickname: StateFlow<String> = _userNickname.asStateFlow()

    private val timerJob = AtomicReference<Job?>(null)

    // ========== 生命周期管理 ==========

    fun close() {
        stopTurnTimer()
        scope.cancel()
        Log.d(TAG, "GameStateRepository closed")
    }

    // ========== 状态更新方法 ==========

    fun clearGame() {
        stopTurnTimer()
        _currentGame.value = null
        _spectatorGame.value = null
        _gameStatus.value = GameStatus.IDLE
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.IDLE)
    }

    fun updateGameStatus(status: GameStatus) {
        _gameStatus.value = status
    }

    fun updatePlayer(player: Player?) {
        _player.value = player
    }

    fun updateUserNickname(nickname: String) {
        _userNickname.value = nickname
    }

    fun updateCurrentGame(game: GameRoom?) {
        _currentGame.value = game
    }

    fun updateSpectatorGame(game: SpectatorGameRoom?) {
        _spectatorGame.value = game
    }

    fun updateConnectionState(state: ConnectionState) {
        _connectionState.value = state
    }

    fun updateMatchmakingState(state: MatchmakingState) {
        _matchmakingState.value = state
    }

    fun getPlayerId(): String? = _player.value?.id

    // ========== 事件发送 ==========

    fun emitEvent(event: GameEvent) {
        scope.launch {
            _uiEvents.emit(event)
        }
    }

    // ========== 游戏操作处理 ==========

    fun processGameStart(
        roomId: String,
        board: Board,
        myColor: Stone,
        nextPlayer: Stone,
        opponentId: String,
        opponentElo: Int,
        opponentRankName: String,
        opponentCountry: String?,
        variant: GameVariant
    ) {
        val current = _currentGame.value

        if (current != null) {
            _currentGame.value = current.copy(
                board = board,
                myColor = myColor,
                nextPlayer = nextPlayer
            )
        } else {
            val gameRoom = GameRoom(
                id = roomId,
                playerBlack = if (myColor == Stone.BLACK) "me" else opponentId,
                playerWhite = if (myColor == Stone.WHITE) "me" else opponentId,
                board = board,
                nextPlayer = nextPlayer,
                moveNumber = 0,
                lastMove = null,
                rules = GameRules(boardSize = board.size, variant = variant),
                myColor = myColor,
                opponentId = opponentId,
                opponentElo = opponentElo,
                opponentRankName = opponentRankName,
                opponentCountry = opponentCountry,
                moveNumbers = emptyMap(),
                lastMovesHistory = emptyList(),
                winningLine = null
            )
            _currentGame.value = gameRoom
            _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)
        }

        _gameStatus.value = GameStatus.IN_PROGRESS

        if (nextPlayer == myColor) {
            startTurnTimer(60000L, 60, isMyTurn = true)
        } else {
            startTurnTimer(60000L, 60, isMyTurn = false)
        }
    }

    fun processOpponentMoved(
        board: Board,
        x: Int,
        y: Int,
        moveNumber: Int,
        nextTurn: Stone,
        moveTime: Int?,
        winner: String?
    ) {
        scope.launch {
            stateUpdateMutex.withLock {
                val current = _currentGame.value ?: return@withLock
                val lastMovePoint = Point(x, y)
                val newHistory = (current.lastMovesHistory + lastMovePoint).takeLast(2)
                val newMoveNumbers = current.moveNumbers + (lastMovePoint to moveNumber)

                val winningLine = when (winner) {
                    "black" -> findWinningLine(board, Stone.BLACK)
                    "white" -> findWinningLine(board, Stone.WHITE)
                    else -> null
                }

                _currentGame.value = current.copy(
                    board = board,
                    nextPlayer = nextTurn,
                    moveNumber = moveNumber,
                    lastMove = lastMovePoint,
                    moveNumbers = newMoveNumbers,
                    lastMovesHistory = newHistory,
                    outcome = null,
                    winningLine = winningLine
                )

                winner?.let { w ->
                    val gameOutcome = when {
                        w == "black" && current.myColor == Stone.BLACK -> GameOutcome.WIN
                        w == "black" && current.myColor == Stone.WHITE -> GameOutcome.LOSE
                        w == "white" && current.myColor == Stone.WHITE -> GameOutcome.WIN
                        w == "white" && current.myColor == Stone.BLACK -> GameOutcome.LOSE
                        w == "draw" -> GameOutcome.DRAW
                        else -> null
                    }

                    if (gameOutcome != null) {
                        _currentGame.value = _currentGame.value?.copy(outcome = gameOutcome)
                        _gameStatus.value = GameStatus.GAME_OVER
                        stopTurnTimer()
                    }
                }
            }

            emitEvent(OnlineGameEvent.YourTurn)
        }
    }

    fun processGameOver(
        winner: String?,
        finalBoard: Board,
        baseChange: Int,
        bonusChange: Int,
        eloBefore: Int,
        eloAfter: Int,
        winningLine: List<Point>?
    ) {
        stopTurnTimer()

        val currentGame = _currentGame.value ?: return
        if (currentGame.outcome != null) {
            return
        }

        val myPlayerId = getPlayerId() ?: ""
        val opponentPlayerId = currentGame.opponentId ?: ""
        val myColor = currentGame.myColor

        val playerOutcome = when {
            myPlayerId.isNotEmpty() && winner == myPlayerId -> GameOutcome.WIN
            opponentPlayerId.isNotEmpty() && winner == opponentPlayerId -> GameOutcome.LOSE
            winner == "draw" -> GameOutcome.DRAW
            else -> GameOutcome.LOSE
        }

        val totalChange = baseChange + bonusChange
        val updatedGame = currentGame.copy(
            board = finalBoard,
            outcome = playerOutcome,
            finalEloChanges = Pair(eloBefore, eloAfter),
            eloChange = totalChange,
            adBonusUsed = bonusChange > 0,
            adBonus = bonusChange,
            winningLine = winningLine
        )

        _currentGame.value = updatedGame
        val currentPlayer = _player.value
        if (currentPlayer != null) {
            _player.value = currentPlayer.copy(elo = eloAfter)
        }
        _gameStatus.value = GameStatus.GAME_OVER

        emitEvent(OnlineGameEvent.GameOverWithHistory(
            gameRoom = updatedGame,
            outcome = playerOutcome,
            eloChange = totalChange
        ))

        when (playerOutcome) {
            GameOutcome.WIN -> emitEvent(OnlineGameEvent.GameWon)
            GameOutcome.LOSE -> emitEvent(OnlineGameEvent.GameLost)
            GameOutcome.DRAW -> emitEvent(OnlineGameEvent.GameDraw)
            else -> {}
        }
    }

    fun processYourTurn(
        moveNumber: Int,
        yourColor: String,
        remainingTime: Long?,
        timeLimit: Int?
    ) {
        scope.launch {
            stateUpdateMutex.withLock {
                val current = _currentGame.value ?: return@withLock
                _currentGame.value = current.copy(
                    nextPlayer = Stone.fromString(yourColor),
                    moveNumber = moveNumber
                )
            }

            emitEvent(OnlineGameEvent.YourTurn)

            if (remainingTime != null && timeLimit != null) {
                startTurnTimer(remainingTime * 1000L, timeLimit, isMyTurn = true)
            }
        }
    }

    // ========== 计时器管理 ==========

    private fun startTurnTimer(durationMs: Long, limitSeconds: Int, isMyTurn: Boolean) {
        stopTurnTimer()
        _isMyTurnTimer.value = isMyTurn
        _turnTimeRemaining.value = durationMs
        _turnTimeLimit.value = limitSeconds

        val job = scope.launch {
            var remaining = durationMs
            while (remaining > 0 && isActive) {
                delay(1000)
                remaining -= 1000
                _turnTimeRemaining.value = remaining
            }
        }
        timerJob.set(job)
    }

    private fun stopTurnTimer() {
        timerJob.get()?.cancel()
        timerJob.set(null)
        _turnTimeRemaining.value = null
        _isMyTurnTimer.value = false
    }

    // ========== 辅助方法 ==========

    private fun findWinningLine(board: Board, winnerColor: Stone): List<Point>? {
        val size = board.size
        val cells = board.cells

        val directions = listOf(
            Pair(1, 0),
            Pair(0, 1),
            Pair(1, 1),
            Pair(1, -1)
        )

        for (y in 0 until size) {
            for (x in 0 until size) {
                if (cells[y][x] != winnerColor) continue

                for ((dx, dy) in directions) {
                    val points = mutableListOf(Point(x, y))
                    var count = 1

                    var cx = x + dx
                    var cy = y + dy
                    while (cx in 0 until size && cy in 0 until size && cells[cy][cx] == winnerColor) {
                        points.add(Point(cx, cy))
                        count++
                        cx += dx
                        cy += dy
                    }

                    cx = x - dx
                    cy = y - dy
                    while (cx in 0 until size && cy in 0 until size && cells[cy][cx] == winnerColor) {
                        points.add(0, Point(cx, cy))
                        count++
                        cx -= dx
                        cy -= dy
                    }

                    if (count >= 5) {
                        return points
                    }
                }
            }
        }
        return null
    }
}
