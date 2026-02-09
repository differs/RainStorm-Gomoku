package com.gomoku.client.data.repository

import android.util.Log
import com.gomoku.client.data.dto.*
import com.gomoku.client.data.websocket.GomokuWebSocketClient
import com.gomoku.client.domain.model.*
import com.gomoku.client.domain.model.MatchmakingStatus
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.viewmodel.GameViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "GameRepository"

@Singleton
class GameRepository @Inject constructor(
    private val webSocketClient: GomokuWebSocketClient,
    private val historyRepository: GameHistoryRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Mutex for thread-safe state updates (完美解决方案)
    private val stateUpdateMutex = Mutex()

    // 待处理的 GameStateMessage (完美解决方案)
    private var pendingGameStateMessage: GameStateMessage? = null

    /**
     * Close the repository and cancel all coroutines.
     * Should be called when the ViewModel is cleared.
     */
    fun close() {
        stopTurnTimer()
        scope.cancel()
        Log.d(TAG, "GameRepository closed")
    }
    private val _uiEvents = MutableSharedFlow<GameViewModel.UiEvent>(extraBufferCapacity = 4)
    val uiEvents: SharedFlow<GameViewModel.UiEvent> = _uiEvents.asSharedFlow()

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

    // Use AtomicReference for thread-safe timer job management
    private val timerJob = AtomicReference<Job?>(null)

    private val _isMyTurnTimer = MutableStateFlow(false)
    val isMyTurnTimer: StateFlow<Boolean> = _isMyTurnTimer.asStateFlow()

    private val _userNickname = MutableStateFlow("")
    val userNickname: StateFlow<String> = _userNickname.asStateFlow()

    private val _handshakeOk = MutableSharedFlow<HandshakeOk>(extraBufferCapacity = 1)
    val handshakeOk: SharedFlow<HandshakeOk> = _handshakeOk.asSharedFlow()

    private var playerId: String? = null
    private var serverUrl: String = ""

    init {
        observeServerMessages()
        observeConnectionState()
    }

    private fun observeServerMessages() {
        // Debug: log all server messages
        webSocketClient.serverMessages
            .onEach { message ->
                Log.d(TAG, "<<< [WS] ALL SERVER MESSAGES: type=${message.type}")
            }
            .catch { e ->
                Log.e(TAG, "Error in all messages observer: ${e.message}", e)
            }
            .launchIn(scope)

        // Handle error messages - trigger reconnection if needed
        webSocketClient.serverMessages
            .filterIsInstance<ErrorMessage>()
            .onEach { error ->
                Log.w(TAG, "Error message received: code=${error.code}, message=${error.message}")

                // Don't disconnect if we're already in an active game
                // 403 "Room is full" during matchmaking is a race condition that will resolve with game_start
                val currentGameStatus = _gameStatus.value
                val matchmakingStatus = _matchmakingState.value.status
                
                // Don't disconnect if:
                // 1. We're in an active game
                // 2. We're waiting for game_start (matchmaking status is SEARCHING)
                if (currentGameStatus == GameStatus.IN_PROGRESS) {
                    Log.w(TAG, "Error during active game, NOT disconnecting: ${error.message}")
                    // Just emit the error as a UI event, don't disconnect
                    _uiEvents.tryEmit(GameViewModel.UiEvent.ShowError(error.message))
                    return@onEach
                }

                // 403 "Room is full" during SEARCHING is normal - game_start will follow
                if (matchmakingStatus == MatchmakingStatus.SEARCHING && 
                    error.code == 403 && 
                    error.message.contains("full", ignoreCase = true)) {
                    Log.w(TAG, "Room full during matchmaking, ignoring (game_start will follow)")
                    return@onEach
                }

                // Check if error requires reconnection (only for non-game states)
                val needsReconnect = when {
                    error.message.contains("player", ignoreCase = true) ||
                    error.message.contains("Player", ignoreCase = true) ||
                    error.message.contains("handshake", ignoreCase = true) ||
                    error.message.contains("auth", ignoreCase = true) ||
                    error.code == 403 ||  // Room full, etc.
                    error.code == 500 -> true
                    else -> false
                }

                if (needsReconnect) {
                    Log.w(TAG, "Error requires reconnection: ${error.message}")
                    _matchmakingState.value = _matchmakingState.value.copy(
                        status = MatchmakingStatus.IDLE,
                        errorMessage = error.message
                    )
                    // Disconnect to trigger re-handshake
                    webSocketClient.disconnect()
                }
            }
            .catch { e ->
                Log.e(TAG, "Error in error messages observer: ${e.message}", e)
            }
            .launchIn(scope)

        // Handle handshake_ok responses
        webSocketClient.serverMessages
            .filterIsInstance<HandshakeOk>()
            .onEach { response ->
                Log.d(TAG, "=== [REPO] Received HandshakeOk ===")
                Log.d(TAG, "  yourId: ${response.yourId.take(16)}...")
                Log.d(TAG, "  yourElo: ${response.yourElo}")
                playerId = response.yourId
                _player.value = Player(
                    id = response.yourId,
                    publicKey = "",
                    nickname = response.yourNickname,
                    elo = response.yourElo
                )
                _userNickname.value = response.yourNickname ?: ""
                Log.d(TAG, "  Handshake complete!")

                val emitted = _handshakeOk.tryEmit(response)
                Log.d(TAG, "  HandshakeOk emit result: $emitted")

                // Request player stats after handshake
                requestPlayerStats()
            }
            .catch { e ->
                Log.e(TAG, "Error in HandshakeOk observer: ${e.message}", e)
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<NicknameSet>()
            .onEach { response ->
                Log.d(TAG, "NicknameSet: success=${response.success}, nickname=${response.nickname}, message=${response.message}")
                if (response.success) {
                    response.nickname?.let { nickname ->
                        _userNickname.value = nickname
                    }
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<StatsResponse>()
            .onEach { stats ->
                Log.d(TAG, "[StatsResponse] Received: elo=${stats.elo}, wins=${stats.wins}, losses=${stats.losses}")
                val currentElo = _player.value?.elo ?: 1000
                val currentNickname = _player.value?.nickname ?: ""
                // Only update if game is not in progress (avoid overwriting game result ELO)
                if (_gameStatus.value != GameStatus.GAME_OVER) {
                    Log.d(TAG, "[StatsResponse] Updating player stats (gameStatus=${_gameStatus.value})")
                    _player.value = _player.value?.copy(
                        elo = stats.elo,
                        wins = stats.wins,
                        losses = stats.losses,
                        draws = stats.draws,
                        streak = stats.streak,
                        maxStreak = stats.maxStreak,
                        rank = 0,  // Not in new response
                        rankName = stats.rankName,
                        country = stats.country,
                        nickname = currentNickname  // Preserve nickname from handshake
                    )
                } else {
                    Log.d(TAG, "[StatsResponse] SKIPPED - game just ended. Current ELO=$currentElo, Stats ELO=${stats.elo}")
                    // Only update non-ELO stats to avoid overwriting game result
                    _player.value = _player.value?.copy(
                        wins = stats.wins,
                        losses = stats.losses,
                        draws = stats.draws,
                        streak = stats.streak,
                        maxStreak = stats.maxStreak,
                        rankName = stats.rankName,
                        country = stats.country,
                        nickname = currentNickname  // Preserve nickname from handshake
                    )
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<MatchFound>()
            .onEach { match ->
                Log.d(TAG, "MatchFound received: roomId=${match.roomId}, color=${match.yourColor}, rules=${match.rules}")
                val myColor = if (match.yourColor == "black") Stone.BLACK else Stone.WHITE
                val variant = GameVariant.fromString(match.rules)
                val opponentId = if (myColor == Stone.BLACK) match.playerWhite else match.playerBlack
                val opponentElo = if (myColor == Stone.BLACK) match.playerWhiteElo else match.playerBlackElo

                _currentGame.value = GameRoom(
                    id = match.roomId,
                    playerBlack = match.playerBlack,
                    playerWhite = match.playerWhite,
                    board = Board(size = 15),
                    nextPlayer = Stone.BLACK,
                    moveNumber = 0,
                    lastMove = null,
                    rules = GameRules(
                        boardSize = 15,
                        variant = variant
                    ),
                    myColor = myColor,
                    opponentId = opponentId,
                    opponentElo = opponentElo,
                    opponentRankName = if (myColor == Stone.BLACK) match.playerWhiteRankName else match.playerBlackRankName,
                    opponentCountry = if (myColor == Stone.BLACK) match.playerWhiteCountry else match.playerBlackCountry,
                    moveNumbers = emptyMap(),
                    lastMovesHistory = emptyList()
                )
                _gameStatus.value = GameStatus.IN_PROGRESS
                _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)
                Log.d(TAG, "Set matchmakingState to FOUND, gameStatus to IN_PROGRESS")
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<GameStart>()
            .onEach { start ->
                Log.d(TAG, "GameStart received: roomId=${start.roomId}")
                val current = _currentGame.value
                val boardSize = kotlin.math.sqrt(start.board.size.toDouble()).toInt()
                val board = Board.fromFlatList(start.board, boardSize)
                val myColor = Stone.fromString(start.yourColor)
                val nextPlayer = Stone.fromString(start.nextTurn)

                if (current != null) {
                    _currentGame.value = current.copy(
                        board = board,
                        myColor = myColor,
                        nextPlayer = nextPlayer
                    )
                    Log.d(TAG, "GameStart updated existing game: boardSize=$boardSize, myColor=$myColor, nextPlayer=$nextPlayer")
                    // NOTE: matchmakingState.status might already be FOUND from GameStartState
                } else {
                    Log.w(TAG, "GameStart received but currentGame is null, creating new game from GameStart")
                    _currentGame.value = GameRoom(
                        id = start.roomId,
                        playerBlack = if (myColor == Stone.BLACK) "me" else start.opponentId,
                        playerWhite = if (myColor == Stone.WHITE) "me" else start.opponentId,
                        board = board,
                        nextPlayer = nextPlayer,
                        moveNumber = 0,
                        lastMove = null,
                        rules = GameRules(boardSize = boardSize, variant = GameVariant.FREESTYLE),
                        myColor = myColor,
                        opponentId = start.opponentId,
                        opponentElo = 1000,
                        opponentRankName = "Opponent",
                        opponentCountry = null,
                        moveNumbers = emptyMap(),
                        lastMovesHistory = emptyList(),
                        winningLine = null
                    )
                    // Always set FOUND status when GameStart creates a new game
                    _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)
                    Log.d(TAG, "Created new game from GameStart: myColor=$myColor, nextPlayer=$nextPlayer")
                }
                _gameStatus.value = GameStatus.IN_PROGRESS
                // Always update matchmaking state to FOUND when receiving GameStart
                // This ensures navigation even for restored games
                _matchmakingState.value = MatchmakingState(
                    status = MatchmakingStatus.FOUND,
                    waitTimeSeconds = _matchmakingState.value.waitTimeSeconds,
                    estimatedWait = _matchmakingState.value.estimatedWait
                )
                Log.d(TAG, "GameStart: set matchmakingState to FOUND")
                
                // Initialize timer on game start - first turn starts now
                val startMyColor = Stone.fromString(start.yourColor)
                val startNextPlayer = Stone.fromString(start.nextTurn)
                if (startNextPlayer == startMyColor) {
                    startTurnTimer(60000L, 60, isMyTurn = true)
                } else {
                    startTurnTimer(60000L, 60, isMyTurn = false)
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<YourTurn>()
            .onEach { turn ->
                Log.d(TAG, "YourTurn: roomId=${turn.roomId}, moveNumber=${turn.moveNumber}")

                // 完美解决方案：使用 Mutex 序列化状态更新
                stateUpdateMutex.withLock {
                    // 清理待处理的 GameStateMessage（玩家回合开始是安全时机）
                    pendingGameStateMessage?.let {
                        Log.d(TAG, "  [CLEANUP] 清理待处理的 GameStateMessage")
                        pendingGameStateMessage = null
                    }

                    _currentGame.value?.let { current ->
                        _currentGame.value = current.copy(
                            nextPlayer = Stone.fromString(turn.yourColor),
                            moveNumber = turn.moveNumber
                        )
                        Log.d(TAG, "  [SUCCESS] YourTurn 更新完成")
                        // Start countdown timer for our turn (convert seconds to milliseconds)
                        startTurnTimer(turn.remainingTime.toLong() * 1000L, turn.timeLimit, isMyTurn = true)
                    }
                }
                scope.launch {
                    _uiEvents.emit(GameViewModel.UiEvent.YourTurn)
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<OpponentMoved>()
            .onEach { moved ->
                Log.d(TAG, "OpponentMoved: roomId=${moved.roomId}, x=${moved.x}, y=${moved.y}, moveTime=${moved.moveTime}")
                Log.d(TAG, "  board size: ${moved.board.size}, non-empty cells: ${moved.board.count { it != 0 }}")

                // 完美解决方案：使用 Mutex 序列化状态更新
                stateUpdateMutex.withLock {
                    // 先处理待处理的 GameStateMessage (如果有)
                    pendingGameStateMessage?.let { pendingState ->
                        Log.d(TAG, "  [PRIORITY] 先处理待处理的 GameStateMessage")
                        // GameState 可能已经过期，但为了完整性先记录
                        pendingGameStateMessage = null
                    }

                    _currentGame.value?.let { current ->
                        val board = Board.fromFlatList(moved.board, 15)
                        val nextPlayer = Stone.fromString(moved.nextTurn)
                        val lastMovePoint = Point(moved.x, moved.y)
                        val newHistory = (current.lastMovesHistory + lastMovePoint).takeLast(2)

                        // Log board state after parsing
                        var blackCount = 0
                        var whiteCount = 0
                        board.cells.forEach { row ->
                            row.forEach { stone ->
                                when (stone) {
                                    Stone.BLACK -> blackCount++
                                    Stone.WHITE -> whiteCount++
                                    else -> {}
                                }
                            }
                        }
                        Log.d(TAG, "  Parsed board: black=$blackCount, white=$whiteCount")
                        Log.d(TAG, "  myColor=${current.myColor}, nextPlayer=$nextPlayer")

                        // Calculate winning line if game is over
                        val winningLine = if (moved.winner != null && moved.winner != "draw") {
                            val winnerColor = when (moved.winner) {
                                "black" -> Stone.BLACK
                                "white" -> Stone.WHITE
                                else -> null
                            }
                            winnerColor?.let { findWinningLine(board, it) }
                        } else {
                            null
                        }

                        val newMoveNumbers = current.moveNumbers + (lastMovePoint to moved.moveNumber)

                        _currentGame.value = current.copy(
                            board = board,
                            nextPlayer = nextPlayer,
                            moveNumber = moved.moveNumber,
                            lastMove = lastMovePoint,
                            moveNumbers = newMoveNumbers,
                            lastMovesHistory = newHistory,
                            outcome = null,
                            winningLine = winningLine
                        )
                        Log.d(TAG, "  [SUCCESS] OpponentMoved 更新棋盘完成: $blackCount 黑子, $whiteCount 白子")

                        // Check if game is over
                        moved.winner?.let { winner ->
                            Log.d(TAG, "  OpponentMoved: game over detected, winner=$winner")
                            val gameOutcome = when (winner) {
                                "black" -> {
                                    val outcome = if (current.myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                                    outcome
                                }
                                "white" -> {
                                    val outcome = if (current.myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                                    outcome
                                }
                                "draw" -> GameOutcome.DRAW
                                else -> null
                            }

                            _currentGame.value = _currentGame.value?.copy(outcome = gameOutcome)
                            if (gameOutcome != null) {
                                Log.d(TAG, "Setting gameStatus to GAME_OVER from OpponentMoved")
                                _gameStatus.value = GameStatus.GAME_OVER
                                stopTurnTimer()
                            }
                        }
                    }
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<SpectatorJoined>()
            .onEach { joined ->
                Log.d(TAG, "SpectatorJoined: roomId=${joined.roomId}, spectatorCount=${joined.spectatorCount}")
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<SpectatorGameStart>()
            .onEach { start ->
                Log.d(TAG, "SpectatorGameStart: roomId=${start.roomId}")
                val board = Board.fromFlatList(start.board, 15)
                val nextPlayer = Stone.fromString(start.nextTurn)
                val winner = start.winner?.let { Stone.fromString(it) }

                _spectatorGame.value = SpectatorGameRoom(
                    id = start.roomId,
                    board = board,
                    playerBlack = start.playerBlack,
                    playerWhite = start.playerWhite,
                    eloBlack = start.eloBlack,
                    eloWhite = start.eloWhite,
                    nextPlayer = nextPlayer,
                    moveNumber = start.moveNumber,
                    gameOver = start.gameOver,
                    winner = winner
                )
                scope.launch {
                    _uiEvents.emit(GameViewModel.UiEvent.EnterSpectatorMode(_spectatorGame.value!!))
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<SpectatorGameOver>()
            .onEach { over ->
                Log.d(TAG, "SpectatorGameOver: roomId=${over.roomId}, winner=${over.winner}")
                _spectatorGame.value?.let { current ->
                    val board = Board.fromFlatList(over.finalBoard, 15)
                    val winner = Stone.fromString(over.winner)

                    _spectatorGame.value = current.copy(
                        board = board,
                        gameOver = true,
                        winner = winner
                    )
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<GameStateMessage>()
            .onEach { state ->
                Log.d(TAG, "GameStateMessage: moveNumber=${state.moveNumber}, nextPlayer=${state.nextPlayer}")

                val currentStatus = _gameStatus.value

                // 完美解决方案：
                // - 游戏进行中：暂存 GameState，等待 OpponentMoved 处理
                // - 非游戏进行中（如重连）：正常应用 GameState
                if (currentStatus == GameStatus.IN_PROGRESS) {
                    Log.d(TAG, "  [QUEUED] 游戏进行中，暂存 GameStateMessage")
                    pendingGameStateMessage = state
                    return@onEach
                }

                // 重连场景：正常应用 GameState
                Log.d(TAG, "  [RECONNECT] 重连场景，应用 GameState")
                pendingGameStateMessage = null

                stateUpdateMutex.withLock {
                    _currentGame.value?.let { current ->
                        if (current.outcome != null) {
                            Log.d(TAG, "  Game already over, skipping game_state update")
                            return@let
                        }

                        val boardSize = kotlin.math.sqrt(state.board.size.toDouble()).toInt()
                        val board = Board.fromFlatList(state.board, boardSize)

                        var blackCount = 0
                        var whiteCount = 0
                        board.cells.forEach { row ->
                            row.forEach { stone ->
                                when (stone) {
                                    Stone.BLACK -> blackCount++
                                    Stone.WHITE -> whiteCount++
                                    else -> {}
                                }
                            }
                        }
                        Log.d(TAG, "  Board parsed: black=$blackCount, white=$whiteCount")

                        val nextPlayer = when (state.nextPlayer) {
                            1 -> Stone.BLACK
                            2 -> Stone.WHITE
                            else -> Stone.EMPTY
                        }
                        val dtoLastMove = state.getLastMovePoint()
                        val newLastMove = dtoLastMove?.let { Point(it.x, it.y) }

                        val newHistory = if (newLastMove != null) {
                            (current.lastMovesHistory + newLastMove).takeLast(2)
                        } else {
                            current.lastMovesHistory
                        }

                        val newMoveNumbers = if (newLastMove != null && !current.moveNumbers.containsKey(newLastMove)) {
                            current.moveNumbers + (newLastMove to state.moveNumber)
                        } else {
                            current.moveNumbers
                        }

                        val newOutcome = if (state.gameOver) {
                            when (state.winner) {
                                "black" -> if (current.myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                                "white" -> if (current.myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                                "draw" -> GameOutcome.DRAW
                                else -> null
                            }
                        } else {
                            null
                        }

                        _currentGame.value = current.copy(
                            board = board,
                            nextPlayer = nextPlayer,
                            moveNumber = state.moveNumber,
                            moveNumbers = newMoveNumbers,
                            lastMove = newLastMove,
                            lastMovesHistory = newHistory,
                            outcome = newOutcome,
                            winningLine = if (newOutcome != null) {
                                val winnerColor = when (state.winner) {
                                    "black" -> Stone.BLACK
                                    "white" -> Stone.WHITE
                                    else -> null
                                }
                                winnerColor?.let { findWinningLine(board, it) }
                            } else {
                                current.winningLine
                            }
                        )
                        Log.d(TAG, "  [SUCCESS] GameState 应用完成: $blackCount 黑子, $whiteCount 白子")

                        if (newOutcome != null) {
                            _gameStatus.value = GameStatus.GAME_OVER
                        }
                    }
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<GameOver>()
            .onEach { over ->
                // Stop timer on game over
                stopTurnTimer()

                Log.d(TAG, "GAME_OVER_RECEIVED: winner=${over.winner}, base=${over.baseChange}, bonus=${over.bonus}")

                val currentGame = _currentGame.value
                if (currentGame?.outcome != null) {
                    Log.d(TAG, "  Game already processed, skipping")
                    return@onEach
                }

                // 判断输赢 - 使用 playerId 与服务器发送的 winner 比较
                val myPlayerId = playerId ?: ""
                val opponentPlayerId = currentGame?.opponentId ?: ""
                val myColor = currentGame?.myColor ?: return@onEach

                val playerOutcome = when {
                    myPlayerId.isNotEmpty() && over.winner == myPlayerId -> GameOutcome.WIN
                    opponentPlayerId.isNotEmpty() && over.winner == opponentPlayerId -> GameOutcome.LOSE
                    over.winner == "draw" -> GameOutcome.DRAW
                    else -> GameOutcome.LOSE
                }

                // finalBoard 是 ByteArray，需要转换为 List<Int>
                val finalBoardIntList = over.finalBoard.map { it.toInt() }
                val finalBoard = Board.fromFlatList(finalBoardIntList, 15)

                // 使用服务端发送的 winningLine (4 个坐标点: startX, startY, endX, endY)
                val winningLine = if (over.winningLine != null && over.winningLine.size >= 4) {
                    val line = over.winningLine
                    val x1 = line[0]; val y1 = line[1]
                    val x2 = line[2]; val y2 = line[3]
                    val dx = if (x2 > x1) 1 else if (x2 < x1) -1 else 0
                    val dy = if (y2 > y1) 1 else if (y2 < y1) -1 else 0

                    val points = mutableListOf<Point>()
                    var cx = x1; var cy = y1
                    while (true) {
                        points.add(Point(cx, cy))
                        if (cx == x2 && cy == y2) break
                        cx += dx; cy += dy
                    }
                    points
                } else {
                    null
                }

                // 直接使用服务器发送的 ELO 数据
                val totalChange = over.baseChange + over.bonus
                val updatedGame = currentGame.copy(
                    board = finalBoard,
                    outcome = playerOutcome,
                    finalEloChanges = Pair(over.eloBefore, over.eloAfter),
                    eloChange = totalChange,
                    adBonusUsed = over.bonus > 0,
                    adBonus = over.bonus,
                    winningLine = winningLine
                )
                _currentGame.value = updatedGame
                _player.value = _player.value?.copy(elo = over.eloAfter)
                _gameStatus.value = GameStatus.GAME_OVER

                // 发送游戏结束事件（包含历史记录数据）
                val emitSuccess = _uiEvents.tryEmit(GameViewModel.UiEvent.GameOverWithHistory(
                    gameRoom = updatedGame,
                    outcome = playerOutcome,
                    eloChange = totalChange
                ))
                Log.d(TAG, "  GameOverWithHistory emitted: $emitSuccess")

                // 根据结果发送对应的 UI 事件
                when (playerOutcome) {
                    GameOutcome.WIN -> _uiEvents.tryEmit(GameViewModel.UiEvent.GameWon)
                    GameOutcome.LOSE -> _uiEvents.tryEmit(GameViewModel.UiEvent.GameLost)
                    GameOutcome.DRAW -> _uiEvents.tryEmit(GameViewModel.UiEvent.GameDraw)
                    GameOutcome.RESIGN -> _uiEvents.tryEmit(GameViewModel.UiEvent.GameLost)
                    GameOutcome.TIMEOUT -> _uiEvents.tryEmit(GameViewModel.UiEvent.GameLost)
                    GameOutcome.FORFEIT -> _uiEvents.tryEmit(GameViewModel.UiEvent.GameLost)
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<AdBonusApplied>()
            .onEach { bonus ->
                Log.d(TAG, "AdBonusApplied: base=${bonus.baseChange}, bonus=${bonus.bonus}, ${bonus.eloBefore} → ${bonus.eloAfter}")

                // 更新玩家 ELO
                _player.value = _player.value?.copy(elo = bonus.eloAfter)
                requestPlayerStats()

                _currentGame.value?.let { game ->
                    _currentGame.value = game.copy(
                        finalEloChanges = Pair(bonus.eloBefore, bonus.eloAfter),
                        eloChange = bonus.baseChange + bonus.bonus,
                        adBonusUsed = true,
                        adBonusMultiplier = bonus.multiplier,
                        adBonus = bonus.bonus
                    )
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<ListPendingGamesResponse>()
            .onEach { response ->
                Log.d(TAG, "=== [ListPendingGamesResponse] ===")
                Log.d(TAG, "  games count: ${response.games.size}")
                response.games.forEachIndexed { index, game ->
                    Log.d(TAG, "  Game[$index]: id=${game.gameId}, move=${game.moveNumber}, yourColor=${game.yourColor}, opponent=${game.opponentId.take(8)}...")
                }
                // Emit event for UI to show dialog
                _uiEvents.emit(GameViewModel.UiEvent.ShowPendingGames(response.games))
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<ReconnectResponse>()
            .onEach { response ->
                Log.d(TAG, "=== [ReconnectResponse] Received ===")
                Log.d(TAG, "  gameId: ${response.gameId}")
                Log.d(TAG, "  gameState: ${response.gameState?.javaClass?.simpleName ?: "null"}")

                // 获取本地保存的状态
                val localMoveNumber = _currentGame.value?.moveNumber ?: 0
                Log.d(TAG, "  [SYNC] 本地 moveNumber: $localMoveNumber")

                response.gameState?.let { state ->
                    when (state) {
                        is GameStateWrapper.GameStartState -> {
                            Log.d(TAG, "[GameStartState] Parsing game state...")
                            Log.d(TAG, "  roomId: ${state.roomId}")
                            Log.d(TAG, "  yourColor: ${state.yourColor}")
                            Log.d(TAG, "  opponentColor: ${state.opponentColor}")
                            Log.d(TAG, "  opponentId: ${state.opponentId}")
                            Log.d(TAG, "  nextTurn: ${state.nextTurn}")
                            Log.d(TAG, "  board.size: ${state.board.size}")

                            // 对比本地和服务器状态
                            val serverMoveNumber = state.board.count { it != 0 }
                            Log.d(TAG, "  [SYNC] 服务器 moveNumber: $serverMoveNumber")

                            // 选择最新的状态
                            val (useServerState, finalBoard, finalMoveNumber) = if (serverMoveNumber > localMoveNumber) {
                                Log.d(TAG, "  [SYNC] ✅ 服务器状态更新，使用服务器状态")
                                val board = Board.fromFlatList(state.board, 15)
                                Triple(true, board, serverMoveNumber)
                            } else if (localMoveNumber > serverMoveNumber) {
                                Log.d(TAG, "  [SYNC] ⚠️ 本地状态更新，等待 OpponentMoved 补充")
                                val localBoard = _currentGame.value?.board ?: Board()
                                Triple(false, localBoard, localMoveNumber)
                            } else {
                                Log.d(TAG, "  [SYNC] 状态相同，使用服务器状态")
                                val board = Board.fromFlatList(state.board, 15)
                                Triple(true, board, serverMoveNumber)
                            }

                            try {
                                val myColor = Stone.fromString(state.yourColor)
                                val nextPlayer = Stone.fromString(state.nextTurn)
                                Log.d(TAG, "  myColor: $myColor, nextTurn: $nextPlayer")

                                // 构建 moveNumbers
                                val newMoveNumbers = mutableMapOf<Point, Int>()
                                var moveNum = 1
                                for (y in 0 until 15) {
                                    for (x in 0 until 15) {
                                        val stone = finalBoard.cells[y][x]
                                        if (stone != Stone.EMPTY) {
                                            val point = Point(x, y)
                                            newMoveNumbers[point] = moveNum++
                                        }
                                    }
                                }
                                Log.d(TAG, "  [SYNC] moveNumbers count: ${newMoveNumbers.size}")

                                _currentGame.value = GameRoom(
                                    id = state.roomId,
                                    playerBlack = "",
                                    playerWhite = "",
                                    board = finalBoard,
                                    nextPlayer = nextPlayer,
                                    moveNumber = finalMoveNumber,
                                    lastMove = null,
                                    rules = GameRules(variant = GameVariant.FREESTYLE),
                                    myColor = myColor,
                                    opponentId = state.opponentId,
                                    opponentElo = 0,
                                    opponentRankName = "",
                                    opponentCountry = null,
                                    moveNumbers = newMoveNumbers
                                )
                                Log.d(TAG, "=== [Reconnect] SUCCESS: Game restored ${state.roomId}")
                                Log.d(TAG, "  [SYNC] 最终 moveNumber: $finalMoveNumber")

                                // 设置状态和导航
                                _gameStatus.value = GameStatus.IN_PROGRESS
                                _matchmakingState.value = _matchmakingState.value.copy(
                                    status = MatchmakingStatus.FOUND
                                )
                                Log.d(TAG, "[Reconnect] Set status to IN_PROGRESS for navigation")

                                // 恢复计时器
                                if (nextPlayer == myColor) {
                                    Log.d(TAG, "  [TIMER] 恢复计时器: 使用默认60秒")
                                    startTurnTimer(60000L, 60, isMyTurn = true)
                                } else {
                                    Log.d(TAG, "  [TIMER] 对方回合，启动计时器")
                                    startTurnTimer(60000L, 60, isMyTurn = false)
                                }

                                // 如果本地状态更新，提示用户等待
                                if (!useServerState) {
                                    Log.d(TAG, "  [SYNC] ⚠️ 等待服务器发送最新的棋局状态...")
                                    _uiEvents.tryEmit(GameViewModel.UiEvent.ShowMessage("正在同步最新棋局..."))
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "[Reconnect] FAILED to parse game state: ${e.message}")
                                Log.e(TAG, "[Reconnect] Stack trace: ", e)
                            }
                        }
                        is GameStateWrapper.GameOverState -> {
                            Log.d(TAG, "[GameOverState] Game already ended")
                            Log.d(TAG, "  roomId: ${state.roomId}")
                            Log.d(TAG, "  winner: ${state.winner}")
                            Log.d(TAG, "  reason: ${state.reason}")
                            Log.d(TAG, "  finalBoard.size: ${state.finalBoard.size}")

                            try {
                                val boardSize = kotlin.math.sqrt(state.finalBoard.size.toDouble()).toInt()
                                val board = Board.fromFlatList(state.finalBoard, boardSize)
                                Log.d(TAG, "  board restored successfully")

                                val myColor = _currentGame.value?.myColor ?: Stone.BLACK
                                val myElo = if (myColor == Stone.BLACK) state.newEloBlack else state.newEloWhite
                                val opponentElo = if (myColor == Stone.BLACK) state.newEloWhite else state.newEloBlack
                                
                                // Calculate winning line from server data or compute locally
                                val computedWinningLine = if (state.winningLine != null) {
                                    // Use server-provided winning line
                                    state.winningLine!!.chunked(2).map { Point(it[0], it[1]) }
                                } else {
                                    // Fallback: compute winning line locally
                                    val winnerColor = when (state.winner.lowercase()) {
                                        "black" -> Stone.BLACK
                                        "white" -> Stone.WHITE
                                        else -> null
                                    }
                                    winnerColor?.let { findWinningLine(board, it) }
                                }
                                
                                _currentGame.value = _currentGame.value?.copy(
                                    board = board,
                                    outcome = when (state.winner.lowercase()) {
                                        "black" -> if (myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                                        "white" -> if (myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                                        else -> GameOutcome.DRAW
                                    },
                                    finalEloChanges = Pair(state.newEloBlack, state.newEloWhite),
                                    winningLine = computedWinningLine
                                )

                                _gameStatus.value = GameStatus.GAME_OVER
                                Log.d(TAG, "=== [Reconnect] Game over shown, winner=${state.winner}, hasWinningLine=${computedWinningLine != null}")
                            } catch (e: Exception) {
                                Log.e(TAG, "[Reconnect] FAILED to parse GameOver state: ${e.message}")
                            }
                        }
                        else -> {
                            Log.w(TAG, "[Reconnect] Unknown gameState type: ${state.javaClass.simpleName}")
                        }
                    }
                } ?: run {
                    Log.w(TAG, "[Reconnect] gameState is null - game may not exist or already cleaned up")
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<MatchmakingUpdate>()
            .onEach { msg ->
                _matchmakingState.value = _matchmakingState.value.copy(
                    status = when (msg.status) {
                        "searching" -> MatchmakingStatus.SEARCHING
                        "found" -> MatchmakingStatus.FOUND
                        "cancelled" -> MatchmakingStatus.CANCELLED
                        else -> MatchmakingStatus.IDLE
                    },
                    waitTimeSeconds = msg.queueSize,
                    estimatedWait = msg.estimatedWait ?: 0
                )
            }
            .launchIn(scope)

         webSocketClient.serverMessages
            .filterIsInstance<ErrorMessage>()
            .onEach { error ->
                Log.e(TAG, "Error from server: code=${error.code}, message=${error.message}")
                // Handle errors based on code
            }
            .launchIn(scope)
    }

    private fun observeConnectionState() {
        webSocketClient.connectionState
            .onEach { state ->
                _connectionState.value = state

                when (state.status) {
                    ConnectionStatus.DISCONNECTED -> {
                        Log.d(TAG, "🔌 [LIFECYCLE] 网络断开")
                        // 网络断开时保存计时器状态
                        saveTimerStateForReconnect()

                        // 重置匹配状态
                        _matchmakingState.value = _matchmakingState.value.copy(
                            status = MatchmakingStatus.IDLE
                        )

                        // 如果游戏进行中，发送重连事件
                        if (_gameStatus.value == GameStatus.IN_PROGRESS) {
                            Log.d(TAG, "🔄 [RECONNECT] 游戏进行中，触发重连")
                            _uiEvents.tryEmit(GameViewModel.UiEvent.ShowMessage("网络断开，正在重连...", isError = true))
                        }
                    }

                    ConnectionStatus.CONNECTING -> {
                        Log.d(TAG, "🔄 [RECONNECT] 正在连接...")
                    }

                    ConnectionStatus.READY -> {
                        Log.d(TAG, "✅ [RECONNECT] 连接恢复")

                        // 如果之前游戏进行中，请求同步
                        if (_gameStatus.value == GameStatus.IN_PROGRESS) {
                            Log.d(TAG, "📡 [RECONNECT] 请求游戏状态同步")
                            requestReconnect()
                            // 恢复计时器状态
                            restoreTimerStateForReconnect()
                        }

                        _uiEvents.tryEmit(GameViewModel.UiEvent.Reconnected)
                    }

                    ConnectionStatus.ERROR -> {
                        Log.e(TAG, "❌ [ERROR] 连接错误: ${state.lastError}")
                        _uiEvents.tryEmit(GameViewModel.UiEvent.ShowError(state.lastError ?: "连接错误"))
                    }
                }
            }
            .launchIn(scope)
    }

    /**
     * 保存计时器状态用于重连
     */
    private fun saveTimerStateForReconnect() {
        val remaining = _turnTimeRemaining.value
        val limit = _turnTimeLimit.value
        Log.d(TAG, "💾 [TIMER] 保存计时器状态: remaining=$remaining, limit=$limit")
        // 可以保存到 SharedPreferences
    }

    /**
     * 恢复计时器状态
     */
    private fun restoreTimerStateForReconnect() {
        Log.d(TAG, "♻️ [TIMER] 恢复计时器状态")
        // 从 SharedPreferences 恢复
    }

    /**
     * 请求重连同步
     */
    private fun requestReconnect() {
        val currentGameId = _currentGame.value?.id
        if (currentGameId != null) {
            Log.d(TAG, "📨 [RECONNECT] 发送重连请求: gameId=$currentGameId")
            // 发送重连请求消息
            webSocketClient.sendMessage(ClientMessage.Reconnect(gameId = currentGameId))
        }
    }

    /**
     * 生命周期：应用暂停
     */
    fun onAppPaused() {
        Log.d(TAG, "⏸️ [LIFECYCLE] 应用暂停")
        // 暂停时保存状态
        saveTimerStateForReconnect()
        // 如果游戏进行中，暂停计时器
        if (_gameStatus.value == GameStatus.IN_PROGRESS) {
            Log.d(TAG, "⏸️ [TIMER] 暂停计时器")
        }
    }

    /**
     * 生命周期：应用恢复
     */
    fun onAppResumed() {
        Log.d(TAG, "▶️ [LIFECYCLE] 应用恢复")
        // 检查连接状态
        val connectionStatus = webSocketClient.connectionState.value.status
        if (connectionStatus == ConnectionStatus.READY) {
            // 已连接，恢复游戏状态
            if (_gameStatus.value == GameStatus.IN_PROGRESS) {
                Log.d(TAG, "📡 [RECONNECT] 请求游戏状态同步")
                requestReconnect()
            }
        } else if (connectionStatus == ConnectionStatus.DISCONNECTED) {
            // 未连接，等待重连或提示用户
            Log.d(TAG, "⚠️ [LIFECYCLE] 网络未连接，等待重连")
        }
    }

    /**
     * 生命周期：应用被杀死前
      */
    fun onAppSavingState() {
        Log.d(TAG, "💾 [LIFECYCLE] 保存应用状态")
        // 保存当前游戏状态
        saveTimerStateForReconnect()
        // 停止计时器
        stopTurnTimer()
    }

    suspend fun connect(url: String): Result<Unit> {
        serverUrl = url
        return webSocketClient.connect(url)
    }

    fun getServerUrl(): String = serverUrl

    fun sendHandshake(publicKey: String, timestamp: Long) {
        webSocketClient.sendMessage(ClientMessage.Handshake(publicKey = publicKey, timestamp = timestamp))
    }

    fun waitForHandshakeResponse(): Flow<HandshakeOk> = handshakeOk

    fun getPlayerId(): String? = playerId

    fun createRoom(variant: String) {
        webSocketClient.sendMessage(ClientMessage.CreateRoom(variant = variant))
    }

    fun joinRoom(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.JoinRoom(roomId = roomId))
    }

    fun quickMatch(variant: GameVariant) {
        val connectionStatus = webSocketClient.connectionState.value.status
        Log.d(TAG, "quickMatch: connectionStatus=$connectionStatus")
        
        // Check if we can send the match request
        if (connectionStatus != ConnectionStatus.READY) {
            Log.w(TAG, "quickMatch: not ready (status=$connectionStatus), waiting for connection...")
            _matchmakingState.value = _matchmakingState.value.copy(
                status = MatchmakingStatus.IDLE,
                errorMessage = "Connecting... please wait"
            )
            return
        }
        
        // Connection is ready, send match request
        webSocketClient.sendMessage(ClientMessage.QuickMatch(variant = variant.toServerString()))
        _gameStatus.value = GameStatus.MATCHMAKING
        _matchmakingState.value = _matchmakingState.value.copy(status = MatchmakingStatus.SEARCHING)
        Log.d(TAG, "quickMatch: sent match request, status=SEARCHING")
    }

    fun cancelMatch() {
        webSocketClient.sendMessage(ClientMessage.CancelMatch)
        _gameStatus.value = GameStatus.IDLE
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.CANCELLED)
    }

    fun updateGameStatus(status: GameStatus) {
        _gameStatus.value = status
    }

    fun makeMove(roomId: String, x: Int, y: Int) {
        // 下棋时立即更新本地状态
        _currentGame.value?.let { current ->
            if (current.id != roomId) return
            
            val point = Point(x, y)
            val newMoveNumber = current.moveNumber + 1
            
            Log.d(TAG, "makeMove: adding local move $newMoveNumber at ($x, $y)")
            
            val newBoard = current.board.placeStone(point, current.myColor)
            
            _currentGame.value = current.copy(
                board = newBoard,
                nextPlayer = current.opponentColor,
                moveNumber = newMoveNumber,
                lastMove = point,
                moveNumbers = current.moveNumbers + (point to newMoveNumber),
                lastMovesHistory = (current.lastMovesHistory + point).takeLast(2)
            )
            // NOTE: Do NOT start timer here - wait for server's YourTurn event
            // to get the correct remaining time. Starting a full timer causes
            // the time to jump from ~55s to 60s immediately after making a move.
        }
        webSocketClient.sendMessage(ClientMessage.MakeMove(roomId = roomId, x = x, y = y))
    }

    fun resign(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.Resign(roomId = roomId))
    }

    fun requestAdBonus() {
        _currentGame.value?.let { game ->
            if (!game.adBonusUsed && game.outcome != null) {
                Log.d(TAG, ">>> requestAdBonus() called, sending RequestAdBonus to server")
                Log.d(TAG, "  gameId=${game.id}, outcome=${game.outcome}, adBonusUsed=${game.adBonusUsed}")
                webSocketClient.sendMessage(ClientMessage.RequestAdBonus)
            } else {
                Log.w(TAG, "Cannot request ad bonus: adBonusUsed=${game.adBonusUsed}, outcome=${game.outcome}")
            }
        } ?: Log.w(TAG, "requestAdBonus called but currentGame is null")
    }

    fun ping() {
        webSocketClient.sendMessage(ClientMessage.Ping())
    }

    fun getTurn(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.GetTurn(roomId = roomId))
    }

    fun requestPlayerStats(playerId: String? = null) {
        // Only send if connected and authenticated (playerId is set after handshake)
        if (webSocketClient.connectionState.value.status == ConnectionStatus.READY && this.playerId != null) {
            webSocketClient.sendMessage(ClientMessage.GetStats(playerId = playerId))
        }
    }

    fun getLeaderboard(limit: Int? = null) {
        webSocketClient.sendMessage(ClientMessage.GetLeaderboard(limit = limit))
    }

    fun getGameHistory(playerId: String? = null, limit: Int? = null) {
        webSocketClient.sendMessage(ClientMessage.GetGameHistory(playerId = playerId, limit = limit))
    }

    fun watchRoom(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.WatchRoom(roomId = roomId))
    }

    fun disconnect() {
        webSocketClient.disconnect()
        _gameStatus.value = GameStatus.IDLE
    }

    fun clearGame() {
        stopTurnTimer()
        _currentGame.value = null
        _spectatorGame.value = null
        _gameStatus.value = GameStatus.IDLE
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.IDLE)
        clearRestoreState()
    }

    /**
     * 返回主页（保留恢复能力）
     * 与 clearGame() 的区别：不立即清除状态，保存到 SharedPreferences
     */
    fun exitToMenu(): Boolean {
        val game = _currentGame.value ?: return false

        Log.d(TAG, "🚪 [EXIT] exitToMenu: roomId=${game.id}, moveNumber=${game.moveNumber}")

        // 保存状态用于恢复
        val saved = saveGameStateForRestore()
        if (saved) {
            Log.d(TAG, "  [EXIT] 状态已保存，可以恢复")
        }

        // 停止计时器，但不立即清除游戏状态
        stopTurnTimer()

        // 通知 UI 游戏已暂停（不是结束）
        _gameStatus.value = GameStatus.IDLE

        return saved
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
        // 保存到 SharedPreferences
        return try {
            val prefs = android.content.ContextWrapper(null).getSharedPreferences("game_restore", android.content.Context.MODE_PRIVATE)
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
        val prefs = android.content.ContextWrapper(null).getSharedPreferences("game_restore", android.content.Context.MODE_PRIVATE)
        val roomId = prefs.getString("room_id", null)
        val timestamp = prefs.getLong("timestamp", 0)
        if (roomId == null || timestamp == 0L) return false

        // 检查是否在有效时间内 (24小时)
        val validDuration = 24 * 60 * 60 * 1000L
        return (System.currentTimeMillis() - timestamp) < validDuration
    }

    /**
     * 获取可恢复的游戏房间ID
     */
    fun getRestorableRoomId(): String? {
        val prefs = android.content.ContextWrapper(null).getSharedPreferences("game_restore", android.content.Context.MODE_PRIVATE)
        return prefs.getString("room_id", null)
    }

    /**
     * 清除恢复状态
     */
    fun clearRestoreState() {
        try {
            val prefs = android.content.ContextWrapper(null).getSharedPreferences("game_restore", android.content.Context.MODE_PRIVATE)
            prefs.edit().clear().apply()
            Log.d(TAG, "🗑️ [RESTORE] 清除恢复状态")
        } catch (e: Exception) {
            Log.w(TAG, "🗑️ [RESTORE] 清除恢复状态失败: ${e.message}")
        }
    }

    fun exitSpectatorMode() {
        _spectatorGame.value = null
    }

    fun listPendingGames() {
        Log.d(TAG, "[ListPendingGames] Sending request")
        webSocketClient.sendMessage(ClientMessage.ListPendingGames)
    }

    fun reconnect(gameId: String) {
        Log.d(TAG, "[Reconnect] Sending reconnect request for gameId=$gameId")
        webSocketClient.sendMessage(ClientMessage.Reconnect(gameId = gameId))
    }

    fun updateLocalGameAfterMove(
        board: Board,
        moveNumber: Int,
        lastMove: Point?,
        lastMovesHistory: List<Point>,
        moveNumbers: Map<Point, Int>,
        nextPlayer: Stone
    ) {
        _currentGame.value?.let { current ->
            _currentGame.value = current.copy(
                board = board,
                moveNumber = moveNumber,
                lastMove = lastMove,
                lastMovesHistory = lastMovesHistory,
                moveNumbers = moveNumbers,
                nextPlayer = nextPlayer
            )
        }
    }

    private fun startTurnTimer(remainingTime: Long, timeLimit: Int, isMyTurn: Boolean) {
        // Atomically cancel existing timer and get reference
        val existingJob = timerJob.getAndSet(null)
        existingJob?.cancel()
        Log.d(TAG, "startTurnTimer: cancelled existing job")

        // Update values FIRST before starting new timer
        _turnTimeLimit.value = timeLimit
        _turnTimeRemaining.value = remainingTime
        _isMyTurnTimer.value = isMyTurn
        Log.d(TAG, "startTurnTimer: set timeRemaining=$remainingTime, timeLimit=$timeLimit, isMyTurn=$isMyTurn")

        // Start new timer only if there's time remaining
        if (remainingTime > 0L) {
            val newJob = scope.launch {
                Log.d(TAG, "startTurnTimer: timer job started, scope.isActive=$isActive")
                try {
                    var remaining = remainingTime
                    val endTime = System.currentTimeMillis() + remaining
                    while (remaining > 0L && isActive) {
                        delay(100L)
                        remaining = (endTime - System.currentTimeMillis()).coerceAtLeast(0L)
                        _turnTimeRemaining.value = remaining
                        if (remaining % 1000 == 0L) {
                            Log.d(TAG, "startTurnTimer: timer tick, remaining=${remaining}ms")
                        }
                    }
                    // Timer finished - keep 0 as valid value
                    _turnTimeRemaining.value = 0L
                    Log.d(TAG, "startTurnTimer: timer finished, remaining=0")
                } catch (e: CancellationException) {
                    Log.d(TAG, "startTurnTimer: timer cancelled")
                    throw e
                }
            }
            timerJob.set(newJob)
            Log.d(TAG, "startTurnTimer: new job set")
        } else {
            Log.d(TAG, "startTurnTimer: no time remaining, timer not started")
        }
    }

    private fun stopTurnTimer() {
        // Atomically cancel and clear timer
        val existingJob = timerJob.getAndSet(null)
        existingJob?.cancel()
        _turnTimeRemaining.value = null  // Set to null to indicate no active timer
        _isMyTurnTimer.value = false
        Log.d(TAG, "stopTurnTimer: timer stopped, set to null")
    }

    private fun findNewMove(previousBoard: Board, newBoard: Board): Point? {
        val size = previousBoard.size
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (previousBoard.cells[y][x] == Stone.EMPTY &&
                    newBoard.cells[y][x] != Stone.EMPTY) {
                    return Point(x, y)
                }
            }
        }
        return null
    }

    private fun findOurMove(previousBoard: Board, newBoard: Board, ourColor: Stone): Point? {
        val size = previousBoard.size
        for (y in 0 until size) {
            for (x in 0 until size) {
                val prevStone = previousBoard.cells[y][x]
                val newStone = newBoard.cells[y][x]
                // 找到：旧棋盘上是空或对方棋子，新棋盘上是我们的棋子
                if (newStone == ourColor && prevStone != ourColor) {
                    return Point(x, y)
                }
            }
        }
        return null
    }

    /**
     * 在棋盘上检测赢家的连线（5个子）
     * @param board 最终的棋盘
     * @param winnerColor 赢家的颜色
     * @return 胜利连线上的5个点，如果没有找到则返回null
     */
    private fun findWinningLine(board: Board, winnerColor: Stone): List<Point>? {
        val directions = listOf(
            Pair(0, 1),    // 垂直
            Pair(1, 0),    // 水平
            Pair(1, 1),    // 对角线 /
            Pair(1, -1)    // 对角线 \
        )

        // 遍历棋盘上的所有位置
        for (y in 0 until board.size) {
            for (x in 0 until board.size) {
                if (board.getStone(Point(x, y)) != winnerColor) continue

                // 对于每个该颜色的子，检查四个方向
                for ((dx, dy) in directions) {
                    val line = mutableListOf(Point(x, y))
                    
                    // 向前方向检查
                    var cx = x + dx
                    var cy = y + dy
                    while (cx in 0 until board.size && cy in 0 until board.size &&
                           board.getStone(Point(cx, cy)) == winnerColor) {
                        line.add(Point(cx, cy))
                        cx += dx
                        cy += dy
                    }
                    
                    // 向后方向检查
                    cx = x - dx
                    cy = y - dy
                    while (cx in 0 until board.size && cy in 0 until board.size &&
                           board.getStone(Point(cx, cy)) == winnerColor) {
                        line.add(Point(cx, cy))
                        cx -= dx
                        cy -= dy
                    }
                    
                    // 如果找到5个或以上连续的子，返回前5个
                    if (line.size >= 5) {
                        return line.sortedWith(compareBy({ it.y }, { it.x })).take(5)
                    }
                }
            }
        }
        
        return null
    }

    fun setNickname(nickname: String, signature: String) {
        webSocketClient.sendMessage(ClientMessage.SetNickname(nickname = nickname, signature = signature))
    }

    fun enableNickname() {
        webSocketClient.sendMessage(ClientMessage.EnableNickname)
    }
}

