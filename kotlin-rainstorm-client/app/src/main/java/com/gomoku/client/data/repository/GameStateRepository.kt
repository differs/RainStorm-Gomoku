package com.gomoku.client.data.repository

import android.content.Context
import android.util.Log
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.viewmodel.events.GameEvent
import com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "State"

@Singleton
class GameStateRepository @Inject constructor(
    @ApplicationContext private val context: Context,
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

    /**
     * 应用暂停时保存状态
     */
    fun onAppPaused() {
        if (_gameStatus.value == GameStatus.IN_PROGRESS) {
            saveTimerStateForReconnect()
            Log.d(TAG, "⏸️ [LIFECYCLE] Game paused, timer state saved")
        }
    }

    /**
     * 应用恢复时检查状态
     */
    fun onAppResumed() {
        if (_gameStatus.value == GameStatus.IN_PROGRESS) {
            restoreTimerStateForReconnect()
            Log.d(TAG, "▶️ [LIFECYCLE] Game resumed, timer state restored")

            // 检查是否需要重连
            if (_currentGame.value == null) {
                Log.w(TAG, "⚠️ [LIFECYCLE] Game in progress but currentGame is null, may need re-sync")
            }
        }
    }

    /**
     * 应用被杀死前保存状态
     */
    fun onAppSavingState() {
        Log.d(TAG, "💾 [LIFECYCLE] 保存应用状态")
        if (_gameStatus.value == GameStatus.IN_PROGRESS) {
            saveTimerStateForReconnect()
            saveGameStateForRestore()
        }
        stopTurnTimer()
    }

    // ========== 状态更新方法 ==========

    fun clearGame() {
        Timber.tag(TAG).d("🗑️ clearGame")
        stopTurnTimer()
        _currentGame.value = null
        _spectatorGame.value = null
        _gameStatus.value = GameStatus.IDLE
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.IDLE)
    }

    fun updateGameStatus(status: GameStatus) {
        Timber.tag(TAG).d("📍 updateGameStatus: $status")
        _gameStatus.value = status
    }

    fun updatePlayer(player: Player?) {
        Timber.tag(TAG).d("👤 updatePlayer: ${player?.id}")
        _player.value = player
    }

    fun updateUserNickname(nickname: String) {
        Timber.tag(TAG).d("📝 updateUserNickname: $nickname")
        _userNickname.value = nickname
    }

    fun updateCurrentGame(game: GameRoom?) {
        Timber.tag(TAG).d("🎮 updateCurrentGame: ${game?.id}")
        _currentGame.value = game
    }

    fun updateSpectatorGame(game: SpectatorGameRoom?) {
        Timber.tag(TAG).d("👁️ updateSpectatorGame: ${game?.id}")
        _spectatorGame.value = game
    }

    fun updateConnectionState(state: ConnectionState) {
        Timber.tag(TAG).d("📡 updateConnectionState: ${state.status}")
        _connectionState.value = state
    }

    fun updateMatchmakingState(state: MatchmakingState) {
        Timber.tag(TAG).d("🔍 updateMatchmakingState: ${state.status}")
        _matchmakingState.value = state
    }

    fun getPlayerId(): String? = _player.value?.id

    // ========== 事件发送 ==========

    fun emitEvent(event: GameEvent) {
        scope.launch {
            Timber.tag(TAG).d("📣 emitEvent: ${event::class.simpleName}")
            _uiEvents.emit(event)
        }
    }

    // ========== 游戏操作处理 ==========

    /**
     * 本地落子乐观更新（用于在线游戏）
     * 在发送网络消息前立即更新本地状态
     */
    fun optimisticMove(point: Point) {
        _currentGame.value?.let { current ->
            val newMoveNumber = current.moveNumber + 1
            val newBoard = current.board.placeStone(point, current.myColor)
            _currentGame.value = current.copy(
                board = newBoard,
                nextPlayer = current.opponentColor,
                moveNumber = newMoveNumber,
                lastMove = point,
                moveNumbers = current.moveNumbers + (point to newMoveNumber),
                lastMovesHistory = (current.lastMovesHistory + point).takeLast(2)
            )
        }
    }

    fun processGameStart(
        roomId: String,
        board: Board,
        myColor: Stone,
        nextPlayer: Stone,
        opponentId: String,
        opponentElo: Int,
        opponentNickname: String?,
        opponentRankName: String,
        opponentCountry: String?,
        variant: GameVariant,
        moveNumbers: Map<Point, Int> = emptyMap()
    ) {
        Timber.tag(TAG).d("🎮 processGameStart: roomId=$roomId, myColor=$myColor, nextPlayer=$nextPlayer, opponentId=$opponentId, opponentNickname=$opponentNickname")

        val current = _currentGame.value

        if (current != null) {
            Timber.tag(TAG).d("🔄 Updating existing game")
            // 根据 moveNumbers 计算最后两步棋
            val lastTwoMoves = moveNumbers.entries
                .sortedByDescending { it.value }
                .take(2)
                .map { it.key }
                .reversed()
            _currentGame.value = current.copy(
                board = board,
                myColor = myColor,
                nextPlayer = nextPlayer,
                opponentId = opponentId,
                opponentElo = opponentElo,
                opponentNickname = opponentNickname,
                opponentRankName = opponentRankName,
                opponentCountry = opponentCountry,
                moveNumbers = moveNumbers,
                lastMovesHistory = lastTwoMoves
            )
        } else {
            // 根据 moveNumbers 计算最后两步棋
            val lastTwoMoves = moveNumbers.entries
                .sortedByDescending { it.value }
                .take(2)
                .map { it.key }
                .reversed()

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
                opponentNickname = opponentNickname,
                opponentRankName = opponentRankName,
                opponentCountry = opponentCountry,
                moveNumbers = moveNumbers,
                lastMovesHistory = lastTwoMoves,
                winningLine = null
            )
            _currentGame.value = gameRoom
            _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)
            Timber.tag(TAG).d("✅ New game created: $roomId with ${moveNumbers.size} moveNumbers")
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
        Timber.tag(TAG).d("📥 processOpponentMoved: x=$x, y=$y, num=$moveNumber")
        scope.launch {
            stateUpdateMutex.withLock {
                val current = _currentGame.value
                if (current == null) {
                    Timber.tag(TAG).w("⚠️ processOpponentMoved: NO GAME!")
                    return@withLock
                }

                if (moveNumber <= current.moveNumber) {
                    Timber.tag(TAG).d("🔁 processOpponentMoved: SKIP stale, incoming=$moveNumber <= current=${current.moveNumber}")
                    return@withLock
                }

                Timber.tag(TAG).d("✅ processOpponentMoved: ACCEPT moveNumber=$moveNumber")
                val lastMovePoint = Point(x, y)
                val newHistory = (current.lastMovesHistory + lastMovePoint).takeLast(2)
                val newMoveNumbers = current.moveNumbers + (lastMovePoint to moveNumber)

                val winningLine = when (winner) {
                    "black" -> findWinningLine(board, Stone.BLACK)
                    "white" -> findWinningLine(board, Stone.WHITE)
                    else -> null
                }

                val updatedGame = current.copy(
                    board = board,
                    nextPlayer = nextTurn,
                    moveNumber = moveNumber,
                    lastMove = lastMovePoint,
                    moveNumbers = newMoveNumbers,
                    lastMovesHistory = newHistory,
                    outcome = null,
                    winningLine = winningLine
                )
                _currentGame.value = updatedGame
                val pieceCount = updatedGame.board.cells.flatten().count { it != Stone.EMPTY }
                Timber.tag(TAG).d("✅ processOpponentMoved: DONE, pieces=$pieceCount")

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
                        Timber.tag(TAG).d("🏁 Game over: $gameOutcome")
                    }
                }
            }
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
        Timber.tag(TAG).d("🏁 processGameOver: winner=$winner, eloChange=$baseChange, eloBefore=$eloBefore, eloAfter=$eloAfter")
        stopTurnTimer()

        val currentGame = _currentGame.value ?: return

        // 如果已经处理过，检查是否需要更新 ELO 数据
        if (currentGame.outcome != null) {
            // 如果之前的 baseChange 是 0，但新数据有有效的 ELO 变化，则更新
            val previousBaseChange = currentGame.eloChange ?: 0
            if (previousBaseChange == 0 && baseChange != 0) {
                Timber.tag(TAG).d("🔄 Updating game over with valid ELO data: baseChange=$baseChange")
                val totalChange = baseChange + bonusChange
                val updatedGame = currentGame.copy(
                    board = finalBoard,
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
                // 重新发送事件
                emitEvent(OnlineGameEvent.GameOverWithHistory(
                    gameRoom = updatedGame,
                    outcome = currentGame.outcome,
                    eloChange = totalChange
                ))
                return
            }
            Timber.tag(TAG).d("🔁 processGameOver: already processed, skipping")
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
            GameOutcome.WIN -> {
                Timber.tag(TAG).d("🏆 You WIN! Elo: $eloBefore -> $eloAfter")
                emitEvent(OnlineGameEvent.GameWon)
            }
            GameOutcome.LOSE -> {
                Timber.tag(TAG).d("💀 You LOSE. Elo: $eloBefore -> $eloAfter")
                emitEvent(OnlineGameEvent.GameLost)
            }
            GameOutcome.DRAW -> {
                Timber.tag(TAG).d("🤝 DRAW. Elo: $eloBefore -> $eloAfter")
                emitEvent(OnlineGameEvent.GameDraw)
            }
            else -> {}
        }
    }

    /**
     * 从服务器恢复游戏状态（重连时使用）
     * 覆盖本地所有乐观更新，使用服务器的权威状态
     */
    fun restoreGameFromReconnect(
        roomId: String,
        board: Board,
        myColor: Stone,
        nextPlayer: Stone,
        opponentId: String,
        opponentColor: Stone,
        moveNumber: Int,
        opponentElo: Int,
        opponentCountry: String?,
        opponentNickname: String?,
        opponentRankName: String,
        moveNumbers: Map<Point, Int>
    ) {
        Timber.tag(TAG).d("🔄 restoreGameFromReconnect: roomId=$roomId, moveNumber=$moveNumber")

        // 根据 moveNumbers 计算最后两步棋
        val lastTwoMoves = moveNumbers.entries
            .sortedByDescending { it.value }
            .take(2)
            .map { it.key }
            .reversed()

        val gameRoom = GameRoom(
            id = roomId,
            playerBlack = if (myColor == Stone.BLACK) "me" else opponentId,
            playerWhite = if (myColor == Stone.WHITE) "me" else opponentId,
            board = board,
            nextPlayer = nextPlayer,
            moveNumber = moveNumber,
            lastMove = null,
            rules = GameRules(boardSize = board.size, variant = GameVariant.FREESTYLE),
            myColor = myColor,
            opponentId = opponentId,
            opponentElo = opponentElo,
            opponentNickname = opponentNickname,
            opponentRankName = opponentRankName,
            opponentCountry = opponentCountry,
            moveNumbers = moveNumbers,
            lastMovesHistory = lastTwoMoves,
            winningLine = null
        )

        _currentGame.value = gameRoom
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)
        _gameStatus.value = GameStatus.IN_PROGRESS

        // 启动回合计时器（和正常游戏一致）
        if (nextPlayer == myColor) {
            startTurnTimer(60000L, 60, isMyTurn = true)
        } else {
            startTurnTimer(60000L, 60, isMyTurn = false)
        }

        Timber.tag(TAG).d("✅ Game restored from reconnect: roomId=$roomId, moveNumber=$moveNumber")
    }

    fun processYourTurn(
        moveNumber: Int,
        yourColor: String,
        remainingTime: Long?,
        timeLimit: Int?
    ) {
        Timber.tag(TAG).d("🎯 processYourTurn: num=$moveNumber, color=$yourColor")
        scope.launch {
            stateUpdateMutex.withLock {
                val current = _currentGame.value
                if (current == null) {
                    Timber.tag(TAG).w("⚠️ processYourTurn: NO GAME!")
                    return@withLock
                }

                if (moveNumber < current.moveNumber) {
                    Timber.tag(TAG).d("🔁 processYourTurn: SKIP stale, incoming=$moveNumber < current=${current.moveNumber}")
                    return@withLock
                }

                _currentGame.value = current.copy(
                    nextPlayer = Stone.fromString(yourColor)
                )
                Timber.tag(TAG).d("✅ processYourTurn: ACCEPT moveNumber=$moveNumber")

                emitEvent(OnlineGameEvent.YourTurn)

                if (remainingTime != null && timeLimit != null) {
                    Timber.tag(TAG).d("⏱️ Starting timer: ${remainingTime}s / ${timeLimit}s")
                    startTurnTimer(remainingTime * 1000L, timeLimit, isMyTurn = true)
                } else {
                    Timber.tag(TAG).d("⏱️ Timer not started")
                }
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

    /**
     * 更新计时器（根据服务器时间）
     */
    fun updateTurnTimer(timeLimit: Int, remainingMs: Long, isMyTurn: Boolean) {
        _isMyTurnTimer.value = isMyTurn
        _turnTimeRemaining.value = remainingMs
        _turnTimeLimit.value = timeLimit

        // 无论是否自己的回合，只要有时间就启动倒计时（显示对手剩余时间）
        if (remainingMs > 0) {
            val job = scope.launch {
                var remaining = remainingMs
                while (remaining > 0 && isActive) {
                    delay(1000)
                    remaining -= 1000
                    _turnTimeRemaining.value = remaining
                }
            }
            stopTurnTimer()
            timerJob.set(job)
        } else {
            stopTurnTimer()
        }
    }

    /**
      * 获取当前计时器状态（用于重连）
      */
    fun getTimerState(): Pair<Long?, Int> {
        return Pair(_turnTimeRemaining.value, _turnTimeLimit.value)
    }

    /**
     * 保存计时器状态用于重连
     */
    fun saveTimerStateForReconnect() {
        val remaining = _turnTimeRemaining.value
        val limit = _turnTimeLimit.value
        Log.d(TAG, "💾 [TIMER] 保存计时器状态: remaining=$remaining, limit=$limit")
        val prefs = context.getSharedPreferences("game_restore", Context.MODE_PRIVATE)
        prefs.edit().apply {
            putLong("timer_remaining", remaining ?: -1L)
            putInt("timer_limit", limit)
            apply()
        }
    }

    /**
     * 恢复计时器状态
     */
    fun restoreTimerStateForReconnect() {
        Log.d(TAG, "♻️ [TIMER] 恢复计时器状态")
        val prefs = context.getSharedPreferences("game_restore", Context.MODE_PRIVATE)
        val remaining = prefs.getLong("timer_remaining", -1L)
        if (remaining > 0) {
            _turnTimeRemaining.value = remaining
            _turnTimeLimit.value = prefs.getInt("timer_limit", 60)
        }
    }

    /**
     * 保存游戏状态用于恢复 (生命周期: 返回主页)
     */
    fun saveGameStateForRestore(): Boolean {
        val game = _currentGame.value
        if (game == null || game.outcome != null) {
            Log.d(TAG, "💾 [RESTORE] 无有效游戏状态可保存")
            return false
        }

        Log.d(TAG, "💾 [RESTORE] 保存游戏状态: roomId=${game.id}, moveNumber=${game.moveNumber}")
        return try {
            val prefs = context.getSharedPreferences("game_restore", Context.MODE_PRIVATE)
            prefs.edit().apply {
                putString("room_id", game.id)
                putInt("move_number", game.moveNumber)
                putString("my_color", game.myColor.name)
                putInt("board_size", game.board.size)
                putStringSet("move_numbers", game.moveNumbers.entries.map { "${it.key.x},${it.key.y}:${it.value}" }.toSet())
                putLong("timestamp", System.currentTimeMillis())
                apply()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "💾 [RESTORE] 保存游戏状态失败: ${e.message}")
            false
        }
    }

    /**
     * 检查是否有可恢复的游戏状态
     */
    fun hasRestoreState(): Boolean {
        val prefs = context.getSharedPreferences("game_restore", Context.MODE_PRIVATE)
        val roomId = prefs.getString("room_id", null)
        val timestamp = prefs.getLong("timestamp", 0)
        if (roomId == null || timestamp == 0L) return false

        // 检查是否在有效时间内 (24小时)
        val validDuration = 24 * 60 * 60 * 1000L
        val now = System.currentTimeMillis()
        return (now - timestamp) < validDuration
    }

    /**
     * 清除恢复状态
     */
    fun clearRestoreState() {
        val prefs = context.getSharedPreferences("game_restore", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        Log.d(TAG, "🗑️ [RESTORE] 清除恢复状态")
    }

    /**
     * 获取恢复的游戏房间ID
     */
    fun getRestoreRoomId(): String? {
        val prefs = context.getSharedPreferences("game_restore", Context.MODE_PRIVATE)
        return prefs.getString("room_id", null)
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
