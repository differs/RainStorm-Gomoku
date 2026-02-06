# Kotlin 客户端更新计划

## 概述

基于 `docs/PROTOCOL_SCHEMA.json` 与当前 Kotlin 客户端代码的对比分析，本文档详细列出需要更新的内容。

---

## 一、客户端消息 (ClientMessages.kt) 修复

### 1.1 Move 消息类型修复

**文件**: `kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ClientMessages.kt`

**问题**: 当前使用 `"move"` 类型，但服务器期望 `"make_move"`

```kotlin
// 当前代码 (第46-52行)
@Serializable
@SerialName("move")  // ❌ 错误
data class Move(
    @SerialName("room_id") val roomId: String,
    val x: Int,
    val y: Int,
    override val timestamp: Long? = null
) : ClientMessage()
```

**修复方案**:
```kotlin
@Serializable
@SerialName("make_move")  // ✅ 正确
data class MakeMove(
    @SerialName("room_id") val roomId: String,
    val x: Int,
    val y: Int,
    override val timestamp: Long? = null
) : ClientMessage()
```

**影响文件**:
- `GameRepository.kt` 第380行: `makeMove()` 函数
- `GameUseCases.kt` (如存在)
- 任何调用 `ClientMessage.Move` 的地方

---

### 1.2 添加 resume_game 消息

**服务器支持**: ✅ 有

**当前状态**: ❌ 缺失

**修复方案**:
```kotlin
@Serializable
@SerialName("resume_game")
data class ResumeGame(
    override val timestamp: Long? = null
) : ClientMessage() {
    @EncodeDefault(EncodeDefault.Mode.NEVER) override val timestamp: Long? = null
}
```

---

### 1.3 移除/修改不兼容的消息

| 消息类型 | 状态 | 操作 |
|---------|------|------|
| `list_pending_games` | 服务器不支持 | 移除或标记为废弃 |
| `reconnect` | 服务器使用 `resume_game` | 重命名为 `ResumeGame` |

---

## 二、服务端消息 (ServerMessages.kt) 补全

### 2.1 添加缺失的消息类

#### 2.1.1 game_start

```kotlin
@Serializable
@SerialName("game_start")
data class GameStart(
    @SerialName("room_id") val roomId: String,
    val board: List<Int>,
    @SerialName("your_color") val yourColor: String,
    @SerialName("opponent_id") val opponentId: String,
    @SerialName("opponent_color") val opponentColor: String,
    @SerialName("next_turn") val nextTurn: String
) : ServerMessage() {
    override val type: String = "game_start"
}
```

#### 2.1.2 your_turn

```kotlin
@Serializable
@SerialName("your_turn")
data class YourTurn(
    @SerialName("room_id") val roomId: String,
    @SerialName("move_number") val moveNumber: Int,
    @SerialName("your_color") val yourColor: String,
    val board: List<Int>
) : ServerMessage() {
    override val type: String = "your_turn"
}
```

#### 2.1.3 opponent_moved

```kotlin
@Serializable
@SerialName("opponent_moved")
data class OpponentMoved(
    @SerialName("room_id") val roomId: String,
    @SerialName("move_number") val moveNumber: Int,
    val x: Int,
    val y: Int,
    val board: List<Int>,
    @SerialName("next_turn") val nextTurn: String,
    val winner: String? = null
) : ServerMessage() {
    override val type: String = "opponent_moved"
}
```

#### 2.1.4 spectator_game_start

```kotlin
@Serializable
@SerialName("spectator_game_start")
data class SpectatorGameStart(
    @SerialName("room_id") val roomId: String,
    val board: List<Int>,
    @SerialName("player_black") val playerBlack: String,
    @SerialName("player_white") val playerWhite: String,
    @SerialName("elo_black") val eloBlack: Int,
    @SerialName("elo_white") val eloWhite: Int,
    @SerialName("next_turn") val nextTurn: String,
    @SerialName("move_number") val moveNumber: Int,
    @SerialName("game_over") val gameOver: Boolean,
    val winner: String? = null
) : ServerMessage() {
    override val type: String = "spectator_game_start"
}
```

#### 2.1.5 spectator_game_over

```kotlin
@Serializable
@SerialName("spectator_game_over")
data class SpectatorGameOver(
    @SerialName("room_id") val roomId: String,
    val winner: String,
    val reason: String,
    @SerialName("final_board") val finalBoard: List<Int>,
    @SerialName("new_elo_black") val newEloBlack: Int,
    @SerialName("new_elo_white") val newEloWhite: Int
) : ServerMessage() {
    override val type: String = "spectator_game_over"
}
```

---

### 2.2 GameOver 消息修复

**当前代码** (第89-99行):
```kotlin
@Serializable
@SerialName("game_over")
data class GameOver(
    @SerialName("room_id") val roomId: String,
    val winner: String? = null,           // ❌ 服务器返回 "black"/"white"/"draw"
    val reason: String,
    @SerialName("new_elo_black") val newEloBlack: Int? = null,
    @SerialName("new_elo_white") val newEloWhite: Int? = null,
    @SerialName("ad_bonus_available") val adBonusAvailable: Boolean
) : ServerMessage()
```

**问题**:
1. 缺少 `final_board` 字段
2. `winner` 解析逻辑需要调整

**修复方案**:
```kotlin
@Serializable
@SerialName("game_over")
data class GameOver(
    @SerialName("room_id") val roomId: String,
    val winner: String,  // "black", "white", 或 "draw"
    val reason: String,  // "five_in_a_row", "resignation", "timeout", "draw"
    @SerialName("final_board") val finalBoard: List<Int>,
    @SerialName("ad_bonus_available") val adBonusAvailable: Boolean,
    @SerialName("new_elo_black") val newEloBlack: Int,
    @SerialName("new_elo_white") val newEloWhite: Int
) : ServerMessage() {
    override val type: String = "game_over"
}
```

---

### 2.3 TurnInfo 修复

**当前代码** (第194-201行):
```kotlin
@Serializable
@SerialName("turn_info")
data class TurnInfo(
    @SerialName("room_id") val roomId: String,
    @SerialName("next_player") val nextPlayer: String,
    @SerialName("can_move") val canMove: Boolean
) : ServerMessage()
```

**状态**: ✅ 已存在，结构正确

---

## 三、GameRepository 消息处理更新

### 3.1 添加新消息处理器

```kotlin
// 在 observeServerMessages() 函数中添加

// GameStart 处理器
webSocketClient.serverMessages
    .filterIsInstance<GameStart>()
    .onEach { start ->
        Log.d(TAG, "GameStart: roomId=${start.roomId}")
        _currentGame.value?.let { current ->
            val boardSize = kotlin.math.sqrt(start.board.size.toDouble()).toInt()
            val board = Board.fromFlatList(start.board, boardSize)
            val myColor = Stone.fromString(start.yourColor)
            val nextPlayer = Stone.fromString(start.nextTurn)
            
            _currentGame.value = current.copy(
                board = board,
                myColor = myColor,
                nextPlayer = nextPlayer
            )
        }
        _gameStatus.value = GameStatus.IN_PROGRESS
    }
    .launchIn(scope)

// YourTurn 处理器
webSocketClient.serverMessages
    .filterIsInstance<YourTurn>()
    .onEach { turn ->
        Log.d(TAG, "YourTurn: roomId=${turn.roomId}")
        _uiEvents.emit(GameViewModel.UiEvent.YourTurn)
    }
    .launchIn(scope)

// OpponentMoved 处理器
webSocketClient.serverMessages
    .filterIsInstance<OpponentMoved>()
    .onEach { moved ->
        Log.d(TAG, "OpponentMoved: x=${moved.x}, y=${moved.y}")
        _currentGame.value?.let { current ->
            val board = Board.fromFlatList(moved.board, 15)
            val newLastMove = Point(moved.x, moved.y)
            val newHistory = (current.lastMovesHistory + newLastMove).takeLast(20)
            
            _currentGame.value = current.copy(
                board = board,
                nextPlayer = Stone.fromString(moved.nextTurn),
                lastMove = newLastMove,
                lastMovesHistory = newHistory,
                moveNumber = moved.moveNumber
            )
        }
    }
    .launchIn(scope)

// SpectatorGameStart 处理器
webSocketClient.serverMessages
    .filterIsInstance<SpectatorGameStart>()
    .onEach { start ->
        Log.d(TAG, "SpectatorGameStart: roomId=${start.roomId}")
        // 切换到观战模式
        _currentGame.value = SpectatorGameRoom(
            id = start.roomId,
            board = Board.fromFlatList(start.board, 15),
            playerBlack = start.playerBlack,
            playerWhite = start.playerWhite,
            eloBlack = start.eloBlack,
            eloWhite = start.eloWhite,
            nextPlayer = Stone.fromString(start.nextTurn),
            moveNumber = start.moveNumber,
            gameOver = start.gameOver,
            winner = start.winner?.let { Stone.fromString(it) }
        )
    }
    .launchIn(scope)

// SpectatorGameOver 处理器
webSocketClient.serverMessages
    .filterIsInstance<SpectatorGameOver>()
    .onEach { over ->
        Log.d(TAG, "SpectatorGameOver: winner=${over.winner}")
        _currentGame.value?.let { current ->
            if (current is SpectatorGameRoom) {
                _currentGame.value = current.copy(
                    board = Board.fromFlatList(over.finalBoard, 15),
                    gameOver = true,
                    winner = Stone.fromString(over.winner)
                )
            }
        }
    }
    .launchIn(scope)
```

---

### 3.2 GameOver 解析逻辑修复

**当前代码** (第192-237行) 需要修复:

```kotlin
// 修复 winner 解析逻辑
val playerOutcome = when (over.winner) {
    "black" -> {
        if (_currentGame.value?.myColor == Stone.BLACK) GameOutcome.WIN
        else GameOutcome.LOSE
    }
    "white" -> {
        if (_currentGame.value?.myColor == Stone.WHITE) GameOutcome.WIN
        else GameOutcome.LOSE
    }
    "draw" -> GameOutcome.DRAW
    else -> GameOutcome.LOSE  // 默认失败
}

// 添加 final_board 解析
val finalBoard = Board.fromFlatList(over.finalBoard, 15)
_currentGame.value = _currentGame.value?.copy(
    board = finalBoard,
    outcome = playerOutcome,
    finalEloChanges = Pair(
        over.newEloWhite - (_player.value?.elo ?: 0),
        over.newEloBlack - (_player.value?.elo ?: 0)
    ),
    adBonusUsed = false,
    adBonusMultiplier = 1.0
)
```

---

## 四、Domain Models 扩展

### 4.1 添加观战游戏模型

```kotlin
// 新文件: kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/domain/model/SpectatorGameRoom.kt

data class SpectatorGameRoom(
    val id: String,
    val board: Board,
    val playerBlack: String,
    val playerWhite: String,
    val eloBlack: Int,
    val eloWhite: Int,
    val nextPlayer: Stone,
    val moveNumber: Int,
    val gameOver: Boolean,
    val winner: Stone?
) {
    val isGameOver: Boolean get() = gameOver
}
```

### 4.2 GameRoom 添加 final_board 字段

```kotlin
data class GameRoom(
    // ... 现有字段 ...
    val finalBoard: Board? = null,  // 新增
) {
    val displayBoard: Board get() = finalBoard ?: board
}
```

### 4.3 添加 Stone.fromString 扩展

```kotlin
// 在 Stone companion object 中添加
companion object {
    // ... 现有方法 ...
    
    fun fromString(value: String): Stone = when (value.lowercase()) {
        "black" -> BLACK
        "white" -> WHITE
        else -> EMPTY
    }
}
```

---

## 五、UI 层更新

### 5.1 观战屏幕

**新建文件**: `presentation/ui/screens/spectator/SpectatorScreen.kt`

```kotlin
@Composable
fun SpectatorScreen(
    gameRoom: SpectatorGameRoom,
    onExit: () -> Unit
) {
    Column {
        Text("观战: ${gameRoom.playerBlack} vs ${gameRoom.playerWhite}")
        Text("ELO: ${gameRoom.eloBlack} - ${gameRoom.eloWhite}")
        Text("回合: ${gameRoom.moveNumber}")
        
        GameBoard(
            board = gameRoom.board,
            lastMove = gameRoom.board.getLastMove(),
            onCellClick = { /* 观战模式不可点击 */ }
        )
        
        if (gameRoom.isGameOver) {
            Text("游戏结束: ${gameRoom.winner}")
        }
        
        Button(onClick = onExit) {
            Text("退出观战")
        }
    }
}
```

### 5.2 GameViewModel 添加观战状态

```kotlin
// 添加新的 StateFlow
private val _spectatorGame = MutableStateFlow<SpectatorGameRoom?>(null)
val spectatorGame: StateFlow<SpectatorGameRoom?> = _spectatorGame.asStateFlow()

// 添加观战相关事件
sealed class UiEvent {
    // ... 现有事件 ...
    data class EnterSpectatorMode(val gameRoom: SpectatorGameRoom) : UiEvent()
}
```

---

## 六、测试更新

### 6.1 单元测试更新

**文件**: `app/src/test/java/com/gomoku/client/DomainModelTests.kt`

```kotlin
@Test
fun `test Stone fromString`() {
    assertEquals(Stone.BLACK, Stone.fromString("black"))
    assertEquals(Stone.WHITE, Stone.fromString("white"))
    assertEquals(Stone.EMPTY, Stone.fromString("unknown"))
}
```

### 6.2 集成测试

**需要测试的消息流**:
1. `spectator_game_start` → 观战模式
2. `spectator_game_over` → 观战结束
3. `your_turn` → 玩家回合通知
4. `opponent_moved` → 对手落子通知

---

## 七、文件变更清单

| 文件 | 操作 | 优先级 |
|------|------|--------|
| `data/dto/ClientMessages.kt` | 修复 Move 类型，添加 ResumeGame | P0 |
| `data/dto/ServerMessages.kt` | 添加缺失消息类，修复 GameOver | P0 |
| `data/repository/GameRepository.kt` | 添加消息处理器 | P0 |
| `domain/model/DomainModels.kt` | 添加扩展方法，添加 finalBoard | P1 |
| `domain/model/SpectatorGameRoom.kt` | 新建文件 | P1 |
| `presentation/viewmodel/GameViewModel.kt` | 添加观战状态 | P1 |
| `presentation/ui/screens/spectator/` | 新建观战屏幕 | P2 |
| `presentation/navigation/NavGraph.kt` | 添加观战路由 | P2 |

---

## 八、优先级排序

### P0 - 必须修复 (阻塞发布)
1. `Move` → `make_move` 类型修复
2. `GameOver` 消息添加 `final_board`
3. `GameRepository` 消息处理器更新

### P1 - 应该实现 (增强功能)
1. 观战功能完整实现
2. `your_turn` / `opponent_moved` 处理器
3. 消息类补全 (`game_start`, `spectator_*`)

### P2 - 建议实现 (体验优化)
1. 观战 UI 屏幕
2. 增强的错误处理
3. 日志优化

---

## 九、风险评估

| 风险 | 等级 | 缓解措施 |
|------|------|----------|
| 服务器消息格式变更 | 中 | 添加版本协商机制 |
| 消息解析失败导致崩溃 | 高 | 添加 null 安全和默认值 |
| 观战模式状态管理复杂 | 中 | 分离观战和游戏状态 |

---

## 十、验证清单

- [ ] Move 消息类型改为 `make_move`
- [ ] GameOver 包含 `final_board`
- [ ] GameRepository 处理所有新消息类型
- [ ] 观战功能可正常进入/退出
- [ ] 单元测试全部通过
- [ ] 与服务器端到端测试通过

---

## 附录 A: 服务器消息完整列表

### 客户端发送 (Client → Server)
1. `handshake` ✅ 已实现
2. `create_room` ✅ 已实现
3. `join_room` ✅ 已实现
4. `quick_match` ✅ 已实现
5. `cancel_match` ✅ 已实现
6. `make_move` ❌ 当前为 `move`
7. `resign` ✅ 已实现
8. `ping` ✅ 已实现
9. `get_stats` ✅ 已实现
10. `get_leaderboard` ✅ 已实现
11. `get_game_history` ✅ 已实现
12. `watch_room` ✅ 已实现
13. `get_turn` ✅ 已实现
14. `request_ad_bonus` ✅ 已实现
15. `resume_game` ❌ 缺失

### 服务器发送 (Server → Client)
1. `handshake_ok` ✅ 已实现
2. `error` ✅ 已实现
3. `room_created` ✅ 已实现
4. `room_joined` ✅ 已实现
5. `match_found` ✅ 已实现
6. `matchmaking_update` ✅ 已实现
7. `game_start` ❌ 缺失
8. `your_turn` ❌ 缺失
9. `opponent_moved` ❌ 缺失
10. `game_over` ⚠️ 部分实现 (缺少 final_board)
11. `game_state` ✅ 已实现
12. `spectator_joined` ✅ 已实现
13. `spectator_game_start` ❌ 缺失
14. `spectator_game_over` ❌ 缺失
15. `turn_info` ✅ 已实现
16. `stats_response` ✅ 已实现
17. `leaderboard_response` ✅ 已实现
18. `game_history_response` ✅ 已实现
19. `ad_bonus_applied` ✅ 已实现

---

## 附录 B: 版本兼容性

| 客户端版本 | 服务器版本 | 兼容性 |
|-----------|-----------|--------|
| v0.x (当前) | v1.0.0 | ⚠️ 不兼容 (move 类型错误) |
| v1.0.0 | v1.0.0 | ✅ 兼容 |

建议在握手消息中添加版本协商:
```kotlin
@Serializable
@SerialName("handshake")
data class Handshake(
    @SerialName("public_key") val publicKey: String,
    override val timestamp: Long? = null,
    @SerialName("client_version") val clientVersion: String = "1.0.0"
) : ClientMessage()
```
