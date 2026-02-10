#!/usr/bin/env python3
"""重写 GameRepository.kt - 简化重连逻辑，只信任服务器"""

with open(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt",
    "r",
) as f:
    content = f.read()

# 定义要替换的 ReconnectResponse 处理块
old_block = """webSocketClient.serverMessages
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
                        }"""

new_block = """webSocketClient.serverMessages
            .filterIsInstance<ReconnectResponse>()
            .onEach { response ->
                Log.d(TAG, "=== [ReconnectResponse] ===")

                response.gameState?.let { state ->
                    when (state) {
                        is GameStateWrapper.GameStartState -> {
                            // 只使用服务器状态（权威数据）
                            val serverBoard = Board.fromFlatList(state.board, 15)
                            val serverMoveNumber = state.board.count { it != 0 }
                            val myColor = Stone.fromString(state.yourColor)
                            val nextPlayer = Stone.fromString(state.nextTurn)

                            // 构建 moveNumbers
                            val newMoveNumbers = mutableMapOf<Point, Int>()
                            var moveNum = 1
                            for (y in 0 until 15) {
                                for (x in 0 until 15) {
                                    if (serverBoard.cells[y][x] != Stone.EMPTY) {
                                        newMoveNumbers[Point(x, y)] = moveNum++
                                    }
                                }
                            }

                            // 找最后一步
                            val lastMovePoint = if (newMoveNumbers.isNotEmpty()) {
                                newMoveNumbers.entries.maxByOrNull { it.value }?.key
                            } else {
                                null
                            }

                            _currentGame.value = GameRoom(
                                id = state.roomId,
                                playerBlack = "",
                                playerWhite = "",
                                board = serverBoard,
                                nextPlayer = nextPlayer,
                                moveNumber = serverMoveNumber,
                                lastMove = lastMovePoint,
                                rules = GameRules(variant = GameVariant.FREESTYLE),
                                myColor = myColor,
                                opponentId = state.opponentId,
                                opponentElo = 0,
                                opponentRankName = "",
                                opponentCountry = null,
                                moveNumbers = newMoveNumbers
                            )

                            _gameStatus.value = GameStatus.IN_PROGRESS
                            _matchmakingState.value = MatchmakingState(status = MatchmakingStatus.FOUND)

                            // 恢复计时器
                            if (nextPlayer == myColor) {
                                startTurnTimer(60000L, 60, isMyTurn = true)
                            } else {
                                startTurnTimer(60000L, 60, isMyTurn = false)
                            }
                        }"""

if old_block in content:
    content = content.replace(old_block, new_block)
    print("✅ 已简化 ReconnectResponse 处理逻辑")
else:
    print("⚠️ 未找到要替换的代码块")

# 简化 makeMove 函数
old_make_move = """fun makeMove(roomId: String, x: Int, y: Int) {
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
    }"""

new_make_move = """fun makeMove(roomId: String, x: Int, y: Int) {
        // 只发送消息到服务器，等待服务器返回状态后更新
        Log.d(TAG, "makeMove: sending to server ($x, $y)")
        webSocketClient.sendMessage(ClientMessage.MakeMove(roomId = roomId, x = x, y = y))
    }"""

if old_make_move in content:
    content = content.replace(old_make_move, new_make_move)
    print("✅ 已简化 makeMove 函数（移除乐观更新）")
else:
    print("⚠️ 未找到 makeMove 函数")

with open(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt",
    "w",
) as f:
    f.write(content)

print("\n简化完成！")
