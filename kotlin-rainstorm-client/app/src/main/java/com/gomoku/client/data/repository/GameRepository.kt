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
                if (message.type == "handshake_ok") {
                    Log.d(TAG, "    This is a handshake_ok message!")
                }
            }
            .launchIn(scope)

        // Handle error messages - reset handshake state
        webSocketClient.serverMessages
            .filterIsInstance<ErrorMessage>()
            .onEach { error ->
                Log.w(TAG, "Error message received: code=${error.code}, message=${error.message}")
                
                // Reset handshake state on errors that indicate authentication issues
                when {
                    error.message.contains("player", ignoreCase = true) ||
                    error.message.contains("Player", ignoreCase = true) ||
                    error.message.contains("handshake", ignoreCase = true) ||
                    error.message.contains("auth", ignoreCase = true) ||
                    error.code == 500 -> {
                        Log.w(TAG, "Resetting handshake state due to error: ${error.message}")
                        _matchmakingState.value = _matchmakingState.value.copy(
                            isHandshakeComplete = false,
                            status = MatchmakingStatus.IDLE,
                            errorMessage = error.message
                        )
                        // Disconnect to trigger re-handshake
                        webSocketClient.disconnect()
                    }
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<HandshakeOk>()
            .onEach { response ->
                Log.d(TAG, "=== [REPO] Received HandshakeOk from server ===")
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
                _matchmakingState.value = _matchmakingState.value.copy(isHandshakeComplete = true)
                Log.d(TAG, "  Handshake complete, isHandshakeComplete=true")
                Log.d(TAG, "  _player.value set, about to emit to flow...")
                val emitted = _handshakeOk.tryEmit(response)
                Log.d(TAG, "=== [REPO] HandshakeOk tryEmit result: $emitted ===")
                if (emitted) {
                    Log.d(TAG, "  Flow subscribers should now receive this event")
                } else {
                    Log.e(TAG, "  FAILED to emit to flow! This might explain the timeout!")
                }
                // Request player stats after handshake
                requestPlayerStats()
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
                Log.d(TAG, "YourTurn: roomId=${turn.roomId}, moveNumber=${turn.moveNumber}, timeLimit=${turn.timeLimit}, remainingTime=${turn.remainingTime}")
                _currentGame.value?.let { current ->
                    // YourTurn 只是告诉我们该我们下了，棋盘已经是更新后的状态
                    // 我们下的棋已经在发送时记录了，所以这里只更新 nextPlayer
                    // 如果我们有 winningLine（赢了），保留它，游戏应该结束了
                    _currentGame.value = current.copy(
                        nextPlayer = Stone.fromString(turn.yourColor),
                        moveNumber = turn.moveNumber
                        // winningLine 保持不变
                    )
                    Log.d(TAG, "YourTurn updated: nextPlayer=${current.nextPlayer}, hasWinningLine=${current.winningLine != null}")
                    // Start countdown timer for our turn (convert seconds to milliseconds)
                    startTurnTimer(turn.remainingTime.toLong() * 1000L, turn.timeLimit, isMyTurn = true)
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
                _currentGame.value?.let { current ->
                    val board = Board.fromFlatList(moved.board, 15)
                    val nextPlayer = Stone.fromString(moved.nextTurn)
                    val lastMovePoint = Point(moved.x, moved.y)
                    val newHistory = (current.lastMovesHistory + lastMovePoint).takeLast(2)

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

                    _currentGame.value = current.copy(
                        board = board,
                        nextPlayer = nextPlayer,
                        moveNumber = moved.moveNumber,
                        lastMove = lastMovePoint,
                        moveNumbers = current.moveNumbers + (lastMovePoint to moved.moveNumber),
                        lastMovesHistory = newHistory,
                        outcome = null,
                        winningLine = winningLine
                    )

                    // NOTE: Do NOT start timer here - wait for YourTurn event
                    // to get the correct remaining time. Starting a full timer causes
                    // the time to jump from ~55s to 60s after opponent moves.

                    // Check if game is over
                    moved.winner?.let { winner ->
                        Log.d(TAG, "  OpponentMoved: game over detected, winner=$winner, myColor=${current.myColor}")
                        val gameOutcome = when (winner) {
                            "black" -> {
                                val outcome = if (current.myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                                Log.d(TAG, "  Winner=black, myColor=${current.myColor} -> $outcome")
                                outcome
                            }
                            "white" -> {
                                val outcome = if (current.myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                                Log.d(TAG, "  Winner=white, myColor=${current.myColor} -> $outcome")
                                outcome
                            }
                            "draw" -> {
                                Log.d(TAG, "  Result=draw")
                                GameOutcome.DRAW
                            }
                            else -> null
                        }

                        _currentGame.value = _currentGame.value?.copy(outcome = gameOutcome)
                        if (gameOutcome != null) {
                            Log.d(TAG, "Setting gameStatus to GAME_OVER from OpponentMoved")
                            _gameStatus.value = GameStatus.GAME_OVER
                            // Stop timer when game is over
                            stopTurnTimer()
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
                Log.d(TAG, "GameStateMessage: moveNumber=${state.moveNumber}, nextPlayer=${state.nextPlayer}, boardSize=${state.board.size}")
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
                    Log.d(TAG, "  Board parsed: black=$blackCount, white=$whiteCount, lastMove=${state.lastMove}")

                    val nextPlayer = when (state.nextPlayer) {
                        1 -> Stone.BLACK
                        2 -> Stone.WHITE
                        else -> Stone.EMPTY
                    }
                    val dtoLastMove = state.getLastMovePoint()
                    val newLastMove = dtoLastMove?.let { Point(it.x, it.y) }
                    
                    // 对手刚下了一手棋（从他们的视角看，他们刚下完）
                    // 所以 lastMove 是对手的棋
                    val newHistory = if (newLastMove != null) {
                        (current.lastMovesHistory + newLastMove).takeLast(2)
                    } else {
                        current.lastMovesHistory
                    }
                    
                    val newMoveNumbers = if (newLastMove != null && !current.moveNumbers.containsKey(newLastMove)) {
                        Log.d(TAG, "  GameState: adding opponent move")
                        current.moveNumbers + (newLastMove to state.moveNumber)
                    } else {
                        current.moveNumbers
                    }
                    Log.d(TAG, "  GameState: newMoveNumbers.size=${newMoveNumbers.size}")

                    val newOutcome = if (state.gameOver) {
                        Log.d(TAG, "  GameState: gameOver=true, winner=${state.winner}, myColor=${current.myColor}")
                        when (state.winner) {
                            "black" -> {
                                val outcome = if (current.myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                                Log.d(TAG, "  Winner=black, myColor=${current.myColor} -> $outcome")
                                outcome
                            }
                            "white" -> {
                                val outcome = if (current.myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                                Log.d(TAG, "  Winner=white, myColor=${current.myColor} -> $outcome")
                                outcome
                            }
                            "draw" -> {
                                Log.d(TAG, "  Result=draw")
                                GameOutcome.DRAW
                            }
                            else -> {
                                Log.d(TAG, "  Unknown winner=${state.winner}, treating as null")
                                null
                            }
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
                        // winningLine 保持不变 unless game is over with winner
                        winningLine = if (newOutcome != null) {
                            // Calculate winning line if game is over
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
                    Log.d(TAG, "  Updated board from server, isMyTurn=${nextPlayer == current.myColor}, gameOver=${newOutcome != null}")

                    if (newOutcome != null) {
                        Log.d(TAG, "  Game over detected from game_state, outcome=$newOutcome")
                        _gameStatus.value = GameStatus.GAME_OVER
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
                _currentGame.value = currentGame.copy(
                    board = finalBoard,
                    outcome = playerOutcome,
                    finalEloChanges = Pair(over.eloBefore, over.eloAfter),
                    eloChange = totalChange,
                    adBonusUsed = over.bonus > 0,
                    adBonus = over.bonus
                )
                _player.value = _player.value?.copy(elo = over.eloAfter)
                _gameStatus.value = GameStatus.GAME_OVER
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

                            // Log board data sample
                            val nonEmptyCount = state.board.count { it != 0 }
                            Log.d(TAG, "  board non-empty cells: $nonEmptyCount")
                            if (state.board.isNotEmpty()) {
                                Log.d(TAG, "  board[0..10]: ${state.board.take(10)}")
                            }

                             try {
                                val boardSize = kotlin.math.sqrt(state.board.size.toDouble()).toInt()
                                Log.d(TAG, "  calculated boardSize: $boardSize")
                                val board = Board.fromFlatList(state.board, boardSize)
                                Log.d(TAG, "  board created successfully")
                                Log.d(TAG, "  board cells[0]: ${board.cells[0].take(5)}")

                                val myColor = Stone.fromString(state.yourColor)
                                val nextPlayer = Stone.fromString(state.nextTurn)
                                Log.d(TAG, "  myColor: $myColor, opponentColor derived from myColor, nextTurn: $nextPlayer")

                                val newMoveNumbers = mutableMapOf<Point, Int>()
                                var moveNum = 1
                                for (y in 0 until boardSize) {
                                    for (x in 0 until boardSize) {
                                        val stone = board.cells[y][x]
                                        if (stone != Stone.EMPTY) {
                                            val point = Point(x, y)
                                            newMoveNumbers[point] = moveNum++
                                        }
                                    }
                                }
                                Log.d(TAG, "  moveNumbers count: ${newMoveNumbers.size}")

                                _currentGame.value = GameRoom(
                                    id = state.roomId,
                                    playerBlack = "",
                                    playerWhite = "",
                                    board = board,
                                    nextPlayer = nextPlayer,
                                    moveNumber = state.board.count { it != 0 }.toInt(),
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
                
                // Reset handshake state when disconnected
                if (state.status == ConnectionStatus.DISCONNECTED) {
                    Log.d(TAG, "Connection disconnected, resetting isHandshakeComplete=false")
                    _matchmakingState.value = _matchmakingState.value.copy(
                        isHandshakeComplete = false,
                        status = MatchmakingStatus.IDLE
                    )
                }
            }
            .launchIn(scope)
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

    fun createRoom(variant: String) {
        webSocketClient.sendMessage(ClientMessage.CreateRoom(variant = variant))
    }

    fun joinRoom(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.JoinRoom(roomId = roomId))
    }

    fun quickMatch(variant: GameVariant) {
        val currentState = _matchmakingState.value
        
        Log.d(TAG, "quickMatch: isHandshakeComplete=${currentState.isHandshakeComplete}")
        
        // Check if handshake is complete before sending match request
        if (!currentState.isHandshakeComplete) {
            Log.w(TAG, "quickMatch: handshake not complete, waiting for connection...")
            
            _matchmakingState.value = currentState.copy(
                status = MatchmakingStatus.IDLE,
                errorMessage = "Connecting... please wait"
            )
            return
        }
        
        // Handshake complete, proceed with matching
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

