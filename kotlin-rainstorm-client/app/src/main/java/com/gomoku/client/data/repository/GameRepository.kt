package com.gomoku.client.data.repository

import android.util.Log
import com.gomoku.client.data.dto.*
import com.gomoku.client.data.websocket.GomokuWebSocketClient
import com.gomoku.client.domain.model.*
import com.gomoku.client.domain.model.MatchmakingStatus
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.viewmodel.GameViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "GameRepository"

@Singleton
class GameRepository @Inject constructor(
    private val webSocketClient: GomokuWebSocketClient,
    private val historyRepository: GameHistoryRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

        webSocketClient.serverMessages
            .filterIsInstance<HandshakeOk>()
            .onEach { response ->
                Log.d(TAG, "=== [REPO] Received HandshakeOk from server ===")
                Log.d(TAG, "  yourId: ${response.yourId.take(16)}...")
                Log.d(TAG, "  yourElo: ${response.yourElo}")
                playerId = response.yourId
                _player.value = Player(
                    id = response.yourId,
                    publicKey = ""
                )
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
            .filterIsInstance<StatsResponse>()
            .onEach { stats ->
                _player.value = _player.value?.copy(
                    elo = stats.elo,
                    wins = stats.wins,
                    losses = stats.losses,
                    draws = stats.draws,
                    streak = stats.streak,
                    maxStreak = stats.maxStreak,
                    rank = 0,  // Not in new response
                    rankName = stats.rankName,
                    country = stats.country
                )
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
                } else {
                    Log.w(TAG, "GameStart received but currentGame is null, creating new game from GameStart")
                    val opponentId = if (myColor == Stone.BLACK) start.opponentId else start.opponentId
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
                        lastMovesHistory = emptyList()
                    )
                    _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)
                    Log.d(TAG, "Created new game from GameStart: myColor=$myColor, nextPlayer=$nextPlayer")
                }
                _gameStatus.value = GameStatus.IN_PROGRESS
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<YourTurn>()
            .onEach { turn ->
                Log.d(TAG, "YourTurn: roomId=${turn.roomId}, moveNumber=${turn.moveNumber}, yourColor=${turn.yourColor}")
                _currentGame.value?.let { current ->
                    val board = Board.fromFlatList(turn.board, 15)
                    val nextPlayer = Stone.fromString(turn.yourColor)
                    val previousBoard = current.board
                    val newMovePoint = findNewMove(previousBoard, board)
                    val newMoveNumbers = if (newMovePoint != null) {
                        current.moveNumbers + (newMovePoint to turn.moveNumber)
                    } else {
                        current.moveNumbers
                    }
                    val newHistory = if (newMovePoint != null) {
                        (current.lastMovesHistory + newMovePoint).takeLast(20)
                    } else {
                        current.lastMovesHistory
                    }

                    _currentGame.value = current.copy(
                        board = board,
                        nextPlayer = nextPlayer,
                        moveNumber = turn.moveNumber,
                        moveNumbers = newMoveNumbers,
                        lastMove = newMovePoint,
                        lastMovesHistory = newHistory
                    )
                    Log.d(TAG, "YourTurn updated: isMyTurn=${nextPlayer == current.myColor}, newMove=$newMovePoint")
                }
                scope.launch {
                    _uiEvents.emit(GameViewModel.UiEvent.YourTurn)
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<OpponentMoved>()
            .onEach { moved ->
                Log.d(TAG, "OpponentMoved: roomId=${moved.roomId}, x=${moved.x}, y=${moved.y}, nextTurn=${moved.nextTurn}")
                _currentGame.value?.let { current ->
                    val board = Board.fromFlatList(moved.board, 15)
                    val nextPlayer = Stone.fromString(moved.nextTurn)
                    val lastMovePoint = Point(moved.x, moved.y)
                    val newHistory = (current.lastMovesHistory + lastMovePoint).takeLast(20)
                    val newMoveNumbers = current.moveNumbers + (lastMovePoint to moved.moveNumber)

                    _currentGame.value = current.copy(
                        board = board,
                        nextPlayer = nextPlayer,
                        moveNumber = moved.moveNumber,
                        lastMove = lastMovePoint,
                        lastMovesHistory = newHistory,
                        moveNumbers = newMoveNumbers
                    )
                    Log.d(TAG, "OpponentMoved updated: isMyTurn=${nextPlayer == current.myColor}")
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
                    val boardSize = kotlin.math.sqrt(state.board.size.toDouble()).toInt()
                    val board = Board.fromFlatList(state.board, boardSize)

                    // Debug: count stones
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
                    val newHistory = if (newLastMove != null) {
                        (current.lastMovesHistory + newLastMove).takeLast(20)
                    } else {
                        current.lastMovesHistory
                    }
                    _currentGame.value = current.copy(
                        board = board,
                        nextPlayer = nextPlayer,
                        moveNumber = state.moveNumber,
                        lastMove = newLastMove,
                        lastMovesHistory = newHistory,
                        outcome = null  // GameState doesn't have winner info, only GameOver has it
                    )
                    Log.d(TAG, "  Updated board from server, isMyTurn=${nextPlayer == current.myColor}")

                    // Check if game is over
                    if (state.gameOver) {
                        Log.d(TAG, "  Game over detected from game_state")
                        _gameStatus.value = GameStatus.GAME_OVER
                    }
                }
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<MoveOk>()
            .onEach { move ->
                Log.d(TAG, "MoveOk: roomId=${move.roomId}, moveNumber=${move.moveNumber}")
                // MoveOk is just an acknowledgment, actual board updates come via GameState
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<GameOver>()
            .onEach { over ->
                Log.d(TAG, "GameOver message received: roomId=${over.roomId}, winner=${over.winner}, reason=${over.reason}")
                val playerOutcome = when (over.winner) {
                    "black" -> {
                        if (_currentGame.value?.myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                    }
                    "white" -> {
                        if (_currentGame.value?.myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                    }
                    "draw" -> GameOutcome.DRAW
                    else -> GameOutcome.LOSE
                }

                val currentGame = _currentGame.value
                val finalBoard = Board.fromFlatList(over.finalBoard, 15)
                val winningLine = calculateWinningLine(finalBoard, over.winner)
                Log.d(TAG, "Winning line calculated: winner=$over.winner, winningLine=$winningLine")

                val myOldElo = _player.value?.elo ?: 1000
                val myNewElo = when {
                    currentGame?.myColor == Stone.BLACK -> over.newEloBlack
                    currentGame?.myColor == Stone.WHITE -> over.newEloWhite
                    else -> myOldElo
                }
                val eloChange = myNewElo - myOldElo

                myNewElo.let { newElo ->
                    _player.value = _player.value?.copy(elo = newElo)
                    Log.d(TAG, "Updated player ELO to $newElo after game")
                }

                _currentGame.value = currentGame?.copy(
                    board = finalBoard,
                    outcome = playerOutcome,
                    finalEloChanges = Pair(eloChange, eloChange),
                    adBonusUsed = false,
                    adBonusMultiplier = 1.0,
                    winningLine = winningLine
                )
                Log.d(TAG, "GameRoom updated with winningLine=${_currentGame.value?.winningLine}")

                currentGame?.let { game ->
                    scope.launch {
                        historyRepository.addGameResult(game, playerOutcome, eloChange)
                        Log.d(TAG, "Game history saved: outcome=$playerOutcome, eloChange=$eloChange")
                    }
                }

                Log.d(TAG, "Setting gameStatus to GAME_OVER")
                _gameStatus.value = GameStatus.GAME_OVER
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<AdBonusApplied>()
            .onEach { bonus ->
                Log.d(TAG, ">>> AdBonusApplied RECEIVED: gameId=${bonus.gameId}, multiplier=${bonus.multiplier}, eloChange=${bonus.eloChange}, outcome=${bonus.outcome}")
                _currentGame.value?.let { game ->
                    // eloChange is the DIFFERENCE to apply: (bonus_change - original_change)
                    // Current ELO is already the base ELO from game_over
                    // Final ELO = base_elo + elo_change
                    val currentElo = _player.value?.elo ?: 0
                    val newElo = currentElo + bonus.eloChange
                    _player.value = _player.value?.copy(elo = newElo)
                    Log.d(TAG, "  Updated player ELO to $newElo after ad bonus (base=$currentElo, diff=${bonus.eloChange})")

                    // Calculate the bonus-applied change for display
                    // original_change * multiplier = bonus_change
                    val originalChange = if (game.myColor == Stone.BLACK) {
                        game.finalEloChanges?.second ?: bonus.eloChange
                    } else {
                        game.finalEloChanges?.first ?: bonus.eloChange
                    }
                    val bonusChange = (originalChange * bonus.multiplier).toInt()

                    _currentGame.value = game.copy(
                        finalEloChanges = Pair(bonusChange, bonusChange),
                        adBonusUsed = true,
                        adBonusMultiplier = bonus.multiplier
                    )
                    Log.d(TAG, "  Ad bonus APPLIED: multiplier=${bonus.multiplier}, originalChange=$originalChange, bonusChange=$bonusChange")
                } ?: Log.w(TAG, "  currentGame is null, cannot apply bonus")
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<ListPendingGamesResponse>()
            .onEach { response ->
                Log.d(TAG, "ListPendingGamesResponse: ${response.games.size} pending games")
                // Emit event for UI to show dialog
                _uiEvents.emit(GameViewModel.UiEvent.ShowPendingGames(response.games))
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<ReconnectResponse>()
            .onEach { response ->
                Log.d(TAG, "ReconnectResponse: gameId=${response.gameId}, gameState=${response.gameState != null}")
                response.gameState?.let { state ->
                    // Update game state on reconnect
                    val boardSize = kotlin.math.sqrt(state.board.size.toDouble()).toInt()
                    val board = Board.fromFlatList(state.board, boardSize)
                    val nextPlayer = when (state.nextPlayer) {
                        1 -> Stone.BLACK
                        2 -> Stone.WHITE
                        else -> Stone.EMPTY
                    }
                    val dtoLastMove = state.getLastMovePoint()
                    val newLastMove = dtoLastMove?.let { Point(it.x, it.y) }
                    val newHistory: List<Point> = if (newLastMove != null) {
                        (_currentGame.value?.lastMovesHistory.orEmpty() + newLastMove).takeLast(20)
                    } else {
                        _currentGame.value?.lastMovesHistory.orEmpty()
                    }
                    _currentGame.value = _currentGame.value?.copy(
                        board = board,
                        nextPlayer = nextPlayer,
                        moveNumber = state.moveNumber,
                        lastMove = newLastMove,
                        lastMovesHistory = newHistory
                    )
                    Log.d(TAG, "Reconnected: game state updated")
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
        webSocketClient.sendMessage(ClientMessage.QuickMatch(variant = variant.toServerString()))
        _gameStatus.value = GameStatus.MATCHMAKING
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.SEARCHING)
    }

    fun cancelMatch() {
        webSocketClient.sendMessage(ClientMessage.CancelMatch)
        _gameStatus.value = GameStatus.IDLE
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.CANCELLED)
    }

    fun makeMove(roomId: String, x: Int, y: Int) {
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
        if (_connectionState.value.status == ConnectionStatus.CONNECTED && this.playerId != null) {
            webSocketClient.sendMessage(ClientMessage.GetStats(playerId = playerId))
        }
        // Note: If not connected, stats will be fetched automatically after handshake completes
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
        _currentGame.value = null
        _spectatorGame.value = null
        _gameStatus.value = GameStatus.IDLE
        _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.IDLE)
    }

    fun exitSpectatorMode() {
        _spectatorGame.value = null
    }

    fun listPendingGames() {
        webSocketClient.sendMessage(ClientMessage.ListPendingGames)
    }

    fun reconnect(gameId: String) {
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

    private fun calculateWinningLine(board: Board, winner: String): List<Point>? {
        if (winner == "draw") return null

        val winningStone = if (winner == "black") Stone.BLACK else Stone.WHITE
        val size = board.size
        val directions = listOf(
            Pair(1, 0),   // 水平
            Pair(0, 1),   // 垂直
            Pair(1, 1),   // 对角线 \
            Pair(1, -1)   // 对角线 /
        )

        for (y in 0 until size) {
            for (x in 0 until size) {
                if (board.cells[y][x] != winningStone) continue

                for ((dx, dy) in directions) {
                    val line = mutableListOf(Point(x, y))

                    var nx = x + dx
                    var ny = y + dy
                    while (nx in 0 until size && ny in 0 until size && board.cells[ny][nx] == winningStone) {
                        line.add(Point(nx, ny))
                        nx += dx
                        ny += dy
                    }

                    nx = x - dx
                    ny = y - dy
                    while (nx in 0 until size && ny in 0 until size && board.cells[ny][nx] == winningStone) {
                        line.add(0, Point(nx, ny))
                        nx -= dx
                        ny -= dy
                    }

                    if (line.size >= 5) {
                        return line.take(5)
                    }
                }
            }
        }
        return null
    }
}
