package com.gomoku.client.data.repository

import com.gomoku.client.crypto.CryptoService
import com.gomoku.client.crypto.KeyNotAuthenticatedException
import com.gomoku.client.data.dto.*
import com.gomoku.client.data.websocket.GomokuWebSocketClient
import com.gomoku.client.domain.model.*
import com.gomoku.client.domain.model.Point
import com.gomoku.client.presentation.viewmodel.events.GameEvent
import com.gomoku.client.presentation.viewmodel.events.OnlineGameEvent
import com.gomoku.client.presentation.viewmodel.events.UiEvent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "Network"
private const val DEFAULT_SERVER_URL = "ws://107.172.252.250:8765/ws"
private const val HANDSHAKE_TIMEOUT_MS = 10000L

/**
 * 用户同意状态
 * 在用户同意隐私政策后设置为 true
 */
@Volatile
var hasUserConsent: Boolean = false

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
     * 连接事件流
     */
    private val _connectionEvents = MutableSharedFlow<ConnectionEvent>(extraBufferCapacity = 4)
    val connectionEvents: SharedFlow<ConnectionEvent> = _connectionEvents.asSharedFlow()

    sealed class ConnectionEvent {
        data object Ready : ConnectionEvent()
        data object Disconnected : ConnectionEvent()
        data class Error(val message: String) : ConnectionEvent()
        /** 需要用户认证 */
        data object AuthRequired : ConnectionEvent()
    }

    init {
        Timber.tag(TAG).d("GameNetworkRepository initialized")
        observeServerMessages()
        observeConnectionState()
        observeReconnectEvents()
    }

    // ========== 连接管理 ==========

    suspend fun connect(url: String = DEFAULT_SERVER_URL): Result<Unit> {
        Timber.tag(TAG).d("connect() called, url=$url")
        
        // 检查用户是否已同意隐私政策
        if (!hasUserConsent) {
            Timber.tag(TAG).w("User consent not given, blocking network connection")
            return Result.failure(SecurityException("User consent required before connecting to network"))
        }

        if (isConnecting && !isReady) {
            isConnecting = false
            isReady = false
        }

        if (isReady) {
            return Result.success(Unit)
        }
        if (isConnecting) {
            return Result.failure(IllegalStateException("Already connecting"))
        }

        isConnecting = true
        serverUrl = url

        // 如果没有密钥对，生成新的
        if (!cryptoService.hasKeyPair()) {
            Timber.tag(TAG).d("No key pair, generating new one...")
            val generateResult = cryptoService.generateKeyPair()
            when (generateResult) {
                is com.gomoku.client.crypto.KeyPairResult.Success -> {
                    Timber.tag(TAG).d("Key pair generated")
                }
                is com.gomoku.client.crypto.KeyPairResult.Error -> {
                    Timber.tag(TAG).e("Key generation failed: ${generateResult.message}")
                    isConnecting = false
                    isReady = false
                    return Result.failure(IllegalStateException(generateResult.message))
                }
            }
        }

        // 尝试获取公钥，如果未认证会抛出异常
        val publicKey = try {
            cryptoService.getPublicKey()
        } catch (e: KeyNotAuthenticatedException) {
            Timber.tag(TAG).w("Authentication required for handshake")
            isConnecting = false
            isReady = false
            _connectionEvents.tryEmit(ConnectionEvent.AuthRequired)
            return Result.failure(IllegalStateException("Authentication required"))
        }

        // 建立 WebSocket 连接
        val connectResult = webSocketClient.connect(url)
        if (connectResult.isFailure) {
            isConnecting = false
            isReady = false
            return connectResult
        }

        // 发送握手
        if (publicKey == null) {
            Timber.tag(TAG).e("❌ publicKey is null, cannot send handshake!")
            isConnecting = false
            isReady = false
            return Result.failure(IllegalStateException("Public key is null"))
        }
        val timestamp = System.currentTimeMillis()
        Timber.tag(TAG).d("Sending handshake... publicKey=${publicKey.take(20)}")
        sendHandshake(publicKey, timestamp)

        // 等待握手完成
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
        webSocketClient.setHandshakeComplete(false)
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

    // ========== 消息发送 ==========

    fun sendHandshake(publicKey: String, timestamp: Long) {
        Timber.tag(TAG).d("📤 sendHandshake: pubKey=${publicKey.take(20)}..., ts=$timestamp")
        webSocketClient.sendMessage(ClientMessage.Handshake(publicKey = publicKey, timestamp = timestamp))
    }

    fun quickMatch(variant: GameVariant) {
        // 检查连接是否就绪（握手完成）
        if (!isReady) {
            Timber.tag(TAG).w("⚠️ quickMatch: not ready, isReady=$isReady, status=${webSocketClient.connectionState.value.status}")
            return
        }
        Timber.tag(TAG).d("🎮 quickMatch: variant=$variant")
        webSocketClient.sendMessage(ClientMessage.QuickMatch(variant = variant.toServerString()))
        stateRepository.updateGameStatus(GameStatus.MATCHMAKING)
    }

    fun cancelMatch() {
        Timber.tag(TAG).d("🎮 cancelMatch")
        webSocketClient.sendMessage(ClientMessage.CancelMatch)
        stateRepository.updateGameStatus(GameStatus.IDLE)
    }

    fun createRoom(variant: GameVariant) {
        Timber.tag(TAG).d("🏠 createRoom: variant=$variant")
        webSocketClient.sendMessage(ClientMessage.CreateRoom(variant = variant.toServerString()))
    }

    fun joinRoom(roomId: String) {
        Timber.tag(TAG).d("🚪 joinRoom: roomId=$roomId")
        webSocketClient.sendMessage(ClientMessage.JoinRoom(roomId = roomId))
    }

    fun sendMove(x: Int, y: Int) {
        val game = stateRepository.currentGame.value
        Timber.tag(TAG).d("🎳 sendMove: x=$x, y=$y, gameId=${game?.id}, moveNumber=${game?.moveNumber}")
        webSocketClient.sendMessage(ClientMessage.MakeMove(
            roomId = game?.id ?: "",
            x = x,
            y = y
        ))
    }

    fun resign() {
        Timber.tag(TAG).d("🏳️ resign")
        webSocketClient.sendMessage(ClientMessage.Resign(
            roomId = stateRepository.currentGame.value?.id ?: ""
        ))
    }

    fun getGameHistory(playerId: String? = null, limit: Int? = null) {
        Timber.tag(TAG).d("📜 getGameHistory: playerId=$playerId, limit=$limit")
        webSocketClient.sendMessage(ClientMessage.GetGameHistory(playerId = playerId, limit = limit))
    }

    fun getLeaderboard(limit: Int? = null) {
        Timber.tag(TAG).d("🏆 getLeaderboard: limit=$limit")
        webSocketClient.sendMessage(ClientMessage.GetLeaderboard(limit = limit))
    }

    fun watchRoom(roomId: String) {
        Timber.tag(TAG).d("👁️ watchRoom: roomId=$roomId")
        webSocketClient.sendMessage(ClientMessage.WatchRoom(roomId = roomId))
    }

    fun reconnect(gameId: String) {
        Timber.tag(TAG).d("🔄 reconnect: gameId=$gameId")
        webSocketClient.sendMessage(ClientMessage.Reconnect(gameId = gameId))
    }

    fun listPendingGames() {
        Timber.tag(TAG).d("📋 listPendingGames: Sending ListPendingGames message")
        webSocketClient.sendMessage(ClientMessage.ListPendingGames)
    }

    fun requestPlayerStats() {
        Timber.tag(TAG).d("📊 requestPlayerStats")
        webSocketClient.sendMessage(ClientMessage.GetStats())
    }

    fun requestAdBonus() {
        Timber.tag(TAG).d("🎁 requestAdBonus")
        webSocketClient.sendMessage(ClientMessage.RequestAdBonus)
    }

    // ========== 消息观察 ==========

    private fun observeServerMessages() {
        Timber.tag(TAG).d("⏺ observeServerMessages")
        webSocketClient.serverMessages
            .onEach { message ->
                Timber.tag(TAG).d("📥 RECEIVED: type=${message.type}, class=${message::class.simpleName}")

                when (message) {
                    is HandshakeOk -> {
                        Timber.tag(TAG).d("✅ HandshakeOk: id=${message.yourId}, elo=${message.yourElo}")
                        // 设置握手完成标志
                        webSocketClient.setHandshakeComplete(true)
                        playerId = message.yourId
                        val player = Player(
                            id = message.yourId,
                            publicKey = "",
                            nickname = message.yourNickname ?: "",
                            elo = message.yourElo
                        )
                        stateRepository.updatePlayer(player)
                        stateRepository.updateUserNickname(message.yourNickname ?: "")
                        stateRepository.emitEvent(OnlineGameEvent.HandshakeComplete(message.yourId))
                        requestPlayerStats()
                    }

                    is StatsResponse -> {
                        Timber.tag(TAG).d("📊 StatsResponse: elo=${message.elo}, wins=${message.wins}, losses=${message.losses}, country=${message.country}")
                        val player = stateRepository.player.value
                        if (player != null) {
                            stateRepository.updatePlayer(player.copy(
                                elo = message.elo,
                                wins = message.wins,
                                losses = message.losses,
                                draws = message.draws,
                                streak = message.streak,
                                rankName = message.rankName,
                                country = message.country
                            ))
                        }
                    }

                    is GameState -> {
                        Timber.tag(TAG).d("🎮 GameState: roomId=${message.roomId}, status=${message.status}, moveNumber=${message.moveNumber}")
                        Timber.tag(TAG).d("🎮 GameState details: yourColor=${message.yourColor}, opponentId=${message.opponentId}, opponentNickname=${message.opponentNickname}")
                        val boardSize = kotlin.math.sqrt(message.board.size.toDouble()).toInt()
                        val board = Board.fromFlatList(message.board, boardSize)
                        val myColor = Stone.fromString(message.yourColor)
                        val nextPlayer = message.nextTurn?.let { Stone.fromString(it) }

                        // Convert List<Int> to Map<Point, Int>
                        val moveNumbersMap = message.moveNumbers.mapIndexedNotNull { index, moveNum ->
                            if (moveNum > 0) {
                                val x = index % boardSize
                                val y = index / boardSize
                                Point(x, y) to moveNum
                            } else null
                        }.toMap()

                        when (message.status) {
                            "waiting" -> {
                                // Match found, waiting for game to start
                                Timber.tag(TAG).d("🎮 GameState: match found, waiting for start")
                            }
                            "in_progress" -> {
                                // Game in progress - update state
                                // 检查是否有实际着法（moveNumbers中是否有非0值）
                                val hasMoves = message.moveNumbers.any { it > 0 }
                                
                                // 检查 opponentId 是否有效（不能等于自己的 playerId）
                                val isValidOpponent = message.opponentId != playerId
                                Timber.tag(TAG).d("🎮 in_progress: hasMoves=$hasMoves, moveNumber=${message.moveNumber}, playerId=$playerId, opponentId=${message.opponentId}, isValidOpponent=$isValidOpponent")
                                
                                if (hasMoves && isValidOpponent) {
                                    // Restore or initial game state
                                    Timber.tag(TAG).d("🎮 restoreGameFromReconnect: opponentNickname=${message.opponentNickname}, opponentElo=${message.opponentElo}")
                                    stateRepository.restoreGameFromReconnect(
                                        roomId = message.roomId,
                                        board = board,
                                        myColor = myColor,
                                        nextPlayer = nextPlayer!!,
                                        opponentId = message.opponentId,
                                        opponentColor = Stone.fromString(message.opponentColor),
                                        moveNumber = message.moveNumber,
                                        opponentElo = message.opponentElo,
                                        opponentCountry = message.opponentCountry,
                                        opponentNickname = message.opponentNickname,
                                        opponentRankName = message.opponentRankName,
                                        moveNumbers = moveNumbersMap
                                    )
                                } else {
                                    // New game start
                                    Timber.tag(TAG).d("🎮 New game start: roomId=${message.roomId}, myColor=${myColor}, moveNumber=${message.moveNumber}")
                                    Timber.tag(TAG).d("🎮 Timer: timeLimit=${message.timeLimit}, remainingTime=${message.remainingTime}, canMove=${message.canMove}")
                                    Timber.tag(TAG).d("🎮 Opponent: nickname=${message.opponentNickname}, rank=${message.opponentRankName}")
                                    stateRepository.processGameStart(
                                        roomId = message.roomId,
                                        board = board,
                                        myColor = myColor,
                                        nextPlayer = nextPlayer!!,
                                        opponentId = message.opponentId,
                                        opponentElo = message.opponentElo,
                                        opponentNickname = message.opponentNickname,
                                        opponentRankName = message.opponentRankName,
                                        opponentCountry = message.opponentCountry,
                                        variant = GameVariant.FREESTYLE,
                                        moveNumbers = moveNumbersMap
                                    )
                                }

                                // Update turn timer if available
                                if (message.timeLimit != null && message.remainingTime != null) {
                                    Timber.tag(TAG).d("⏱️ Timer update: limit=${message.timeLimit}s, remaining=${message.remainingTime}s, isMyTurn=${message.canMove}")
                                    stateRepository.updateTurnTimer(
                                        timeLimit = message.timeLimit,
                                        remainingMs = message.remainingTime * 1000L,
                                        isMyTurn = message.canMove
                                    )
                                }
                            }
                            "game_over" -> {
                                // Game over
                                Timber.tag(TAG).d("🏁 Game over: winner=${message.winner}, reason=${message.reason}")
                                Timber.tag(TAG).d("🏁 ELO: before=${message.eloBefore}, baseChange=${message.baseChange}, bonus=${message.bonus}, after=${message.eloAfter}")
                                Timber.tag(TAG).d("🏁 Winning line: ${message.winningLine?.size ?: 0} points")
                                val winningLine = message.winningLine?.let { calculateWinningLine(it) }
                                stateRepository.processGameOver(
                                    winner = message.winner ?: "unknown",
                                    finalBoard = board,
                                    baseChange = message.baseChange ?: 0,
                                    bonusChange = message.bonus ?: 0,
                                    eloBefore = message.eloBefore ?: 0,
                                    eloAfter = message.eloAfter ?: 0,
                                    winningLine = winningLine
                                )
                            }
                        }
                    }

                    is GameOver -> {
                        Timber.tag(TAG).d("🏁 GameOver: winner=${message.winner}, eloChange=${message.baseChange}")
                        val finalBoardIntList = message.finalBoard.map { it.toInt() }
                        val finalBoard = Board.fromFlatList(finalBoardIntList, 15)
                        val winningLine = if (message.winningLine != null && message.winningLine.size >= 4) {
                            calculateWinningLine(message.winningLine)
                        } else {
                            null
                        }
                        stateRepository.processGameOver(
                            winner = message.winner,
                            finalBoard = finalBoard,
                            baseChange = message.baseChange,
                            bonusChange = message.bonus,
                            eloBefore = message.eloBefore,
                            eloAfter = message.eloAfter,
                            winningLine = winningLine
                        )
                    }

                    is ReconnectResponse -> {
                        Timber.tag(TAG).d("🔄 ReconnectResponse: gameId=${message.gameId}")
                        message.gameState?.let { state ->
                            // Process the unified GameState
                            val boardSize = kotlin.math.sqrt(state.board.size.toDouble()).toInt()
                            val board = Board.fromFlatList(state.board, boardSize)
                            val myColor = Stone.fromString(state.yourColor)
                            val nextPlayer = state.nextTurn?.let { Stone.fromString(it) }

                            val moveNumbersMap = state.moveNumbers.mapIndexedNotNull { index, moveNum ->
                                if (moveNum > 0) {
                                    val x = index % boardSize
                                    val y = index / boardSize
                                    Point(x, y) to moveNum
                                } else null
                            }.toMap()

                            when (state.status) {
                                "in_progress" -> {
                                    Timber.tag(TAG).d("🔄 Reconnect restoreGameFromReconnect: moveNumber=${state.moveNumber}, moveNumbersSize=${state.moveNumbers.size}")
                                    stateRepository.restoreGameFromReconnect(
                                        roomId = state.roomId,
                                        board = board,
                                        myColor = myColor,
                                        nextPlayer = nextPlayer!!,
                                        opponentId = state.opponentId,
                                        opponentColor = Stone.fromString(state.opponentColor),
                                        moveNumber = state.moveNumber,
                                        opponentElo = state.opponentElo,
                                        opponentCountry = state.opponentCountry,
                                        opponentNickname = state.opponentNickname,
                                        opponentRankName = state.opponentRankName,
                                        moveNumbers = moveNumbersMap
                                    )
                                }
                                "game_over" -> {
                                    val winningLine = state.winningLine?.let { calculateWinningLine(it) }
                                    stateRepository.processGameOver(
                                        winner = state.winner ?: "unknown",
                                        finalBoard = board,
                                        baseChange = state.baseChange ?: 0,
                                        bonusChange = state.bonus ?: 0,
                                        eloBefore = state.eloBefore ?: 0,
                                        eloAfter = state.eloAfter ?: 0,
                                        winningLine = winningLine
                                    )
                                }
                                else -> {}
                            }
                        }
                        stateRepository.emitEvent(OnlineGameEvent.Reconnected)
                    }

                    is AdBonusApplied -> {
                        Timber.tag(TAG).d("🎁 AdBonusApplied: multiplier=${message.multiplier}, bonus=${message.bonus}")
                        val currentGame = stateRepository.currentGame.value ?: return@onEach
                        val newOutcome = when (message.outcome.lowercase()) {
                            "win" -> GameOutcome.WIN
                            "lose" -> GameOutcome.LOSE
                            "draw" -> GameOutcome.DRAW
                            else -> currentGame.outcome
                        }
                        val updatedGame = currentGame.copy(
                            adBonusUsed = true,
                            adBonus = message.bonus,
                            adBonusMultiplier = message.multiplier,
                            eloChange = message.baseChange + message.bonus,
                            finalEloChanges = Pair(message.eloBefore, message.eloAfter),
                            outcome = newOutcome
                        )
                        stateRepository.updateCurrentGame(updatedGame)
                        val player = stateRepository.player.value
                        if (player != null) {
                            stateRepository.updatePlayer(player.copy(elo = message.eloAfter))
                        }
                        stateRepository.emitEvent(OnlineGameEvent.AdBonusApplied(message.bonus))
                    }

                    is MatchmakingUpdate -> {
                        Timber.tag(TAG).d("🔍 MatchmakingUpdate: status=${message.status}")
                        stateRepository.updateMatchmakingState(
                            stateRepository.matchmakingState.value.copy(
                                status = when (message.status) {
                                    "searching" -> MatchmakingStatus.SEARCHING
                                    "found" -> MatchmakingStatus.FOUND
                                    "cancelled" -> MatchmakingStatus.CANCELLED
                                    else -> MatchmakingStatus.IDLE
                                },
                                waitTimeSeconds = message.queueSize,
                                estimatedWait = message.estimatedWait ?: 0
                            )
                        )
                    }

                    is ListPendingGamesResponse -> {
                        Timber.tag(TAG).d("📋 ListPendingGamesResponse: ${message.games.size} games")
                        stateRepository.emitEvent(UiEvent.ShowPendingGames(message.games))
                    }

                    is MoveOk -> {
                        Timber.tag(TAG).d("✅ MoveOk: num=${message.moveNumber}")
                    }

                    is Pong -> {
                        val latency = System.currentTimeMillis() - message.timestamp
                        Timber.tag(TAG).d("🏓 Pong received, latency=${latency}ms")
                    }

                    is ErrorMessage -> {
                        Timber.tag(TAG).e("❌ ErrorMessage: code=${message.code}, msg=${message.message}")

                        // 自动重连处理 - Player not found 或 Not authenticated 表示需要重新 handshake
                        if (message.message.contains("Player not found", ignoreCase = true) ||
                            message.message.contains("Not authenticated", ignoreCase = true)) {
                            Timber.tag(TAG).w("⚠️ Authentication error, triggering full reconnect with handshake...")
                            // 标记为未就绪
                            isReady = false
                            val currentUrl = serverUrl.ifBlank { DEFAULT_SERVER_URL }
                            webSocketClient.disconnect()
                            // 使用完整 connect 方法，包含握手流程
                            scope.launch {
                                delay(500) // 等待断开
                                Timber.tag(TAG).d("🔄 Reconnecting with handshake...")
                                val result = connect(currentUrl)
                                if (result.isSuccess) {
                                    Timber.tag(TAG).d("✅ Reconnected and handshake successful")
                                } else {
                                    Timber.tag(TAG).e("❌ Reconnect failed: ${result.exceptionOrNull()?.message}")
                                }
                            }
                        } else {
                            stateRepository.emitEvent(UiEvent.ShowError("${message.message} (${message.code})"))
                        }
                    }

                    else -> {
                        Timber.tag(TAG).w("⚠️ Unhandled: type=${message.type}")
                    }
                }
            }
            .catch { e ->
                Timber.tag(TAG).e(e, "❌ Observer error")
            }
            .launchIn(scope)
    }

    private var previousConnectionStatus: ConnectionStatus? = null

    private fun observeConnectionState() {
        webSocketClient.connectionState
            .onEach { state ->
                Timber.tag(TAG).d("📡 ConnectionState: ${state.status}")
                stateRepository.updateConnectionState(state)

                // Auto-recover game on reconnect
                if (previousConnectionStatus == ConnectionStatus.DISCONNECTED &&
                    state.status == ConnectionStatus.READY) {
                    Timber.tag(TAG).d("🔄 Connection restored from DISCONNECTED, checking for game recovery...")
                    // Check if there's a game in progress that needs recovery
                    val currentGame = stateRepository.currentGame.value
                    if (currentGame != null && currentGame.outcome == null) {
                        Timber.tag(TAG).d("🔄 Game in progress detected, sending reconnect for game: ${currentGame.id}")
                        reconnect(currentGame.id)
                    } else {
                        Timber.tag(TAG).d("🔄 No game in progress to recover")
                    }
                }

                previousConnectionStatus = state.status
            }
            .launchIn(scope)
    }

    /**
     * Observe reconnect events using Flow to avoid memory leaks from callbacks
     */
    private fun observeReconnectEvents() {
        webSocketClient.reconnectEvents
            .onEach { event ->
                when (event) {
                    is GomokuWebSocketClient.ReconnectEvent.Success -> {
                        Timber.tag(TAG).d("🔄 Reconnect success event received")
                    }
                    is GomokuWebSocketClient.ReconnectEvent.Failed -> {
                        Timber.tag(TAG).e("🔄 Reconnect failed event received")
                        _connectionEvents.tryEmit(ConnectionEvent.Error("Reconnect failed"))
                    }
                }
            }
            .catch { e ->
                Timber.tag(TAG).e(e, "❌ Reconnect events observer error")
            }
            .launchIn(scope)
    }

    private fun calculateWinningLine(points: List<Int>): List<Point> {
        return try {
            points.chunked(2).map { Point(it[0], it[1]) }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "❌ Error calculating winning line")
            emptyList()
        }
    }

    fun close() {
        Timber.tag(TAG).d("⏺ close")
        scope.cancel()
    }
}
