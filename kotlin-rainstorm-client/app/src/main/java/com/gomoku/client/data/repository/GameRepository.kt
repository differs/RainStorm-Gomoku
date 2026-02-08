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

    private val _turnTimeRemaining = MutableStateFlow<Float?>(null)
    val turnTimeRemaining: StateFlow<Float?> = _turnTimeRemaining.asStateFlow()

    private val _turnTimeLimit = MutableStateFlow(60)
    val turnTimeLimit: StateFlow<Int> = _turnTimeLimit.asStateFlow()

    private val _isMyTurnTimer = MutableStateFlow(false)
    val isMyTurnTimer: StateFlow<Boolean> = _isMyTurnTimer.asStateFlow()

    private val _nicknameEnabled = MutableStateFlow(false)
    val nicknameEnabled: StateFlow<Boolean> = _nicknameEnabled.asStateFlow()

    private val _userNickname = MutableStateFlow("")
    val userNickname: StateFlow<String> = _userNickname.asStateFlow()

    private var timerJob: Job? = null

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
                    publicKey = "",
                    nickname = response.yourNickname
                )
                _userNickname.value = response.yourNickname ?: ""
                _nicknameEnabled.value = response.nicknameEnabled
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
            .filterIsInstance<NicknameEnabled>()
            .onEach { response ->
                Log.d(TAG, "NicknameEnabled: success=${response.success}, message=${response.message}")
                if (response.success) {
                    _nicknameEnabled.value = true
                }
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
                        country = stats.country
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
                        country = stats.country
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
                    _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)
                    Log.d(TAG, "Created new game from GameStart: myColor=$myColor, nextPlayer=$nextPlayer")
                }
                _gameStatus.value = GameStatus.IN_PROGRESS
                // Initialize timer on game start - first turn starts now
                val startMyColor = Stone.fromString(start.yourColor)
                val startNextPlayer = Stone.fromString(start.nextTurn)
                if (startNextPlayer == startMyColor) {
                    startTurnTimer(60f, 60, isMyTurn = true)
                } else {
                    startTurnTimer(60f, 60, isMyTurn = false)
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
                    // Start countdown timer for our turn
                    startTurnTimer(turn.remainingTime, turn.timeLimit, isMyTurn = true)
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

                    // Opponent moved → it's now our turn, start our timer
                    // Server will send YourTurn with the actual remaining time, but we can
                    // optimistically start a full timer here (it will be overwritten by YourTurn)
                    if (moved.winner == null) {
                        // Don't start timer if game is over
                        startTurnTimer(_turnTimeLimit.value.toFloat(), _turnTimeLimit.value, isMyTurn = true)
                    }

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
                        outcome = newOutcome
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
                
                // ========================================
                // GAME OVER - 打印所有关键数据
                // ========================================
                Log.d(TAG, "========================================")
                Log.d(TAG, "GAME_OVER_RECEIVED")
                Log.d(TAG, "winner: ${over.winner}")
                Log.d(TAG, "reason: ${over.reason}")
                Log.d(TAG, "newEloBlack: ${over.newEloBlack}")
                Log.d(TAG, "newEloWhite: ${over.newEloWhite}")
                Log.d(TAG, "========================================")
                
                val currentGame = _currentGame.value
                if (currentGame?.outcome != null) {
                    Log.d(TAG, "  Game already processed, skipping")
                    return@onEach
                }

                // ========== 本地记录的数据 ==========
                val myOldElo = _player.value?.elo ?: 1000
                val myPublicKey = _player.value?.publicKey ?: ""
                val opponentPublicKey = currentGame?.opponentId ?: ""
                val myColor = currentGame?.myColor ?: return@onEach
                val opponentColor = when (myColor) {
                    Stone.BLACK -> Stone.WHITE
                    Stone.WHITE -> Stone.BLACK
                    else -> Stone.EMPTY
                }

                Log.d(TAG, "[LOCAL] myPublicKey: ${myPublicKey.take(16)}...")
                Log.d(TAG, "[LOCAL] opponentPublicKey: ${opponentPublicKey.take(16)}...")
                Log.d(TAG, "[LOCAL] myColor: $myColor (opponent: $opponentColor)")
                Log.d(TAG, "[LOCAL] myOldElo: $myOldElo")

                // ========== 判断输赢 ==========
                // 比较 winner 公钥
                val isIWin = myPublicKey.isNotEmpty() && over.winner == myPublicKey
                val isOpponentWin = opponentPublicKey.isNotEmpty() && over.winner == opponentPublicKey
                val isIDraw = over.winner == "draw"

                Log.d(TAG, "[COMPARE] winner == me? $isIWin")
                Log.d(TAG, "[COMPARE] winner == opponent? $isOpponentWin")

                val playerOutcome = when {
                    isIWin -> GameOutcome.WIN
                    isOpponentWin -> GameOutcome.LOSE
                    isIDraw -> GameOutcome.DRAW
                    else -> {
                        Log.w(TAG, "[WARN] Unknown winner, checking ELO...")
                        GameOutcome.LOSE
                    }
                }

                // ========== ELO 变化计算 ==========
                val myNewElo = when (myColor) {
                    Stone.BLACK -> over.newEloBlack
                    Stone.WHITE -> over.newEloWhite
                    else -> myOldElo
                }
                val opponentNewElo = when (opponentColor) {
                    Stone.BLACK -> over.newEloBlack
                    Stone.WHITE -> over.newEloWhite
                    else -> myNewElo
                }
                val eloChange = myNewElo - myOldElo

                Log.d(TAG, "========================================")
                Log.d(TAG, "[GAME START DATA]")
                Log.d(TAG, "  myPublicKey: $myPublicKey")
                Log.d(TAG, "  opponentPublicKey: $opponentPublicKey")
                Log.d(TAG, "  myColor: $myColor (opponent: $opponentColor)")
                Log.d(TAG, "  myOldElo: $myOldElo")
                Log.d(TAG, "[GAME END DATA]")
                Log.d(TAG, "  winner: ${over.winner}")
                Log.d(TAG, "  reason: ${over.reason}")
                Log.d(TAG, "  newEloBlack: ${over.newEloBlack}")
                Log.d(TAG, "  newEloWhite: ${over.newEloWhite}")
                Log.d(TAG, "[WIN/LOSE BY KEY]")
                Log.d(TAG, "  winner == me? $isIWin")
                Log.d(TAG, "  winner == opponent? $isOpponentWin")
                Log.d(TAG, "  outcome: $playerOutcome")
                Log.d(TAG, "[ELO CALCULATION]")
                Log.d(TAG, "  myColor=$myColor -> selected from ${if (myColor == Stone.BLACK) "newEloBlack" else "newEloWhite"}")
                Log.d(TAG, "  myNewElo selected: $myNewElo")
                Log.d(TAG, "  opponentNewElo: $opponentNewElo")
                Log.d(TAG, "[ELO CHANGE VALIDATION]")
                Log.d(TAG, "  myOldElo: $myOldElo → myNewElo: $myNewElo")
                Log.d(TAG, "  eloChange: ${if (eloChange >= 0) "+" else ""}$eloChange")
                Log.d(TAG, "  outcome: $playerOutcome")
                
                // Validate ELO change matches outcome
                val eloLogicValid = when (playerOutcome) {
                    GameOutcome.WIN -> eloChange > 0
                    GameOutcome.LOSE -> eloChange < 0
                    GameOutcome.DRAW -> eloChange == 0
                    else -> true
                }
                
                if (!eloLogicValid) {
                    Log.e(TAG, "  ⚠️ WARNING: ELO change doesn't match outcome!")
                    Log.e(TAG, "     outcome=$playerOutcome but eloChange=$eloChange")
                    Log.e(TAG, "     This indicates a server-side issue with ELO calculation")
                } else {
                    Log.d(TAG, "  ✓ ELO change matches outcome correctly")
                }
                
                Log.d(TAG, "========================================")


                // ========== 最终输赢 ==========
                val finalBoard = Board.fromFlatList(over.finalBoard, 15)
                
                // 计算胜利的连线
                val winningLine = if (playerOutcome == GameOutcome.DRAW) {
                    null
                } else {
                    val winnerColor = when {
                        isIWin -> myColor
                        isOpponentWin -> opponentColor
                        else -> null
                    }
                    if (winnerColor != null) {
                        findWinningLine(finalBoard, winnerColor)
                    } else {
                        null
                    }
                }
                
                _currentGame.value = currentGame.copy(
                    board = finalBoard,
                    outcome = playerOutcome,
                    finalEloChanges = Pair(myOldElo, myNewElo),
                    winningLine = winningLine
                )
                _player.value = _player.value?.copy(elo = myNewElo)

                _gameStatus.value = GameStatus.GAME_OVER
            }
            .launchIn(scope)

        webSocketClient.serverMessages
            .filterIsInstance<AdBonusApplied>()
            .onEach { bonus ->
                Log.d(TAG, ">>> AdBonusApplied RECEIVED: gameId=${bonus.gameId}, multiplier=${bonus.multiplier}, eloChange=${bonus.eloChange}, outcome=${bonus.outcome}")
                _currentGame.value?.let { game ->
                    // eloChange is the DIFFERENCE to apply: (bonus_change - original_change)
                    // Current ELO is already the new ELO from game_over
                    // Final ELO = current_elo + elo_change
                    val currentElo = _player.value?.elo ?: 0
                    val newEloAfterBonus = currentElo + bonus.eloChange
                    _player.value = _player.value?.copy(elo = newEloAfterBonus)
                    Log.d(TAG, "  Updated player ELO to $newEloAfterBonus after ad bonus (base=$currentElo, diff=${bonus.eloChange})")

                    // finalEloChanges 格式: (oldElo, newElo)
                    val oldElo = game.finalEloChanges?.first ?: 1000
                    val originalChange = game.finalEloChanges?.second?.minus(oldElo) ?: bonus.eloChange
                    val bonusAppliedChange = (originalChange * bonus.multiplier).toInt()
                    val finalNewElo = oldElo + bonusAppliedChange

                    _currentGame.value = game.copy(
                        finalEloChanges = Pair(oldElo, finalNewElo),
                        adBonusUsed = true,
                        adBonusMultiplier = bonus.multiplier
                    )
                    Log.d(TAG, "  Ad bonus APPLIED: multiplier=${bonus.multiplier}, originalChange=$originalChange, bonusAppliedChange=$bonusAppliedChange, finalNewElo=$finalNewElo")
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
                    when (state) {
                        is GameStateWrapper.GameStartState -> {
                            val boardSize = kotlin.math.sqrt(state.board.size.toDouble()).toInt()
                            val board = Board.fromFlatList(state.board, boardSize)
                            val myColor = Stone.fromString(state.yourColor)
                            val opponentColor = Stone.fromString(state.opponentColor)
                            val nextPlayer = Stone.fromString(state.nextTurn)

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
                            Log.d(TAG, "Reconnected to game: ${state.roomId}")
                        }
                        is GameStateWrapper.GameOverState -> {
                            val boardSize = kotlin.math.sqrt(state.finalBoard.size.toDouble()).toInt()
                            val board = Board.fromFlatList(state.finalBoard, boardSize)

                            val myColor = _currentGame.value?.myColor ?: Stone.BLACK
                            val myElo = if (myColor == Stone.BLACK) state.newEloBlack else state.newEloWhite
                            val opponentElo = if (myColor == Stone.BLACK) state.newEloWhite else state.newEloBlack

                            _currentGame.value = _currentGame.value?.copy(
                                board = board,
                                outcome = when (state.winner.lowercase()) {
                                    "black" -> if (myColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
                                    "white" -> if (myColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
                                    else -> GameOutcome.DRAW
                                },
                                finalEloChanges = Pair(state.newEloBlack, state.newEloWhite)
                            )

                            _gameStatus.value = GameStatus.GAME_OVER
                            Log.d(TAG, "Reconnected: game over, winner=${state.winner}")
                        }
                    }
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
            // We made our move → now waiting for opponent, start opponent's timer
            startTurnTimer(_turnTimeLimit.value.toFloat(), _turnTimeLimit.value, isMyTurn = false)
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

    private fun startTurnTimer(remainingTime: Float, timeLimit: Int, isMyTurn: Boolean) {
        // First, stop any existing timer completely
        val existingJob = timerJob
        timerJob = null
        existingJob?.cancel()

        // Update values atomically
        _turnTimeLimit.value = timeLimit
        _turnTimeRemaining.value = remainingTime
        _isMyTurnTimer.value = isMyTurn
        Log.d(TAG, "startTurnTimer: remaining=${remainingTime}s, limit=${timeLimit}s, isMyTurn=$isMyTurn")

        // Start new timer only if there's time remaining and it's active
        if (remainingTime > 0f) {
            timerJob = scope.launch {
                var remaining = remainingTime
                while (remaining > 0f && isActive) {
                    delay(100L) // Update every 100ms for smooth countdown
                    remaining = (remaining - 0.1f).coerceAtLeast(0f)
                    _turnTimeRemaining.value = remaining
                }
            }
        }
    }

    private fun stopTurnTimer() {
        val existingJob = timerJob
        timerJob = null
        existingJob?.cancel()
        _turnTimeRemaining.value = null
        _isMyTurnTimer.value = false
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

