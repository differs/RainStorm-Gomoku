package com.gomoku.client.data.repository

import android.util.Log
import com.gomoku.client.crypto.CryptoService
import com.gomoku.client.data.dto.*
import com.gomoku.client.data.dto.GameStateWrapper
import com.gomoku.client.data.websocket.GomokuWebSocketClient
import com.gomoku.client.domain.model.*
import com.gomoku.client.domain.model.Point
import com.gomoku.client.presentation.viewmodel.events.GameEvent
import com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent
import com.gomoku.client.presentation.viewmodel.events.UiEvent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "GameNetworkRepository"
private const val DEFAULT_SERVER_URL = "ws://192.168.1.188:8765/ws"
private const val HANDSHAKE_TIMEOUT_MS = 10000L

/**
 * 游戏网络仓库
 *
 * 单一职责：管理所有与服务器的通信。
 *
 * 接管了原 [ConnectionManager] 的所有功能：
 * - WebSocket 连接管理
 * - 握手认证
 * - 连接状态事件
 */
@Singleton
class GameNetworkRepository @Inject constructor(
    private val webSocketClient: GomokuWebSocketClient,
    private val cryptoService: CryptoService,
    private val stateRepository: GameStateRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var serverUrl: String = ""
    private var isConnecting = false
    private var isReady = false
    private var playerId: String? = null

    /**
     * 连接事件流 (原 ConnectionManager.connectionEvents)
     */
    private val _connectionEvents = MutableSharedFlow<ConnectionEvent>(extraBufferCapacity = 4)
    val connectionEvents: SharedFlow<ConnectionEvent> = _connectionEvents.asSharedFlow()

    sealed class ConnectionEvent {
        data object Ready : ConnectionEvent()
        data object Disconnected : ConnectionEvent()
        data class Error(val message: String) : ConnectionEvent()
    }

    init {
        observeServerMessages()
        observeConnectionState()
    }

    // ========== 连接管理 ==========

    suspend fun connect(url: String = DEFAULT_SERVER_URL): Result<Unit> {
        Log.d(TAG, "connect: url=$url, isReady=$isReady")

        if (isReady) {
            return Result.success(Unit)
        }
        if (isConnecting) {
            return Result.failure(IllegalStateException("Already connecting"))
        }

        isConnecting = true
        serverUrl = url

        val connectResult = webSocketClient.connect(url)
        if (connectResult.isFailure) {
            isConnecting = false
            isReady = false
            return connectResult
        }

        val publicKey = cryptoService.getPublicKey()
            ?: run {
                isConnecting = false
                isReady = false
                return Result.failure(IllegalStateException("No key pair"))
            }

        val timestamp = System.currentTimeMillis()
        sendHandshake(publicKey, timestamp)

        return withTimeoutOrNull(HANDSHAKE_TIMEOUT_MS) {
            while (playerId == null && isConnecting) {
                delay(100)
            }

            if (playerId != null) {
                isReady = true
                isConnecting = false
                _connectionEvents.tryEmit(ConnectionEvent.Ready)
                Result.success(Unit)
            } else {
                isReady = false
                isConnecting = false
                disconnect()
                _connectionEvents.tryEmit(ConnectionEvent.Error("Handshake timeout"))
                Result.failure(Exception("Handshake timeout"))
            }
        } ?: run {
            isReady = false
            isConnecting = false
            disconnect()
            _connectionEvents.tryEmit(ConnectionEvent.Error("Handshake timeout"))
            Result.failure(Exception("Handshake timeout"))
        }
    }

    fun disconnect() {
        isReady = false
        isConnecting = false
        playerId = null
        webSocketClient.disconnect()
        _connectionEvents.tryEmit(ConnectionEvent.Disconnected)
    }

    suspend fun ensureConnected(): Result<Unit> {
        return if (isReady) {
            Result.success(Unit)
        } else {
            connect(serverUrl.ifBlank { DEFAULT_SERVER_URL })
        }
    }

    fun getConnectionStatus(): ConnectionStatus {
        return when {
            isReady -> ConnectionStatus.READY
            isConnecting -> ConnectionStatus.CONNECTING
            else -> ConnectionStatus.DISCONNECTED
        }
    }

    fun sendHandshake(publicKey: String, timestamp: Long) {
        webSocketClient.sendMessage(ClientMessage.Handshake(publicKey = publicKey, timestamp = timestamp))
    }

    // ========== 游戏操作 ==========

    fun quickMatch(variant: GameVariant) {
        if (webSocketClient.connectionState.value.status != ConnectionStatus.READY) {
            return
        }
        webSocketClient.sendMessage(ClientMessage.QuickMatch(variant = variant.toServerString()))
        stateRepository.updateGameStatus(GameStatus.MATCHMAKING)
    }

    fun cancelMatch() {
        webSocketClient.sendMessage(ClientMessage.CancelMatch)
        stateRepository.updateGameStatus(GameStatus.IDLE)
    }

    fun createRoom(variant: GameVariant) {
        webSocketClient.sendMessage(ClientMessage.CreateRoom(variant = variant.toServerString()))
    }

    fun joinRoom(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.JoinRoom(roomId = roomId))
    }

    fun watchRoom(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.WatchRoom(roomId = roomId))
    }

    suspend fun sendMove(roomId: String, x: Int, y: Int) {
        webSocketClient.sendMessage(ClientMessage.MakeMove(roomId = roomId, x = x, y = y))
    }

    suspend fun resign(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.Resign(roomId = roomId))
    }

    fun requestAdBonus() {
        webSocketClient.sendMessage(ClientMessage.RequestAdBonus)
    }

    fun getTurn(roomId: String) {
        webSocketClient.sendMessage(ClientMessage.GetTurn(roomId = roomId))
    }

    fun ping() {
        webSocketClient.sendMessage(ClientMessage.Ping())
    }

    fun requestReconnect(gameId: String) {
        webSocketClient.sendMessage(ClientMessage.Reconnect(gameId = gameId))
    }

    // ========== 查询操作 ==========

    fun requestPlayerStats(playerId: String? = null) {
        if (webSocketClient.connectionState.value.status == ConnectionStatus.READY) {
            webSocketClient.sendMessage(ClientMessage.GetStats(playerId = playerId))
        }
    }

    fun getLeaderboard(limit: Int? = null) {
        webSocketClient.sendMessage(ClientMessage.GetLeaderboard(limit = limit))
    }

    fun getGameHistory(playerId: String? = null, limit: Int? = null) {
        webSocketClient.sendMessage(ClientMessage.GetGameHistory(playerId = playerId, limit = limit))
    }

    // ========== 消息观察 ==========

    private fun observeServerMessages() {
        webSocketClient.serverMessages
            .onEach { message ->
                Log.d(TAG, "[WS] ${message.type}")
            }
            .catch { e ->
                Log.e(TAG, "Observer error: ${e.message}")
            }
            .launchIn(scope)

        // HandshakeOk
        webSocketClient.serverMessages
            .filterIsInstance<HandshakeOk>()
            .onEach { response ->
                playerId = response.yourId
                val player = Player(
                    id = response.yourId,
                    publicKey = "",
                    nickname = response.yourNickname ?: "",
                    elo = response.yourElo
                )
                stateRepository.updatePlayer(player)
                stateRepository.updateUserNickname(response.yourNickname ?: "")
                stateRepository.emitEvent(com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent.HandshakeComplete(response.yourId))
                requestPlayerStats()
            }
            .launchIn(scope)

        // StatsResponse
        webSocketClient.serverMessages
            .filterIsInstance<StatsResponse>()
            .onEach { stats ->
                val currentPlayer = stateRepository.player.value
                if (currentPlayer != null && stateRepository.gameStatus.value != GameStatus.GAME_OVER) {
                    stateRepository.updatePlayer(currentPlayer.copy(
                        elo = stats.elo,
                        wins = stats.wins,
                        losses = stats.losses,
                        draws = stats.draws,
                        streak = stats.streak,
                        maxStreak = stats.maxStreak,
                        rankName = stats.rankName,
                        country = stats.country
                    ))
                }
            }
            .launchIn(scope)

        // MatchFound
        webSocketClient.serverMessages
            .filterIsInstance<MatchFound>()
            .onEach { match ->
                val myColor = if (match.yourColor == "black") Stone.BLACK else Stone.WHITE
                val variant = GameVariant.fromString(match.rules)
                val opponentId = if (myColor == Stone.BLACK) match.playerWhite else match.playerBlack

                val gameRoom = GameRoom(
                    id = match.roomId,
                    playerBlack = match.playerBlack,
                    playerWhite = match.playerWhite,
                    board = Board(size = 15),
                    nextPlayer = Stone.BLACK,
                    moveNumber = 0,
                    lastMove = null,
                    rules = GameRules(boardSize = 15, variant = variant),
                    myColor = myColor,
                    opponentId = opponentId,
                    opponentElo = if (myColor == Stone.BLACK) match.playerWhiteElo else match.playerBlackElo,
                    opponentRankName = if (myColor == Stone.BLACK) match.playerWhiteRankName else match.playerBlackRankName,
                    opponentCountry = if (myColor == Stone.BLACK) match.playerWhiteCountry else match.playerBlackCountry,
                    moveNumbers = emptyMap(),
                    lastMovesHistory = emptyList()
                )

                stateRepository.updateCurrentGame(gameRoom)
                stateRepository.updateGameStatus(GameStatus.IN_PROGRESS)
            }
            .launchIn(scope)

        // GameStart
        webSocketClient.serverMessages
            .filterIsInstance<GameStart>()
            .onEach { start ->
                val boardSize = kotlin.math.sqrt(start.board.size.toDouble()).toInt()
                val board = Board.fromFlatList(start.board, boardSize)
                val myColor = Stone.fromString(start.yourColor)
                val nextPlayer = Stone.fromString(start.nextTurn)

                stateRepository.processGameStart(
                    roomId = start.roomId,
                    board = board,
                    myColor = myColor,
                    nextPlayer = nextPlayer,
                    opponentId = start.opponentId,
                    opponentElo = 1000,
                    opponentRankName = "Opponent",
                    opponentCountry = null,
                    variant = GameVariant.FREESTYLE
                )
            }
            .launchIn(scope)

        // YourTurn
        webSocketClient.serverMessages
            .filterIsInstance<YourTurn>()
            .onEach { turn ->
                stateRepository.processYourTurn(
                    moveNumber = turn.moveNumber,
                    yourColor = turn.yourColor,
                    remainingTime = turn.remainingTime.toLong(),
                    timeLimit = turn.timeLimit
                )
            }
            .launchIn(scope)

        // OpponentMoved
        webSocketClient.serverMessages
            .filterIsInstance<OpponentMoved>()
            .onEach { moved ->
                val board = Board.fromFlatList(moved.board, 15)
                val nextPlayer = Stone.fromString(moved.nextTurn)

                stateRepository.processOpponentMoved(
                    board = board,
                    x = moved.x,
                    y = moved.y,
                    moveNumber = moved.moveNumber,
                    nextTurn = nextPlayer,
                    moveTime = moved.moveTime.toInt(),
                    winner = moved.winner
                )
            }
            .launchIn(scope)

        // GameOver
        webSocketClient.serverMessages
            .filterIsInstance<GameOver>()
            .onEach { over ->
                val finalBoardIntList = over.finalBoard.map { it.toInt() }
                val finalBoard = Board.fromFlatList(finalBoardIntList, 15)

                val winningLine = if (over.winningLine != null && over.winningLine.size >= 4) {
                    calculateWinningLine(over.winningLine)
                } else {
                    null
                }

                stateRepository.processGameOver(
                    winner = over.winner,
                    finalBoard = finalBoard,
                    baseChange = over.baseChange,
                    bonusChange = over.bonus,
                    eloBefore = over.eloBefore,
                    eloAfter = over.eloAfter,
                    winningLine = winningLine
                )
            }
            .launchIn(scope)

        // MatchmakingUpdate
        webSocketClient.serverMessages
            .filterIsInstance<MatchmakingUpdate>()
            .onEach { msg ->
                stateRepository.updateMatchmakingState(
                    stateRepository.matchmakingState.value.copy(
                        status = when (msg.status) {
                            "searching" -> MatchmakingStatus.SEARCHING
                            "found" -> MatchmakingStatus.FOUND
                            "cancelled" -> MatchmakingStatus.CANCELLED
                            else -> MatchmakingStatus.IDLE
                        },
                        waitTimeSeconds = msg.queueSize,
                        estimatedWait = msg.estimatedWait ?: 0
                    )
                )
            }
            .launchIn(scope)

        // PendingGames
        webSocketClient.serverMessages
            .filterIsInstance<ListPendingGamesResponse>()
            .onEach { response ->
                stateRepository.emitEvent(UiEvent.ShowPendingGames(response.games))
            }
            .launchIn(scope)

        // SpectatorGameStart
        webSocketClient.serverMessages
            .filterIsInstance<SpectatorGameStart>()
            .onEach { start ->
                val board = Board.fromFlatList(start.board, 15)
                val nextPlayer = Stone.fromString(start.nextTurn)
                val winner = start.winner?.let { Stone.fromString(it) }

                val spectatorGame = SpectatorGameRoom(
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

                stateRepository.updateSpectatorGame(spectatorGame)
                stateRepository.emitEvent(OnlineGameEvent.EnterSpectatorMode(spectatorGame))
            }
            .launchIn(scope)

        // Error messages
        webSocketClient.serverMessages
            .filterIsInstance<ErrorMessage>()
            .onEach { error ->
                Log.w(TAG, "Error from server: code=${error.code}, message=${error.message}")

                val currentStatus = stateRepository.gameStatus.value
                val matchmakingStatus = stateRepository.matchmakingState.value.status

                // Don't disconnect if we're in an active game
                if (currentStatus == GameStatus.IN_PROGRESS) {
                    stateRepository.emitEvent(UiEvent.ShowError(error.message))
                    return@onEach
                }

                // 403 "Room is full" during SEARCHING is normal
                if (matchmakingStatus == MatchmakingStatus.SEARCHING &&
                    error.code == 403 &&
                    error.message.contains("full", ignoreCase = true)) {
                    Log.w(TAG, "Room full during matchmaking, ignoring")
                    return@onEach
                }

                // Handle specific errors
                val needsReconnect = when {
                    error.message.contains("player", ignoreCase = true) ||
                    error.message.contains("handshake", ignoreCase = true) ||
                    error.message.contains("auth", ignoreCase = true) ||
                    error.code == 403 || error.code == 500 -> true
                    else -> false
                }

                if (needsReconnect) {
                    stateRepository.updateMatchmakingState(
                        stateRepository.matchmakingState.value.copy(
                            status = MatchmakingStatus.IDLE,
                            errorMessage = error.message
                        )
                    )
                    disconnect()
                }
            }
            .launchIn(scope)

        // NicknameSet
        webSocketClient.serverMessages
            .filterIsInstance<NicknameSet>()
            .onEach { response ->
                Log.d(TAG, "NicknameSet: success=${response.success}")
                if (response.success && response.nickname != null) {
                    stateRepository.updateUserNickname(response.nickname)
                }
            }
            .launchIn(scope)

        // AdBonusApplied
        webSocketClient.serverMessages
            .filterIsInstance<AdBonusApplied>()
            .onEach { bonus ->
                Log.d(TAG, "AdBonusApplied: bonus=${bonus.bonus}")
                stateRepository.updatePlayer(
                    stateRepository.player.value?.copy(elo = bonus.eloAfter)
                )
                requestPlayerStats()
            }
            .launchIn(scope)

        // SpectatorJoined
        webSocketClient.serverMessages
            .filterIsInstance<SpectatorJoined>()
            .onEach { joined ->
                Log.d(TAG, "SpectatorJoined: roomId=${joined.roomId}, count=${joined.spectatorCount}")
            }
            .launchIn(scope)

        // SpectatorGameOver
        webSocketClient.serverMessages
            .filterIsInstance<SpectatorGameOver>()
            .onEach { over ->
                Log.d(TAG, "SpectatorGameOver: roomId=${over.roomId}")
                stateRepository.spectatorGame.value?.let { current ->
                    val board = Board.fromFlatList(over.finalBoard, 15)
                    val winner = Stone.fromString(over.winner)
                    stateRepository.updateSpectatorGame(
                        current.copy(board = board, gameOver = true, winner = winner)
                    )
                }
            }
            .launchIn(scope)

        // GameStateMessage
        webSocketClient.serverMessages
            .filterIsInstance<GameStateMessage>()
            .onEach { state ->
                Log.d(TAG, "GameStateMessage: moveNumber=${state.moveNumber}")
                val currentStatus = stateRepository.gameStatus.value

                if (currentStatus == GameStatus.IN_PROGRESS) {
                    // Queue for processing when not in active game
                    Log.d(TAG, "  [QUEUED] 游戏进行中，等待处理")
                    return@onEach
                }

                // Reconnect scenario - apply state
                val boardSize = kotlin.math.sqrt(state.board.size.toDouble()).toInt()
                val board = Board.fromFlatList(state.board, boardSize)
                val nextPlayer = when (state.nextPlayer) {
                    1 -> Stone.BLACK
                    2 -> Stone.WHITE
                    else -> Stone.EMPTY
                }

                stateRepository.currentGame.value?.let { current ->
                    if (current.outcome != null) return@let

                    val dtoLastMove = state.getLastMovePoint()
                    val newLastMove = dtoLastMove?.let { Point(it.x, it.y) }
                    val newHistory = if (newLastMove != null) {
                        (current.lastMovesHistory + newLastMove).takeLast(2)
                    } else {
                        current.lastMovesHistory
                    }

                    val newOutcome = if (state.gameOver) {
                        when (state.winner) {
                            "black" -> if (current.myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                            "white" -> if (current.myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                            "draw" -> GameOutcome.DRAW
                            else -> null
                        }
                    } else null

                    stateRepository.updateCurrentGame(
                        current.copy(
                            board = board,
                            nextPlayer = nextPlayer,
                            moveNumber = state.moveNumber,
                            lastMove = newLastMove,
                            lastMovesHistory = newHistory,
                            outcome = newOutcome
                        )
                    )

                    if (newOutcome != null) {
                        stateRepository.updateGameStatus(GameStatus.GAME_OVER)
                    }
                }
            }
            .launchIn(scope)

        // ReconnectResponse
        webSocketClient.serverMessages
            .filterIsInstance<ReconnectResponse>()
            .onEach { response ->
                Log.d(TAG, "ReconnectResponse: gameId=${response.gameId}")
                response.gameState?.let { state ->
                    when (state) {
                        is GameStateWrapper.GameStartState -> {
                            val board = Board.fromFlatList(state.board, 15)
                            val myColor = Stone.fromString(state.yourColor)
                            val nextPlayer = Stone.fromString(state.nextTurn)

                            val newMoveNumbers = mutableMapOf<Point, Int>()
                            var moveNum = 1
                            for (y in 0 until 15) {
                                for (x in 0 until 15) {
                                    if (board.cells[y][x] != Stone.EMPTY) {
                                        newMoveNumbers[Point(x, y)] = moveNum++
                                    }
                                }
                            }

                            stateRepository.updateCurrentGame(
                                GameRoom(
                                    id = state.roomId,
                                    playerBlack = "",
                                    playerWhite = "",
                                    board = board,
                                    nextPlayer = nextPlayer,
                                    moveNumber = board.cells.flatten().count { it != Stone.EMPTY },
                                    lastMove = null,
                                    rules = GameRules(variant = GameVariant.FREESTYLE),
                                    myColor = myColor,
                                    opponentId = state.opponentId,
                                    opponentElo = 0,
                                    opponentRankName = "",
                                    opponentCountry = null,
                                    moveNumbers = newMoveNumbers
                                )
                            )
                            stateRepository.updateGameStatus(GameStatus.IN_PROGRESS)
                            stateRepository.updateMatchmakingState(
                                stateRepository.matchmakingState.value.copy(status = MatchmakingStatus.FOUND)
                            )
                            stateRepository.restoreTimerStateForReconnect()
                        }
                        is GameStateWrapper.GameOverState -> {
                            val boardSize = kotlin.math.sqrt(state.finalBoard.size.toDouble()).toInt()
                            val board = Board.fromFlatList(state.finalBoard, boardSize)
                            val myColor = stateRepository.currentGame.value?.myColor ?: Stone.BLACK

                            val outcome = when (state.winner.lowercase()) {
                                "black" -> if (myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                                "white" -> if (myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                                else -> GameOutcome.DRAW
                            }

                            stateRepository.currentGame.value?.let { current ->
                                stateRepository.updateCurrentGame(
                                    current.copy(
                                        board = board,
                                        outcome = outcome,
                                        finalEloChanges = Pair(state.newEloBlack, state.newEloWhite)
                                    )
                                )
                            }
                            stateRepository.updateGameStatus(GameStatus.GAME_OVER)
                        }
                    }
                }
            }
            .launchIn(scope)
    }

    private fun observeConnectionState() {
        webSocketClient.connectionState
            .onEach { state ->
                stateRepository.updateConnectionState(state)

                when (state.status) {
                    ConnectionStatus.DISCONNECTED -> {
                        Log.d(TAG, "Disconnected")
                    }
                    ConnectionStatus.READY -> {
                        if (stateRepository.gameStatus.value == GameStatus.IN_PROGRESS) {
                            stateRepository.currentGame.value?.id?.let { gameId ->
                                requestReconnect(gameId)
                            }
                        }
                    }
                    else -> {}
                }
            }
            .launchIn(scope)
    }

    private fun calculateWinningLine(line: List<Int>): List<Point>? {
        if (line.size < 4) return null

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
        return points
    }

    fun close() {
        scope.cancel()
        Log.d(TAG, "GameNetworkRepository closed")
    }
}
