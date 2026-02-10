#!/usr/bin/env python3
"""修复 GameRepository.kt 中的重连逻辑"""

import re

with open(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt",
    "r",
) as f:
    content = f.read()

# 查找并替换 ReconnectResponse 处理中的本地状态对比逻辑
old_pattern = r"""response\.gameState\?\.let \{ state \->
                    when \(state\) \{
                        is GameStateWrapper\.GameStartState -> \{
                            Log\.d\(TAG, "\[GameStartState\] Parsing game state\.\.\."\)
                            Log\.d\(TAG, "  roomId: \$\{state\.roomId\}"\)
                            Log\.d\(TAG, "  yourColor: \$\{state\.yourColor\}"\)
                            Log\.d\(TAG, "  opponentColor: \$\{state\.opponentColor\}"\)
                            Log\.d\(TAG, "  opponentId: \$\{state\.opponentId\}"\)
                            Log\.d\(TAG, "  nextTurn: \$\{state\.nextTurn\}"\)
                            Log\.d\(TAG, "  board\.size: \$\{state\.board\.size\}"\)

                            // 对比本地和服务器状态
                            val serverMoveNumber = state\.board\.count \{ it != 0 \}
                            Log\.d\(TAG, "  \[SYNC\] 服务器 moveNumber: \$serverMoveNumber"\)

                            // 选择最新的状态
                            val \(useServerState, finalBoard, finalMoveNumber\) = if \(serverMoveNumber > localMoveNumber\) \{
                                Log\.d\(TAG, "  \[SYNC\] ✅ 服务器状态更新，使用服务器状态"\)
                                val board = Board\.fromFlatList\(state\.board, 15\)
                                Triple\(true, board, serverMoveNumber\)
                            \} else if \(localMoveNumber > serverMoveNumber\) \{
                                Log\.d\(TAG, "  \[SYNC\] ⚠️ 本地状态更新，等待 OpponentMoved 补充"\)
                                val localBoard = _currentGame\.value\?\.board \?: Board\(\)
                                Triple\(false, localBoard, localMoveNumber\)
                            \} else \{
                                Log\.d\(TAG, "  \[SYNC\] 状态相同，使用服务器状态"\)
                                val board = Board\.fromFlatList\(state\.board, 15\)
                                Triple\(true, board, serverMoveNumber\)
                            \}

                            try \{
                                val myColor = Stone\.fromString\(state\.yourColor\)
                                val nextPlayer = Stone\.fromString\(state\.nextTurn\)
                                Log\.d\(TAG, "  myColor: \$myColor, nextTurn: \$nextTurn"\)

                                // 构建 moveNumbers
                                val newMoveNumbers = mutableMapOf<Point, Int>\(\)
                                var moveNum = 1
                                for \(y in 0 until 15\) \{
                                    for \(x in 0 until 15\) \{
                                        val stone = finalBoard\.cells\[y\]\[x\]
                                        if \(stone != Stone\.EMPTY\) \{
                                            val point = Point\(x, y\)
                                            newMoveNumbers\[point\] = moveNum\+\+
                                        \}
                                    \}
                                \}
                                Log\.d\(TAG, "  \[SYNC\] moveNumbers count: \$\{newMoveNumbers\.size\}"\)

                                _currentGame\.value = GameRoom\(
                                    id = state\.roomId,
                                    playerBlack = "",
                                    playerWhite = "",
                                    board = finalBoard,
                                    nextPlayer = nextPlayer,
                                    moveNumber = finalMoveNumber,
                                    lastMove = null,
                                    rules = GameRules\(variant = GameVariant\.FREESTYLE\),
                                    myColor = myColor,
                                    opponentId = state\.opponentId,
                                    opponentElo = 0,
                                    opponentRankName = "",
                                    opponentCountry = null,
                                    moveNumbers = newMoveNumbers
                                \)
                                Log\.d\(TAG, "=== \[Reconnect\] SUCCESS: Game restored \$\{state\.roomId\}"\)
                                Log\.d\(TAG, "  \[SYNC\] 最终 moveNumber: \$finalMoveNumber"\)

                                // 设置状态和导航
                                _gameStatus\.value = GameStatus\.IN_PROGRESS
                                _matchmakingState\.value = _matchmakingState\.value\.copy\(
                                    status = MatchmakingStatus\.FOUND
                                \)
                                Log\.d\(TAG, "\[Reconnect\] Set status to IN_PROGRESS for navigation"\)

                                // 恢复计时器
                                if \(nextPlayer == myColor\) \{
                                    Log\.d\(TAG, "  \[TIMER\] 恢复计时器: 使用默认60秒"\)
                                    startTurnTimer\(60000L, 60, isMyTurn = true\)
                                \} else \{
                                    Log\.d\(TAG, "  \[TIMER\] 对方回合，启动计时器"\)
                                    startTurnTimer\(60000L, 60, isMyTurn = false\)
                                \}

                                // 如果本地状态更新，提示用户等待
                                if \(!useServerState\) \{
                                    Log\.d\(TAG, "  \[SYNC\] ⚠️ 等待服务器发送最新的棋局状态\.\.\."\)
                                    _uiEvents\.tryEmit\(GameViewModel\.UiEvent\.ShowMessage\("正在同步最新棋局\.\.\."\)\)
                                \}
                            \} catch \(e: Exception\) \{
                                Log\.e\(TAG, "\[Reconnect\] FAILED to parse game state: \$\{e\.message\}"\)
                                Log\.e\(TAG, "\[Reconnect\] Stack trace: ", e\)
                            \}
                        \}"""

new_content = """response.gameState?.let { state ->
                    when (state) {
                        is GameStateWrapper.GameStartState -> {
                            Log.d(TAG, "[GameStartState] from server:")
                            Log.d(TAG, "  roomId: ${state.roomId}")
                            Log.d(TAG, "  yourColor: ${state.yourColor}")
                            Log.d(TAG, "  opponentColor: ${state.opponentColor}")
                            Log.d(TAG, "  opponentId: ${state.opponentId}")
                            Log.d(TAG, "  nextTurn: ${state.nextTurn}")
                            Log.d(TAG, "  board.size: ${state.board.size}")

                            try {
                                // 只使用服务器状态（权威数据）
                                val serverBoard = Board.fromFlatList(state.board, 15)
                                val serverMoveNumber = state.board.count { it != 0 }
                                Log.d(TAG, "  [SYNC] 服务器 moveNumber: $serverMoveNumber")

                                val myColor = Stone.fromString(state.yourColor)
                                val nextPlayer = Stone.fromString(state.nextTurn)
                                Log.d(TAG, "  myColor: $myColor, nextPlayer: $nextPlayer")

                                // 检查棋盘颜色是否与 yourColor 匹配
                                var blackCount = serverBoard.cells.flatten().count { it == Stone.BLACK }
                                var whiteCount = serverBoard.cells.flatten().count { it == Stone.WHITE }
                                Log.d(TAG, "  [CHECK] board: black=$blackCount, white=$whiteCount")

                                if (myColor == Stone.BLACK && blackCount == 0) {
                                    Log.w(TAG, "  [BUG] ⚠️ 你应该是黑棋，但棋盘上没有黑子！")
                                }
                                if (myColor == Stone.WHITE && whiteCount == 0) {
                                    Log.w(TAG, "  [BUG] ⚠️ 你应该是白棋，但棋盘上没有白子！")
                                }

                                // 构建 moveNumbers
                                val newMoveNumbers = mutableMapOf<Point, Int>()
                                var moveNum = 1
                                for (y in 0 until 15) {
                                    for (x in 0 until 15) {
                                        val stone = serverBoard.cells[y][x]
                                        if (stone != Stone.EMPTY) {
                                            val point = Point(x, y)
                                            newMoveNumbers[point] = moveNum++
                                        }
                                    }
                                }
                                Log.d(TAG, "  [SYNC] moveNumbers count: ${newMoveNumbers.size}")

                                // 找到最后一步
                                val lastMovePoint = if (newMoveNumbers.isNotEmpty()) {
                                    newMoveNumbers.entries.maxByOrNull { it.value }?.key
                                } else {
                                    null
                                }
                                Log.d(TAG, "  [SYNC] lastMove: $lastMovePoint")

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
                                Log.d(TAG, "=== [Reconnect] SUCCESS: Game restored ${state.roomId}")
                                Log.d(TAG, "  [SYNC] 最终 moveNumber: $serverMoveNumber")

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
                            } catch (e: Exception) {
                                Log.e(TAG, "[Reconnect] FAILED to parse game state: ${e.message}")
                                Log.e(TAG, "[Reconnect] Stack trace: ", e)
                            }
                        }"""

# 简化版本 - 只保留新内容
new_section = """response.gameState?.let { state ->
                    when (state) {
                        is GameStateWrapper.GameStartState -> {
                            Log.d(TAG, "[GameStartState] from server:")
                            Log.d(TAG, "  roomId: ${state.roomId}")
                            Log.d(TAG, "  yourColor: ${state.yourColor}")
                            Log.d(TAG, "  opponentColor: ${state.opponentColor}")
                            Log.d(TAG, "  opponentId: ${state.opponentId}")
                            Log.d(TAG, "  nextTurn: ${state.nextTurn}")
                            Log.d(TAG, "  board.size: ${state.board.size}")

                            try {
                                // 只使用服务器状态（权威数据）
                                val serverBoard = Board.fromFlatList(state.board, 15)
                                val serverMoveNumber = state.board.count { it != 0 }
                                Log.d(TAG, "  [SYNC] 服务器 moveNumber: $serverMoveNumber")

                                val myColor = Stone.fromString(state.yourColor)
                                val nextPlayer = Stone.fromString(state.nextTurn)
                                Log.d(TAG, "  myColor: $myColor, nextPlayer: $nextPlayer")

                                // 检查棋盘颜色是否与 yourColor 匹配
                                var blackCount = serverBoard.cells.flatten().count { it == Stone.BLACK }
                                var whiteCount = serverBoard.cells.flatten().count { it == Stone.WHITE }
                                Log.d(TAG, "  [CHECK] board: black=$blackCount, white=$whiteCount")

                                if (myColor == Stone.BLACK && blackCount == 0) {
                                    Log.w(TAG, "  [BUG] ⚠️ 你应该是黑棋，但棋盘上没有黑子！")
                                }
                                if (myColor == Stone.WHITE && whiteCount == 0) {
                                    Log.w(TAG, "  [BUG] ⚠️ 你应该是白棋，但棋盘上没有白子！")
                                }

                                // 构建 moveNumbers
                                val newMoveNumbers = mutableMapOf<Point, Int>()
                                var moveNum = 1
                                for (y in 0 until 15) {
                                    for (x in 0 until 15) {
                                        val stone = serverBoard.cells[y][x]
                                        if (stone != Stone.EMPTY) {
                                            val point = Point(x, y)
                                            newMoveNumbers[point] = moveNum++
                                        }
                                    }
                                }
                                Log.d(TAG, "  [SYNC] moveNumbers count: ${newMoveNumbers.size}")

                                // 找到最后一步
                                val lastMovePoint = if (newMoveNumbers.isNotEmpty()) {
                                    newMoveNumbers.entries.maxByOrNull { it.value }?.key
                                } else {
                                    null
                                }
                                Log.d(TAG, "  [SYNC] lastMove: $lastMovePoint")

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
                                Log.d(TAG, "=== [Reconnect] SUCCESS: Game restored ${state.roomId}")
                                Log.d(TAG, "  [SYNC] 最终 moveNumber: $serverMoveNumber")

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
                            } catch (e: Exception) {
                                Log.e(TAG, "[Reconnect] FAILED to parse game state: ${e.message}")
                                Log.e(TAG, "[Reconnect] Stack trace: ", e)
                            }
                        }"""

# 找到 GameStartState 处理部分的位置
start_marker = "is GameStateWrapper.GameStartState -> {"
start_idx = content.find(start_marker)

if start_idx == -1:
    print("Could not find GameStartState marker")
    exit(1)

# 找到下一个 is 开头或结束的部分
end_marker = "is GameStateWrapper."
end_idx = content.find(end_marker, start_idx + len(start_marker))

if end_idx == -1:
    print("Could not find end of GameStartState section")
    exit(1)

# 替换
new_content = content[:start_idx] + new_section + "\n" + content[end_idx:]

with open(
    "kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt",
    "w",
) as f:
    f.write(new_content)

print("Fixed reconnect logic!")
print(
    f"Replaced section from line {content[:start_idx].count(chr(10)) + 1} to line {content[:end_idx].count(chr(10)) + 1}"
)
