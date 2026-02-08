# Gomoku 落子时间限制 - 实现指南

## 快速概览

### 核心概念
```
黑棋开始 → 60秒倒计时 → 落子 → 对手开始 → 60秒倒计时 → 落子 ...

如果玩家 60秒内没有落子 → 自动认负 → 对手获胜
```

### 系统组成

| 组件 | 职责 |
|------|------|
| **服务器** | 计时、检测超时、生成超时消息 |
| **客户端** | 显示倒计时、计算用时 |
| **数据库** | 记录每步用时 |
| **消息协议** | 传递时间信息 |

---

## 服务器实现概要

### 1. 数据模型 (Rust)

```rust
// 在 RoomState 添加
pub struct MoveTimerState {
    pub turn_started_at: i64,      // 回合开始时间（毫秒）
    pub current_player_id: u32,    // 当前玩家ID
    pub move_times: Vec<f32>,      // 每步用时（秒）
}

// 在 make_move 请求中添加
pub struct MakeMoveRequest {
    pub x: u8,
    pub y: u8,
    pub move_time: f32,            // 客户端计算的用时（秒）
}

// 在 your_turn 消息中添加
pub struct YourTurnMessage {
    pub type: "your_turn",
    pub time_limit: u32,           // 总时间限制（秒）
    pub elapsed_time: u32,         // 已消耗时间（秒）
    pub remaining_time: u32,       // 剩余时间（秒）
    pub opponent_move_time: u32,   // 对手上步用时（秒）
}
```

### 2. 关键函数

```rust
// 开始新回合
fn start_turn(room: &mut RoomState, player_id: u32) {
    room.move_timer.turn_started_at = current_timestamp_millis();
    room.move_timer.current_player_id = player_id;
}

// 处理落子请求
async fn handle_make_move(room: &mut RoomState, req: MakeMoveRequest) -> Result<()> {
    // 1. 检查超时
    let elapsed = elapsed_since_turn_start_secs(room);
    if elapsed > 60.0 + 2.0 {  // 60秒 + 2秒缓冲
        return Err("move_timeout");
    }
    
    // 2. 验证棋盘和玩家
    validate_move(&room.board, req.x, req.y)?;
    
    // 3. 记录用时
    room.move_timer.move_times.push(elapsed);
    
    // 4. 应用落子
    room.board.place_stone(req.x, req.y);
    
    // 5. 检查胜负
    if let Some(winner) = check_winner(&room.board) {
        return send_game_over_message(winner);
    }
    
    // 6. 切换到对手
    let next_player = toggle_player(room.current_player_id);
    start_turn(room, next_player);
    
    Ok(())
}

// 自动超时检查（定时任务）
async fn check_move_timeouts() {
    loop {
        tokio::time::sleep(Duration::from_millis(500)).await;
        
        for room in ROOM_REGISTRY.values() {
            let elapsed = elapsed_since_turn_start_secs(room);
            
            if elapsed > 60.0 + 2.0 {
                // 触发超时
                let loser = room.move_timer.current_player_id;
                let winner = get_opponent_id(loser);
                
                send_move_timeout_message(room, loser, winner, elapsed);
                end_game(room, winner, "move_timeout");
            }
        }
    }
}
```

### 3. 消息处理示例

```rust
// 向当前玩家发送 your_turn
fn send_your_turn_message(room: &RoomState, player_id: u32) {
    let elapsed = elapsed_since_turn_start_secs(room);
    let remaining = 60 - elapsed as u32;
    let opponent_move = room.move_timer.move_times.last().copied().unwrap_or(0.0) as u32;
    
    let msg = json!({
        "type": "your_turn",
        "time_limit": 60,
        "elapsed_time": elapsed as u32,
        "remaining_time": remaining,
        "opponent_move_time": opponent_move as u32,
        "timestamp": current_timestamp_millis()
    });
    
    send_to_player(player_id, msg);
}

// 发送超时消息
fn send_move_timeout_message(room: &RoomState, loser: u32, winner: u32, actual_time: f32) {
    let msg = json!({
        "type": "move_timeout",
        "player_id": loser,
        "winner": winner,
        "actual_time": actual_time,
        "reason": "move_timeout",
        "timestamp": current_timestamp_millis()
    });
    
    broadcast_to_room(room, msg);
}
```

---

## 客户端实现概要

### 1. Kotlin 倒计时逻辑

```kotlin
class GameTimerManager(
    private val scope: CoroutineScope
) {
    private var turnStartedAt = 0L
    private var moveTimeLimit = 60
    
    private val _remainingTimeFlow = MutableStateFlow(moveTimeLimit)
    val remainingTimeFlow: StateFlow<Int> = _remainingTimeFlow.asStateFlow()
    
    fun startTurn(timeLimit: Int = 60) {
        moveTimeLimit = timeLimit
        turnStartedAt = System.currentTimeMillis()
        
        scope.launch {
            while (true) {
                val remaining = getRemainingSeconds()
                _remainingTimeFlow.emit(remaining)
                
                if (remaining <= 0) break
                
                delay(100)  // 每100ms更新一次
            }
        }
    }
    
    private fun getRemainingSeconds(): Int {
        val elapsed = (System.currentTimeMillis() - turnStartedAt) / 1000
        return maxOf(0, (moveTimeLimit - elapsed).toInt())
    }
    
    fun getElapsedSeconds(): Float {
        val elapsed = (System.currentTimeMillis() - turnStartedAt) / 1000.0
        return minOf(elapsed.toFloat(), moveTimeLimit.toFloat())
    }
}
```

### 2. UI 显示

```kotlin
@Composable
fun GameTimer(
    remainingTime: Int,
    isMyTurn: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(Color.White)
            .border(1.dp, Color.Gray)
            .padding(12.dp)
    ) {
        Text(
            text = if (isMyTurn) "你的时间" else "对手思考中",
            style = MaterialTheme.typography.labelMedium
        )
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 倒计时数字
            Text(
                text = "$remainingTime s",
                style = MaterialTheme.typography.headlineMedium,
                color = when {
                    remainingTime > 30 -> Color.Green
                    remainingTime > 10 -> Color.Yellow
                    else -> Color.Red
                }
            )
            
            // 进度条
            LinearProgressIndicator(
                progress = (60 - remainingTime) / 60f,
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .padding(start = 12.dp)
            )
        }
    }
}
```

### 3. 落子时记录用时

```kotlin
// 在玩家落子时
fun makeMove(x: Int, y: Int) {
    val moveTime = gameTimer.getElapsedSeconds()
    
    val request = MakeMoveRequest(
        x = x,
        y = y,
        move_time = moveTime
    )
    
    // 发送到服务器
    sendWebSocketMessage(request)
}

// 接收对手落子和用时
fun handleOpponentMoved(message: OpponentMovedMessage) {
    updateBoard(message.move)
    
    // 显示对手用时
    showToast("对手用时: ${message.move_time}秒")
    
    // 开始自己的倒计时
    gameTimer.startTurn(timeLimit = 60)
}

// 接收超时消息
fun handleMoveTimeout(message: MoveTimeoutMessage) {
    showDialog(
        title = "游戏结束",
        message = "玩家 ${message.player_id} 超时，${message.winner} 获胜"
    )
}
```

---

## 消息流示例

### 序列图

```
玩家A                     服务器                     玩家B
  │                         │                         │
  │                    启动黑棋回合                   │
  │<────── your_turn(60s, 0s) ─────┐                 │
  │     (time_limit, elapsed)      │                 │
  │                                │                 │
  │  [倒计时: 60 → 45]              │                 │
  │     (40秒内落子)                │                 │
  │  ──── make_move(x, y, 40s) ───>│                 │
  │                                │                 │
  │                         ✓ 验证通过               │
  │                      启动白棋回合                │
  │                                │                 │
  │                                │──── your_turn(60s, 0s) ──>│
  │                                │   (opponent_move_time: 40) │
  │                                │                           │
  │                                │        [倒计时: 60 → 35] │
  │                                │           (25秒内落子)   │
  │                                │<─ make_move(x, y, 25s) ──┤
  │                                │                           │
  │                         ✓ 验证通过                        │
  │<──── opponent_moved(move, 25s) ───────┐                   │
  │     (显示对手用时)                     │                   │
  │                                       │                   │
  │  [继续倒计时...]                       │                   │
  │  ──── make_move(x, y, 45s) ───>│                 │
  │                                │ (>62s 拒绝)      │
  │<──── move_timeout ────────────┐│                 │
  │                               ││                 │
  │                      游戏结束: 玩家B获胜           │
  │                                │                 │
```

---

## 数据库操作示例

### SQL 更新

```sql
-- 保存每步用时
INSERT INTO game_move (game_id, move_number, player_id, x, y, move_time)
VALUES ('room_123', 1, 101, 7, 7, 0);
INSERT INTO game_move (game_id, move_number, player_id, x, y, move_time)
VALUES ('room_123', 2, 102, 8, 8, 45);

-- 更新游戏结果
UPDATE game_history 
SET 
    move_times = JSON_ARRAY(0, 45, 40, 35),
    end_reason = 'move_timeout',
    loser_id = 101,
    winner_id = 102
WHERE game_id = 'room_123';
```

---

## 关键代码位置（参考）

### 服务器 (Rust)
- `src/services/room_service.rs` - 处理落子请求
- `src/models/game_state.rs` - 游戏状态
- `src/handlers/game_handler.rs` - WebSocket消息处理
- `src/tasks/timeout_checker.rs` - 超时检查任务（新建）

### 客户端 (Kotlin)
- `app/src/main/java/com/gomoku/client/game/GameTimerManager.kt` - 计时逻辑（新建）
- `app/src/main/java/com/gomoku/client/presentation/ui/GameScreen.kt` - UI显示（修改）
- `app/src/main/java/com/gomoku/client/network/GameMessage.kt` - 消息定义（修改）

---

## 配置参数

```yaml
# config/game.yaml
move_time_limit: 60                 # 基础时间限制（秒）
network_delay_buffer: 2             # 网络延迟缓冲（秒）
actual_server_timeout: 62           # 服务器实际超时
timeout_check_interval_ms: 500      # 超时检查间隔
enable_move_timer: true             # 启用时间限制
auto_resign_on_timeout: true        # 超时自动认负
```

---

## 实现检查清单

### 服务器端
- [ ] 添加 MoveTimerState 数据结构
- [ ] 实现 start_turn() 函数
- [ ] 修改 make_move 处理器添加超时检查
- [ ] 添加 move_times 记录
- [ ] 实现 elapsed_since_turn_start_secs() 辅助函数
- [ ] 创建 check_move_timeouts() 定时任务
- [ ] 实现 send_move_timeout_message()
- [ ] 实现 send_your_turn_message() 含时间信息
- [ ] 修改 game_over 消息包含 move_times
- [ ] 数据库迁移添加 move_time 列

### 客户端端
- [ ] 创建 GameTimerManager 类
- [ ] 实现倒计时 Flow/State
- [ ] 添加 GameTimer Compose UI
- [ ] 修改 makeMove 记录用时
- [ ] 处理 your_turn 消息启动计时
- [ ] 处理 opponent_moved 消息显示对手用时
- [ ] 处理 move_timeout 消息
- [ ] 添加时间警告提示（30s、10s、0s）
- [ ] 添加声音警告（可选）
- [ ] 重连时恢复正确倒计时

### 测试
- [ ] 正常落子流程测试
- [ ] 超时自动认负测试
- [ ] 网络延迟处理测试
- [ ] 重连恢复倒计时测试
- [ ] 客户端时间显示准确性测试
- [ ] 消息顺序和一致性测试

---

## 注意事项

1. **时间戳使用 Unix 毫秒** - 避免时区和时间格式问题
2. **服务器端是唯一计时器** - 不相信客户端时间
3. **网络延迟缓冲** - 允许 2 秒的网络延迟
4. **自动超时** - 玩家不需要手动认负
5. **完整保存用时** - 便于分析和回放

---

## 调试建议

```kotlin
// 客户端调试
Log.d("GameTimer", "Turn started at: $turnStartedAt")
Log.d("GameTimer", "Remaining time: ${getRemainingSeconds()}s")
Log.d("GameTimer", "Move time recorded: $moveTime")

// 服务器调试
println!("Turn started for player: {}", player_id);
println!("Elapsed time: {:.1}s", elapsed);
println!("Timeout check: {} > {}?", elapsed, TIMEOUT_THRESHOLD);
```

---

总结：这个系统简单、公平、易于实现，并且提供了完整的用户反馈和防作弊机制！
