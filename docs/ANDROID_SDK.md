# Rainstorm Gomoku Server - Android SDK 接入文档

## 目录

1. [概述](#概述)
2. [连接配置](#连接配置)
3. [认证流程](#认证流程)
4. [游戏模式](#游戏模式)
5. [游戏协议](#游戏协议)
6. [消息格式详解](#消息格式详解)
7. [广告奖励系统](#广告奖励系统)
8. [断线重连](#断线重连)
9. [观战模式](#观战模式)
10. [错误处理](#错误处理)
11. [ELO积分系统](#elo积分系统)
12. [示例代码](#示例代码)

---

## 概述

Rainstorm Gomoku 是一个实时五子棋对战服务器，支持以下功能：

### 核心功能

| 功能 | 说明 |
|------|------|
| **实时对战** | WebSocket 长连接，低延迟 |
| **快速匹配** | 自动匹配对手 (ELO ±100) |
| **私人房间** | 创建/加入房间，邀请好友 |
| **双模式** | 自由棋 (Freestyle) / 仁珠 (Renju) |
| **广告奖励** | 胜者 2x ELO，败者 0.5x ELO |
| **观战系统** | 实时观看其他对局 |
| **断线重连** | 自动恢复游戏状态 |
| **ELO 天梯** | 全球排名系统 |

### 技术规格

| 项目 | 规格 |
|------|------|
| 协议 | WebSocket (ws:// 或 wss://) |
| 端口 | 8765 |
| 编码 | JSON |
| 棋盘 | 15x15 |
| 认证 | Ed25519 公钥 |

---

## 连接配置

### WebSocket 连接

```kotlin
// Kotlin 示例
val serverUrl = "ws://your-server-ip:8765/ws"
val webSocketClient = OkHttpClient.Builder()
    .readTimeout(30, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .build()

val request = Request.Builder()
    .url(serverUrl)
    .build()

val webSocket = webSocketClient.newWebSocket(request, listener)
```

### 连接状态监听

```kotlin
interface RainstormListener {
    fun onConnected()
    fun onDisconnected(code: Int, reason: String)
    fun onError(exception: Exception)
}
```

---

## 认证流程

### 1. 生成密钥对 (客户端)

```kotlin
// 使用 Ed25519 生成密钥对
val keyPairGenerator = KeyPairGenerator.getInstance("Ed25519")
val keyPair = keyPairGenerator.generateKeyPair()

// 获取公钥 (Hex 编码)
val publicKeyBytes = keyPair.public.encoded
val publicKeyHex = publicKeyBytes.joinToString("") { "%02x".format(it) }

// 注意：公钥需要 32 字节，格式化为 64 字符 Hex 字符串
// 如果不足 32 字节，需要填充
val formattedPublicKey = publicKeyHex.padEnd(64, '0')
```

### 2. 发送握手请求

```json
{
  "type": "handshake",
  "public_key": "01abc123def456...",
  "timestamp": 1699999999
}
```

| 字段 | 类型 | 说明 |
|------|------|------|
| `type` | String |固定值 `"handshake"` |
| `public_key` | String | Ed25519 公钥 (64字符 Hex) |
| `timestamp` | Long | Unix 时间戳 (秒) |

### 3. 服务器响应

```json
{
  "type": "handshake_ok",
  "server_public_key": "...",
  "your_id": "player123...",
  "your_elo": 1000
}
```

| 字段 | 类型 | 说明 |
|------|------|------|
| `type` | String | `"handshake_ok"` |
| `server_public_key` | String | 服务器临时公钥 (用于验证) |
| `your_id` | String | 玩家唯一 ID (后续请求使用) |
| `your_elo` | Integer | 当前 ELO 分数 |

### 认证状态码

| 场景 | 处理方式 |
|------|----------|
| 成功 | 保存 `your_id` 和 `your_elo`，进入主界面 |
| 公钥已存在 | 使用已有账户，无需重新注册 |
| 签名验证失败 | 重新生成密钥对，尝试重连 |

---

## 游戏模式

### 模式 1：快速匹配

客户端发送：
```json
{
  "type": "quick_match",
  "variant": "freestyle"
}
```

| variant | 说明 |
|---------|------|
| `freestyle` | 自由棋 (连五即胜) |
| `renju` | 仁珠 (黑棋有禁手) |

服务器响应 - 匹配中：
```json
{
  "type": "matchmaking_update",
  "status": "searching",
  "queue_size": 5,
  "estimated_wait": 10
}
```

匹配成功：
```json
{
  "type": "match_found",
  "room_id": "abc123...",
  "player_black": "...",
  "player_black_elo": 1000,
  "player_black_country": "CN",
  "player_black_rank_name": "Beginner",
  "player_white": "...",
  "player_white_elo": 1016,
  "player_white_country": "US",
  "player_white_rank_name": "Novice",
  "rules": "freestyle",
  "your_color": "black"
}
```

### 模式 2：创建房间

```json
{
  "type": "create_room",
  "variant": "freestyle"
}
```

响应：
```json
{
  "type": "room_created",
  "room_id": "abc123..."
}
```

### 模式 3：加入房间

```json
{
  "type": "join_room",
  "room_id": "abc123..."
}
```

响应：
```json
{
  "type": "room_joined",
  "room_id": "abc123...",
  "opponent_id": "...",
  "opponent_elo": 1000,
  "opponent_country": "CN",
  "color": "white"
}
```

### 取消匹配

```json
{
  "type": "cancel_match"
}
```

---

## 游戏协议

### 棋盘表示

- 15x15 棋盘 (225 格)
- 使用一维数组表示：`Vec<u8>`
- 索引计算：`index = y * 15 + x`
- 格子值：
  - `0`: 空
  - `1`: 黑棋
  - `2`: 白棋

```kotlin
// Kotlin 棋盘操作
class Board(private val cells: ByteArray = ByteArray(225)) {
    
    fun get(x: Int, y: Int): Int = cells[y * 15 + x].toInt()
    
    fun set(x: Int, y: Int, value: Int) {
        cells[y * 15 + x] = value.toByte()
    }
    
    fun isEmpty(x: Int, y: Int): Boolean = get(x, y) == 0
    
    // 渲染到 View
    fun toDrawable(): Drawable { ... }
}
```

### 游戏开始

```json
{
  "type": "game_start",
  "room_id": "abc123...",
  "board": [0, 0, 0, 1, 0, ...],  // 225 字节
  "your_color": "black",
  "opponent_id": "...",
  "opponent_color": "white",
  "next_turn": "black"
}
```

### 发送落子

```json
{
  "type": "make_move",
  "room_id": "abc123...",
  "x": 7,
  "y": 7
}
```

成功时服务器会发送 `opponent_moved` 给双方

### 收到落子通知

```json
{
  "type": "opponent_moved",
  "room_id": "abc123...",
  "move_number": 5,
  "x": 7,
  "y": 7,
  "board": [...],  // 更新后的棋盘
  "next_turn": "black",
  "winner": null  // 或 "black" 如果游戏结束
}
```

### 轮到你时

```json
{
  "type": "your_turn",
  "room_id": "abc123...",
  "move_number": 5,
  "your_color": "black",
  "board": [...]
}
```

### 认输

```json
{
  "type": "resign",
  "room_id": "abc123..."
}
```

---

## 消息格式详解

### 客户端 → 服务器消息

| 消息类型 | 用途 | 必需参数 |
|---------|------|---------|
| `handshake` | 认证 | public_key, timestamp |
| `quick_match` | 快速匹配 | variant |
| `create_room` | 创建房间 | variant |
| `join_room` | 加入房间 | room_id |
| `cancel_match` | 取消匹配 | 无 |
| `make_move` | 落子 | room_id, x, y |
| `resign` | 认输 | room_id |
| `ping` | 心跳 | timestamp |
| `get_stats` | 获取统计 | player_id (可选) |
| `get_leaderboard` | 排行榜 | limit (可选) |
| `get_game_history` | 战绩 | player_id, limit |
| `watch_room` | 观战 | room_id |
| `resume_game` | 断线重连 | 无 |
| `request_ad_bonus` | 领取广告奖励 | 无 |

### 服务器 → 客户端消息

| 消息类型 | 用途 | 关键字段 |
|---------|------|---------|
| `handshake_ok` | 认证成功 | your_id, your_elo |
| `error` | 错误 | code, message, hint |
| `match_found` | 匹配成功 | room_id, your_color, rules |
| `game_start` | 游戏开始 | board, next_turn |
| `your_turn` | 轮到你 | move_number, board |
| `opponent_moved` | 对手落子 | x, y, board, next_turn |
| `game_over` | 游戏结束 | winner, reason, new_elo |
| `game_state` | 完整棋局状态 | board, next_player |
| `spectator_joined` | 观战者加入 | spectator_count |
| `matchmaking_update` | 匹配状态 | status, queue_size |

---

## 广告奖励系统

### 游戏结束时的 ELO 变化

| 场景 | 基础变化 | 广告奖励后 |
|------|---------|-----------|
| 胜者 | +16 | **+32** (2.0x) |
| 败者 | -16 | **-8** (0.5x) |
| 平局 | 0 | 0 |

### 请求广告奖励

游戏结束后发送：
```json
{
  "type": "request_ad_bonus"
}
```

成功响应：
```json
{
  "type": "ad_bonus_applied",
  "game_id": "abc123...",
  "multiplier": 2.0,
  "elo_change": 32,
  "outcome": "win"
}
```

失败响应：
```json
{
  "type": "error",
  "code": 404,
  "message": "No recent game found",
  "hint": "Play a game first"
}
```

### 广告奖励流程

```
1. 游戏结束 → 收到 game_over 消息
2. 检查 ad_bonus_available: true
3. 播放广告 (客户端实现)
4. 发送 request_ad_bonus
5. 收到 ad_bonus_applied
6. 更新本地 ELO
```

### 注意事项

- 只有 **非平局** 游戏可以领取广告奖励
- 每局游戏只能领取一次
- 必须在游戏结束后 **120秒** 内领取
- 断线重连后仍可领取

---

## 断线重连

### 核心原则：服务端是真相 (Source of Truth)

**客户端不需要保存任何游戏状态！** 断线后重新连接，服务端会返回完整的实时状态。

```
┌─────────────────────────────────────────────────────────────────┐
│                     断线重连流程                                  │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│   1. WebSocket 断开                                              │
│           │                                                      │
│           ▼                                                      │
│   2. 重新建立连接                                                │
│           │                                                      │
│           ▼                                                      │
│   3. 发送 resume_game                                            │
│           │                                                      │
│           ▼                                                      │
│   4. 服务端返回完整状态 ─────────────────────────┐               │
│                                                  │               │
│   ┌─────────────────────────────────────────────┐ │               │
│   │ 如果游戏进行中:                             │ │               │
│   │ 返回 GameStart + 实时棋盘 + 当前轮到谁     │ │               │
│   └─────────────────────────────────────────────┘ │               │
│                                                  │               │
│   ┌─────────────────────────────────────────────┐ │               │
│   │ 如果游戏已结束:                             │ │               │
│   │ 返回 GameOver + 最终棋盘 + ELO 变化         │ │               │
│   └─────────────────────────────────────────────┘ │               │
│                                                  │               │
│           ▼                                      │               │
│   5. 客户端直接使用服务端返回的状态                 │               │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

### 发送重连请求

```json
{
  "type": "resume_game"
}
```

### 响应 1：游戏进行中 (GameStart)

如果游戏还在进行中，服务端返回 `game_start` 格式：

```json
{
  "type": "game_start",
  "room_id": "abc123...",
  "board": [0, 0, 1, 0, 0, ...],  // ← 服务端实时棋盘
  "your_color": "black",             // ← 你的颜色
  "opponent_id": "...",
  "opponent_color": "white",
  "next_turn": "white"              // ← 当前轮到谁
}
```

### 响应 2：游戏已结束 (GameOver)

如果游戏已经结束，服务端返回 `game_over` 格式：

```json
{
  "type": "game_over",
  "room_id": "abc123...",
  "winner": "black",                 // "black" | "white" | "draw"
  "reason": "five_in_a_row",        // 胜因
  "final_board": [...],             // ← 最终棋盘
  "ad_bonus_available": true,        // 是否可领广告奖励
  "new_elo_black": 984,
  "new_elo_white": 1016
}
```

### 服务端自动查找玩家

如果客户端不知道自己在哪个房间：

```rust
// 服务端会遍历所有房间查找该玩家
for entry in state.rooms.iter() {
    let room_handle = entry.value();
    room_handle.send(GetFullState { player_id: pid });
}
```

**客户端只需要发送 `resume_game`，服务端会自动找到玩家所在的房间。**

### 客户端实现

```kotlin
class RainstormClient {

    /**
     * 断线重连
     * @return 重连结果，直接使用服务端返回的状态
     */
    suspend fun resumeGame(): ResumeResult {
        // 1. 重新建立 WebSocket 连接
        if (!connectWebSocket()) {
            return ResumeResult.Failed("连接失败")
        }

        // 2. 重新握手
        if (!handshake()) {
            return ResumeResult.Failed("认证失败")
        }

        // 3. 发送 resume_game，信任服务端的返回
        return sendResumeGame()
    }

    private suspend fun sendResumeGame(): ResumeResult {
        val message = """{"type": "resume_game"}"""

        return when (val response = sendAndWait(message)) {
            // 响应 1：游戏进行中
            is GameStart -> {
                ResumeResult.GameInProgress(
                    roomId = response.room_id,
                    board = response.board,          // ← 直接使用
                    color = response.your_color,
                    nextTurn = response.next_turn
                )
            }

            // 响应 2：游戏已结束
            is GameOver -> {
                ResumeResult.GameEnded(
                    winner = response.winner,
                    reason = response.reason,
                    board = response.final_board,    // ← 直接使用
                    adBonusAvailable = response.ad_bonus_available,
                    newEloBlack = response.new_elo_black,
                    newEloWhite = response.new_elo_white
                )
            }

            is Error -> ResumeResult.Failed(response.message)

            else -> ResumeResult.Failed("未知响应")
        }
    }
}

/**
 * 重连结果密封类
 * 客户端无条件信任服务端返回的状态
 */
sealed class ResumeResult {
    data class GameInProgress(
        val roomId: String,
        val board: ByteArray,
        val color: String,
        val nextTurn: String
    ) : ResumeResult()

    data class GameEnded(
        val winner: String,
        val reason: String,
        val board: ByteArray,
        val adBonusAvailable: Boolean,
        val newEloBlack: Int,
        val newEloWhite: Int
    ) : ResumeResult()

    data class Failed(val message: String) : ResumeResult()
}
```

### ViewModel 层实现

```kotlin
class GameViewModel(
    private val client: RainstormClient
) : ViewModel() {

    private val _gameState = MutableLiveData<GameUiState>()
    val gameState: LiveData<GameUiState> = _gameState

    /**
     * 断线后调用
     * 只需要调用一次，信任服务端的返回
     */
    fun reconnect() {
        viewModelScope.launch {
            _gameState.value = GameUiState.Reconnecting

            when (val result = client.resumeGame()) {
                is ResumeResult.GameInProgress -> {
                    // 游戏进行中，直接使用服务端状态
                    _gameState.value = GameUiState.Playing(
                        roomId = result.roomId,
                        board = Board.fromByteArray(result.board),  // ← 用服务端的
                        myColor = result.color,
                        nextTurn = result.nextTurn
                    )
                }

                is ResumeResult.GameEnded -> {
                    // 游戏已结束，显示结果
                    _gameState.value = GameUiState.GameOver(
                        winner = result.winner,
                        reason = result.reason,
                        finalBoard = Board.fromByteArray(result.board),  // ← 用服务端的
                        adBonusAvailable = result.adBonusAvailable,
                        newEloBlack = result.newEloBlack,
                        newEloWhite = result.newEloWhite
                    )
                }

                is ResumeResult.Failed -> {
                    _gameState.value = GameUiState.Error(result.message)
                }
            }
        }
    }
}

/**
 * UI 状态密封类
 */
sealed class GameUiState {
    object Loading : GameUiState()
    object Reconnecting : GameUiState()
    data class Playing(
        val roomId: String,
        val board: Board,
        val myColor: String,
        val nextTurn: String
    ) : GameUiState()
    data class GameOver(
        val winner: String,
        val reason: String,
        val finalBoard: Board,
        val adBonusAvailable: Boolean,
        val newEloBlack: Int,
        val newEloWhite: Int
    ) : GameUiState()
    data class Error(val message: String) : GameUiState()
}
```

### Activity 层处理

```kotlin
class GameActivity : AppCompatActivity() {

    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 监听状态变化
        viewModel.gameState.observe(this) { state ->
            when (state) {
                is GameUiState.Reconnecting -> {
                    showReconnectingOverlay()
                }

                is GameUiState.Playing -> {
                    hideReconnectingOverlay()
                    boardView.setBoard(state.board)           // ← 用服务端的
                    statusText.text = if (state.nextTurn == state.myColor) {
                        "轮到你落子"
                    } else {
                        "等待对手..."
                    }
                }

                is GameUiState.GameOver -> {
                    hideReconnectingOverlay()
                    showGameOverDialog(state)                  // ← 用服务端的
                }

                is GameUiState.Error -> {
                    hideReconnectingOverlay()
                    showError(state.message)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 如果需要重连（WebSocket 可能已断开）
        if (needsReconnect()) {
            viewModel.reconnect()
        }
    }
}
```

### 关键原则

| 客户端 | 服务端 | 说明 |
|--------|--------|------|
| ❌ 不保存棋盘 | ✅ 返回实时 board | 服务端知道当前棋盘 |
| ❌ 不保存轮次 | ✅ 返回 next_turn | 服务端知道轮到谁 |
| ❌ 不保存房间号 | ✅ 自动查找房间 | 服务端遍历所有房间 |
| ❌ 不猜测状态 | ✅ 返回 GameOver | 服务端知道游戏是否结束 |

**一句话总结：发送 `resume_game`，无条件信任服务端的返回。**

### 最佳实践

```kotlin
// ✅ 正确：信任服务端
val state = client.resumeGame()
boardView.setBoard(state.board)

// ❌ 错误：自己保存状态
val savedBoard = prefs.getString("saved_board", null)  // 不需要！
```

### 重连检查点

| 服务端返回 | 客户端处理 |
|-----------|-----------|
| `GameStart` | 直接渲染棋盘，使用 `next_turn` 判断是否轮到你 |
| `GameOver` | 显示游戏结果，显示 ELO 变化，提示领取广告奖励 |
| 失败 | 显示错误，引导用户重试 |

---

## 观战模式

### 进入观战

```json
{
  "type": "watch_room",
  "room_id": "abc123..."
}
```

### 观战者收到的消息

1. **立即收到当前棋局状态**：
```json
{
  "type": "game_state",
  "room_id": "abc123...",
  "board": [...],
  "next_player": "black",
  "move_number": 25,
  "player_black": "...",
  "player_white": "...",
  "game_over": false
}
```

2. **实时更新** (与玩家相同)：
   - `your_turn` / `opponent_moved`
   - `game_over`

3. **观战者加入通知**：
```json
{
  "type": "spectator_joined",
  "room_id": "abc123...",
  "spectator_id": "...",
  "spectator_count": 3
}
```

### 观战限制

- 观战者 **不能** 落子
- 观战者 **不能** 认输
- 观战者可以随时离开

---

## 错误处理

### 错误消息格式

```json
{
  "type": "error",
  "code": 400,
  "message": "Invalid move",
  "hint": "Position is occupied"
}
```

### 错误码列表

| code | message | 说明 |
|------|---------|------|
| 400 | Invalid move | 无效落子 (已占用/越界) |
| 401 | Not your turn | 还没轮到你 |
| 403 | Not in game | 不在游戏中 |
| 404 | Room not found | 房间不存在 |
| 404 | No recent game found | 无最近游戏 |
| 409 | Already claimed | 已领取过广告奖励 |
| 409 | Already in queue | 已在队列中 |
| 500 | Internal error | 服务器内部错误 |

### 客户端错误处理

```kotlin
fun handleError(message: ErrorMessage) {
    when (message.code) {
        400 -> handleInvalidMove(message)
        401 -> showToast("还没轮到你")
        404 -> handleNotFound(message)
        409 -> showToast(message.message)
        500 -> reportServerError(message)
    }
}
```

### 重连策略

```kotlin
object ReconnectPolicy {
    val maxAttempts = 10
    val initialDelay = 1000L  // 1秒
    val maxDelay = 30000L      // 30秒
    val multiplier = 1.5
}

fun getReconnectDelay(attempt: Int): Long {
    val delay = ReconnectPolicy.initialDelay * 
        Math.pow(ReconnectPolicy.multiplier.toDouble(), attempt.toDouble())
    return minOf(delay.toLong(), ReconnectPolicy.maxDelay)
}
```

---

## ELO 积分系统

### ELO 计算公式

```
E = 1 / (1 + 10 ^ ((Rb - Ra) / 400))

K = 32 (常数)
新分数 = 旧分数 + K × (实际得分 - 预期得分)
```

### 等级表

| ELO 范围 | 等级名称 |
|----------|---------|
| 0-599 | Beginner |
| 600-899 | Novice |
| 900-1199 | Intermediate |
| 1200-1499 | Advanced |
| 1500-1799 | Expert |
| 1800+ | Master |

### 获取玩家统计

```json
// 请求
{"type": "get_stats", "player_id": null}  // 自己
{"type": "get_stats", "player_id": "abc123"}  // 其他人

// 响应
{
  "type": "stats_response",
  "player_id": "abc123",
  "elo": 1250,
  "wins": 45,
  "losses": 30,
  "draws": 5,
  "streak": 3,
  "max_streak": 7,
  "rank_name": "Advanced",
  "country": "CN"
}
```

### 排行榜

```json
// 请求
{"type": "get_leaderboard", "limit": 10}

// 响应
{
  "type": "leaderboard_response",
  "players": [
    {"player_id": "...", "elo": 2000, "wins": 100, "country": "KR"},
    {"player_id": "...", "elo": 1950, "wins": 95, "country": "CN"},
    ...
  ]
}
```

### 战绩查询

```json
// 请求
{"type": "get_game_history", "player_id": null, "limit": 20}

// 响应
{
  "type": "game_history_response",
  "games": [
    {
      "id": "abc123",
      "opponent": "...",
      "result": "win",
      "your_elo": 1016,
      "elo_change": 16,
      "created_at": "2026-01-01T12:00:00Z"
    },
    ...
  ]
}
```

---

## 示例代码

### 完整 Kotlin 实现

```kotlin
package com.example.gomoku

import android.util.Log
import okhttp3.*
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.security.KeyPairGenerator
import java.security.spec.X509EncodedKeySpec
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class RainstormClient(private val serverUrl: String) {
    
    private var webSocket: WebSocket? = null
    private var playerId: String? = null
    private var currentRoomId: String? = null
    private var currentColor: String? = null
    private var isMyTurn = false
    private var gameStateListener: GameStateListener? = null
    
    interface GameStateListener {
        fun onConnected(playerId: String, elo: Int)
        fun onGameStart(roomId: String, color: String, board: ByteArray)
        fun onYourTurn(moveNumber: Int)
        fun onOpponentMoved(x: Int, y: Int, board: ByteArray)
        fun onGameOver(winner: String, reason: String, newEloBlack: Int, newEloWhite: Int)
        fun onError(code: Int, message: String)
        fun onDisconnected()
    }
    
    // 连接服务器
    suspend fun connect(): Boolean = suspendCoroutine { continuation ->
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                continuation.resume(true)
            }
            
            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(JSONObject(text))
            }
            
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                gameStateListener?.onDisconnected()
            }
            
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                continuation.resume(false)
            }
        }
        
        webSocket = OkHttpClient.Builder()
            .pingInterval(30, TimeUnit.SECONDS)
            .build()
            .newWebSocket(Request.Builder().url(serverUrl).build(), listener)
    }
    
    // 认证握手
    suspend fun handshake(): Boolean {
        // 生成 Ed25519 密钥对
        val keyPair = generateKeyPair()
        val publicKeyHex = encodePublicKey(keyPair.public)
        
        val message = JSONObject().apply {
            put("type", "handshake")
            put("public_key", publicKeyHex)
            put("timestamp", System.currentTimeMillis() / 1000)
        }
        
        return sendAndWait(message.toString()) { type ->
            type == "handshake_ok"
        }
    }
    
    // 快速匹配
    suspend fun quickMatch(variant: String = "freestyle"): Boolean {
        val message = JSONObject().apply {
            put("type", "quick_match")
            put("variant", variant)
        }
        return sendMessage(message.toString())
    }
    
    // 落子
    suspend fun makeMove(x: Int, y: Int): Boolean {
        val message = JSONObject().apply {
            put("type", "make_move")
            put("room_id", currentRoomId)
            put("x", x)
            put("y", y)
        }
        return sendMessage(message.toString())
    }
    
    // 认输
    suspend fun resign(): Boolean {
        val message = JSONObject().apply {
            put("type", "resign")
            put("room_id", currentRoomId)
        }
        return sendMessage(message.toString())
    }
    
    // 请求广告奖励
    suspend fun requestAdBonus(): Boolean {
        return sendMessage("""{"type": "request_ad_bonus"}""")
    }
    
    // 断线重连
    suspend fun resumeGame(): Boolean {
        return sendMessage("""{"type": "resume_game"}""")
    }
    
    private fun handleMessage(msg: JSONObject) {
        when (val type = msg.getString("type")) {
            "handshake_ok" -> {
                playerId = msg.getString("your_id")
                val elo = msg.getInt("your_elo")
                gameStateListener?.onConnected(playerId!!, elo)
            }
            
            "game_start" -> {
                currentRoomId = msg.getString("room_id")
                currentColor = msg.getString("your_color")
                val board = msg.getJSONArray("board")
                val boardBytes = ByteArray(board.length())
                for (i in boardBytes.indices) {
                    boardBytes[i] = board.getInt(i).toByte()
                }
                gameStateListener?.onGameStart(currentRoomId!!, currentColor!!, boardBytes)
            }
            
            "your_turn" -> {
                isMyTurn = true
                val moveNumber = msg.getInt("move_number")
                gameStateListener?.onYourTurn(moveNumber)
            }
            
            "opponent_moved" -> {
                val x = msg.getInt("x")
                val y = msg.getInt("y")
                val board = msg.getJSONArray("board")
                val boardBytes = ByteArray(board.length())
                for (i in boardBytes.indices) {
                    boardBytes[i] = board.getInt(i).toByte()
                }
                isMyTurn = false
                gameStateListener?.onOpponentMoved(x, y, boardBytes)
            }
            
            "game_over" -> {
                val winner = msg.getString("winner")
                val reason = msg.getString("reason")
                val newEloBlack = msg.getInt("new_elo_black")
                val newEloWhite = msg.getInt("new_elo_white")
                gameStateListener?.onGameOver(winner, reason, newEloBlack, newEloWhite)
            }
            
            "error" -> {
                val code = msg.getInt("code")
                val message = msg.getString("message")
                gameStateListener?.onError(code, message)
            }
        }
    }
    
    private fun sendMessage(message: String): Boolean {
        return webSocket?.send(message) ?: false
    }
    
    private suspend fun sendAndWait(
        message: String,
        condition: (String) -> Boolean
    ): Boolean = suspendCoroutine { /* 实现等待逻辑 */ }
    
    private fun generateKeyPair(): java.security.KeyPair {
        val keyPairGenerator = KeyPairGenerator.getInstance("Ed25519")
        return keyPairGenerator.generateKeyPair()
    }
    
    private fun encodePublicKey(publicKey: java.security.PublicKey): String {
        val bytes = publicKey.encoded
        return bytes.joinToString("") { "%02x".format(it) }.padEnd(64, '0')
    }
    
    fun setGameStateListener(listener: GameStateListener) {
        gameStateListener = listener
    }
    
    fun disconnect() {
        webSocket?.close(1000, "Client closed")
    }
}
```

### 棋盘 View 实现

```kotlin
class GomokuBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    
    private val boardSize = 15
    private val cellSize = 40f
    private val board = ByteArray(225) { 0 }
    private var lastMove: Pair<Int, Int>? = null
    private var onCellClickListener: ((Int, Int) -> Unit)? = null
    
    fun setBoard(boardData: ByteArray) {
        System.arraycopy(boardData, 0, board, 0, board.size)
        invalidate()
    }
    
    fun setLastMove(x: Int, y: Int) {
        lastMove = Pair(x, y)
        invalidate()
    }
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val paint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        
        // 绘制棋盘线
        for (i in 0 until boardSize) {
            val pos = i * cellSize + cellSize / 2
            canvas.drawLine(pos, cellSize / 2, pos, boardSize * cellSize - cellSize / 2, paint)
            canvas.drawLine(cellSize / 2, pos, boardSize * cellSize - cellSize / 2, pos, paint)
        }
        
        // 绘制棋子
        for (y in 0 until boardSize) {
            for (x in 0 until boardSize) {
                val cell = board[y * boardSize + x]
                if (cell != 0.toByte()) {
                    val cx = x * cellSize + cellSize / 2
                    val cy = y * cellSize + cellSize / 2
                    
                    val stonePaint = Paint().apply {
                        color = if (cell == 1.toByte()) Color.BLACK else Color.WHITE
                        style = Paint.Style.FILL
                    }
                    
                    // 画阴影
                    canvas.drawCircle(cx + 2, cy + 2, cellSize / 2 - 4, Paint().apply {
                        color = Color.argb(30, 0, 0, 0)
                        style = Paint.Style.FILL
                    })
                    
                    // 画棋子
                    canvas.drawCircle(cx, cy, cellSize / 2 - 4, stonePaint)
                    
                    // 标记最后一手
                    if (lastMove?.first == x && lastMove?.second == y) {
                        canvas.drawCircle(cx, cy, 6f, Paint().apply {
                            color = Color.RED
                            style = Paint.Style.STROKE
                            strokeWidth = 3f
                        })
                    }
                }
            }
        }
    }
    
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val x = (event.x / cellSize).toInt()
            val y = (event.y / cellSize).toInt()
            
            if (x in 0 until boardSize && y in 0 until boardSize) {
                onCellClickListener?.invoke(x, y)
            }
        }
        return true
    }
    
    fun setOnCellClickListener(listener: (Int, Int) -> Unit) {
        onCellClickListener = listener
    }
}
```

### Activity 实现

```kotlin
class GameActivity : AppCompatActivity(), RainstormClient.GameStateListener {
    
    private lateinit var client: RainstormClient
    private lateinit var boardView: GomokuBoardView
    private lateinit var statusText: TextView
    private var myColor: String? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)
        
        boardView = findViewById(R.id.boardView)
        statusText = findViewById(R.id.statusText)
        
        boardView.setOnCellClickListener { x, y ->
            if (boardView.getCell(x, y) == 0) {
                client.makeMove(x, y)
            }
        }
        
        client = RainstormClient("ws://your-server:8765/ws")
        client.setGameStateListener(this)
        
        lifecycleScope.launch {
            if (client.connect() && client.handshake()) {
                client.quickMatch()
            }
        }
    }
    
    override fun onConnected(playerId: String, elo: Int) {
        runOnUiThread {
            statusText.text = "已连接! ELO: $elo"
        }
    }
    
    override fun onGameStart(roomId: String, color: String, board: ByteArray) {
        runOnUiThread {
            myColor = color
            boardView.setBoard(board)
            statusText.text = "游戏开始! 你是 $color"
        }
    }
    
    override fun onYourTurn(moveNumber: Int) {
        runOnUiThread {
            statusText.text = "轮到你落子 (#$moveNumber)"
        }
    }
    
    override fun onOpponentMoved(x: Int, y: Int, board: ByteArray) {
        runOnUiThread {
            boardView.setBoard(board)
            boardView.setLastMove(x, y)
            statusText.text = "对手落在 ($x, $y)"
        }
    }
    
    override fun onGameOver(winner: String, reason: String, newEloBlack: Int, newEloWhite: Int) {
        runOnUiThread {
            val result = if (winner == myColor) "获胜!" else if (winner == "draw") "平局" else "落败"
            statusText.text = "游戏结束: $result\nELO: $newEloBlack / $newEloWhite"
            
            // 显示广告奖励对话框
            showAdBonusDialog()
        }
    }
    
    override fun onError(code: Int, message: String) {
        runOnUiThread {
            Toast.makeText(this, "错误 [$code]: $message", Toast.LENGTH_SHORT).show()
        }
    }
    
    override fun onDisconnected() {
        runOnUiThread {
            Toast.makeText(this, "连接断开，正在重连...", Toast.LENGTH_SHORT).show()
            // 实现重连逻辑
        }
    }
    
    private fun showAdBonusDialog() {
        AlertDialog.Builder(this)
            .setTitle("游戏结束")
            .setMessage("观看广告可获得额外 ELO 奖励!\n胜者: 2x ELO\n败者: 0.5x ELO 损失")
            .setPositiveButton("观看广告") { _, _ ->
                lifecycleScope.launch {
                    client.requestAdBonus()
                }
            }
            .setNegativeButton("跳过", null)
            .show()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        client.disconnect()
    }
}
```

---

## 附录 A：完整消息字段参考

### 消息类型一览

| 方向 | 消息类型 | 描述 |
|------|---------|------|
| C→S | `handshake` | 认证握手 |
| S→C | `handshake_ok` | 认证成功 |
| C→S | `quick_match` | 快速匹配 |
| S→C | `match_found` | 匹配成功 |
| C→S | `make_move` | 落子 |
| S→C | `your_turn` | 轮到你 |
| S→C | `opponent_moved` | 对手落子 |
| S→C | `game_over` | 游戏结束 |
| C→S | `resume_game` | 断线重连 |
| C→S | `request_ad_bonus` | 领取广告奖励 |
| S→C | `ad_bonus_applied` | 广告奖励已发放 |

### Optional 字段说明

以下字段在某些情况下可能不存在，客户端应做好空值处理：

| 消息 | 字段 | 说明 |
|------|------|------|
| `error` | `hint` | 错误提示，可选 |
| `matchmaking_update` | `estimated_wait` | 预计等待时间，可选 |
| `opponent_moved` | `winner` | 游戏结束时才存在 |
| `GetStats` | `player_id` | 查询自己时可省略 |
| `GetLeaderboard` | `limit` | 可省略，默认为 10 |

### 数据类型对照表

| JSON 类型 | Kotlin 类型 | Rust 类型 |
|----------|-----------|----------|
| String | String | String |
| Integer | Int | i32 / u32 / u8 |
| Number | Double | f64 |
| Boolean | Boolean | bool |
| Array | List / ByteArray | Vec<T> |
| Object | data class | struct |
| null | null? | Option<T> |

### 字段命名约定

- **蛇形命名**：`room_id`, `your_elo`, `player_black`
- **Kotlin 映射**：自动转为 `camelCase` (`roomId`, `yourElo`, `playerBlack`)

### 游戏状态值

| 字段 | 可能的值 |
|------|---------|
| `your_color` / `opponent_color` | `"black"`, `"white"` |
| `next_turn` | `"black"`, `"white"` |
| `winner` | `"black"`, `"white"`, `"draw"`, `null` |
| `reason` | `"five_in_a_row"`, `"resignation"`, `"timeout"`, `"draw"` |
| `variant` / `rules` | `"freestyle"`, `"renju"` |
| `status` (matchmaking) | `"searching"`, `"matched"` |

### 错误码完整列表

| code | message | 说明 |
|------|---------|------|
| 400 | Invalid move | 无效落子 |
| 400 | Position is occupied | 位置已占用 |
| 400 | Out of bounds | 超出棋盘范围 |
| 401 | Not your turn | 还没轮到你 |
| 403 | Not in game | 不在游戏中 |
| 403 | Not in room | 不在房间中 |
| 404 | Room not found | 房间不存在 |
| 404 | No recent game found | 无最近游戏 |
| 409 | Already in queue | 已在队列中 |
| 409 | Already claimed | 已领取过广告奖励 |
| 500 | Internal error | 服务器内部错误 |

---

## 附录 B：棋盘坐标系统

### 棋盘表示

```
15x15 棋盘坐标系:

    0   1   2   3   4   5   6   7   8   9  10  11  12  13  14  (x)
  ┌───┬───┬───┬───┬───┬───┬───┬───┬───┬───┬───┬───┬───┬───┬───┐
0 │   │   │   │   │   │   │   │   │   │   │   │   │   │   │   │
  ├───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┤
1 │   │   │   │   │   │   │   │   │   │   │   │   │   │   │   │
  ├───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┤
...│   │   │   │   │   │   │   │   │   │   │   │   │   │   │   │
  ├───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┤
7 │   │   │ ● │   │   │   │   │ ○ │   │   │   │   │   │   │   │  ← 中心点 (7,7)
  ├───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┤
...│   │   │   │   │   │   │   │   │   │   │   │   │   │   │   │
  ├───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┼───┤
14│   │   │   │   │   │   │   │   │   │   │   │   │   │   │   │
  └───┴───┴───┴───┴───┴───┴───┴───┴───┴───┴───┴───┴───┴───┘
  (y)
```

### 棋盘数组表示

- **一维数组**: 225 个元素的 `ByteArray`
- **索引计算**: `index = y * 15 + x`
- **示例**: `(7, 7)` → `index = 7 * 15 + 7 = 112`

```kotlin
// 坐标转换
fun boardIndex(x: Int, y: Int): Int = y * 15 + x
fun indexToX(index: Int): Int = index % 15
fun indexToY(index: Int): Int = index / 15

// 棋盘值
const val EMPTY = 0.toByte()
const val BLACK = 1.toByte()
const val WHITE = 2.toByte()
```

---

## 附录 C：常见问题 (FAQ)

**Q: WebSocket 连接自动断开?**

A: 服务器每 30 秒发送 Ping，客户端需要响应。建议实现心跳机制。

**Q: 收到 "Position is occupied" 错误?**

A: 落子前检查 `board[y * 15 + x] == 0`。

**Q: 如何处理游戏超时?**

A: 使用 `move_timeout_seconds` 配置 (默认 60 秒)，超时自动判负。

**Q: Renju 禁手规则?**

A: 黑棋不能下: 长连(>5)、双三、双四。服务器会拒绝禁手。

**Q: 字段大小写不一致?**

A: JSON 使用蛇形 (`room_id`)，Kotlin/Python 自动映射为驼峰 (`roomId`)，无需手动转换。

**Q: Optional 字段如何处理?**

A: 使用 `?.` 安全调用或 `getOrNull()`，例如: `msg.getString("hint") ?: "未知错误"`

**Q: 如何判断游戏是否结束?**

A: 检查 `winner` 字段:
- `winner == "black"` → 黑胜
- `winner == "white"` → 白胜  
- `winner == "draw"` → 平局
- `winner == null` → 游戏进行中

---

## 版本历史

| 版本 | 日期 | 更新 |
|------|------|------|
| 1.0.0 | 2026-01 | 初始版本 |
| 1.1.0 | 2026-02 | 添加广告奖励、断线重连 |
| 1.2.0 | 2026-02 | 添加观战模式、修复文档字段 |
| 1.3.0 | 2026-02 | 添加完整消息参考、FAQ |

---

*文档版本: 1.3.0*
*最后更新: 2026-02-06*
