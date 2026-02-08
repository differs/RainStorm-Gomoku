# Gomoku 落子等待时间限制系统设计

## 1. 概述

为五子棋游戏添加**落子时间限制系统**，确保玩家在规定时间内完成落子，防止游戏被卡住或故意延迟。

---

## 2. 系统需求

### 2.1 核心功能需求

| 需求 | 描述 |
|------|------|
| **时间限制** | 每个玩家有固定时间（如60秒）进行落子 |
| **倒计时显示** | 客户端实时显示剩余时间 |
| **自动超时** | 时间到达时，自动判定该玩家落子超时，对手获胜 |
| **网络延迟处理** | 考虑网络延迟，允许客户端有宽限期提交 |
| **重连恢复** | 玩家重连后，显示正确的剩余时间 |
| **显示历史** | 游戏历史中记录每步的用时 |

### 2.2 时间配置

```yaml
# 配置值（单位：秒）
MOVE_TIME_LIMIT: 60          # 每步的基础时间限制
NETWORK_DELAY_BUFFER: 2      # 网络延迟缓冲（2秒）
ACTUAL_SERVER_TIMEOUT: 62    # 服务器实际超时 = 60 + 2
INITIAL_MOVE_TIME: 60        # 首步时间
SUBSEQUENT_MOVE_TIME: 60     # 后续步的时间
```

---

## 3. 系统架构设计

### 3.1 核心组件

```
┌─────────────────────────────────────────────────────────────┐
│                     服务器 (Rust)                            │
├─────────────────────────────────────────────────────────────┤
│                                                               │
│  ┌─────────────────────────────────────────────────────┐   │
│  │         MoveTimer (新增组件)                         │   │
│  │  ┌────────────────────────────────────────────┐    │   │
│  │  │ • 跟踪当前玩家回合开始时间                  │    │   │
│  │  │ • 计算剩余时间                             │    │   │
│  │  │ • 自动检查超时                             │    │   │
│  │  │ • 生成 timeout 消息                        │    │   │
│  │  │ • 存储每步的用时                           │    │   │
│  │  └────────────────────────────────────────────┘    │   │
│  └─────────────────────────────────────────────────────┘   │
│                           ↓                                   │
│  ┌─────────────────────────────────────────────────────┐   │
│  │       RoomService (现有，需扩展)                      │   │
│  │  ┌────────────────────────────────────────────┐    │   │
│  │  │ • 处理 make_move 请求                      │    │   │
│  │  │ • 验证是否超时                             │    │   │
│  │  │ • 启动新回合的计时器                       │    │   │
│  │  │ • 处理超时自动落子                         │    │   │
│  │  └────────────────────────────────────────────┘    │   │
│  └─────────────────────────────────────────────────────┘   │
│                           ↓                                   │
│  ┌─────────────────────────────────────────────────────┐   │
│  │    GameStateStore/Redis (现有，需扩展)              │   │
│  │  ┌────────────────────────────────────────────┐    │   │
│  │  │ • turn_started_at: 回合开始时间            │    │   │
│  │  │ • current_player: 当前玩家                 │    │   │
│  │  │ • move_times: [用时列表]                   │    │   │
│  │  └────────────────────────────────────────────┘    │   │
│  └─────────────────────────────────────────────────────┘   │
│                                                               │
└─────────────────────────────────────────────────────────────┘
           ↑                           ↑
           │                           │
    ┌──────┴──────┐         ┌──────────┴────┐
    │   Player 1  │         │    Player 2   │
    │  (Client)   │         │   (Client)    │
    └─────┬───────┘         └────────┬──────┘
          │                           │
┌─────────┴──────────────────────────┴────────────┐
│         WebSocket 消息通道                       │
│  • your_turn (带时间信息)                       │
│  • move_timeout (超时通知)                      │
│  • opponent_moved (带用时信息)                  │
└────────────────────────────────────────────────┘
```

### 3.2 状态转换图

```
[Waiting]
   ↓
[Turn Starts] ← 发送 your_turn (time_limit=60, elapsed_time=0)
   ↓
[Player Thinking] ← 客户端倒计时 60 → 0
   ↓
   ├─→ [Move Valid] → 发送 opponent_moved (move_time=30) → [Turn Starts]
   │
   ├─→ [Move Timeout] → 发送 move_timeout (move_time=60+) → [Game Over]
   │
   └─→ [Network Delay] → 仍在 ACTUAL_SERVER_TIMEOUT 内 → [Move Valid]
```

---

## 4. 数据结构设计

### 4.1 服务器数据模型

```rust
// 在 RoomState 中新增
pub struct MoveTimerState {
    /// 当前回合开始的时间戳（Unix毫秒）
    pub turn_started_at: i64,
    
    /// 当前回合的玩家ID
    pub current_player_id: u32,
    
    /// 每步的用时列表（单位：秒）
    pub move_times: Vec<f32>,
    
    /// 上一步完成的时间戳
    pub last_move_completed_at: i64,
}

// 在 GameState 结构中集成
pub struct GameState {
    // ... 现有字段
    pub move_timer: MoveTimerState,
}
```

### 4.2 网络消息设计

#### 4.2.1 your_turn 消息（扩展）

```json
{
  "type": "your_turn",
  "game_id": "room_123",
  "move_number": 5,
  "time_limit": 60,           // 总时间限制（秒）
  "elapsed_time": 0,          // 已消耗时间（秒）
  "remaining_time": 60,       // 剩余时间（秒）
  "opponent_move_time": 35,   // 对手上一步的用时（秒）
  "timestamp": 1707000000000  // 服务器时间戳
}
```

#### 4.2.2 opponent_moved 消息（扩展）

```json
{
  "type": "opponent_moved",
  "game_id": "room_123",
  "move": {
    "x": 7,
    "y": 7,
    "player": 2
  },
  "move_number": 5,
  "move_time": 35,            // 对手用时（秒）
  "board": [...],
  "timestamp": 1707000000000
}
```

#### 4.2.3 move_timeout 消息（新增）

```json
{
  "type": "move_timeout",
  "game_id": "room_123",
  "player_id": 101,           // 超时的玩家
  "move_number": 5,
  "time_limit": 60,
  "actual_time": 62.5,        // 实际用时
  "winner": 102,              // 获胜者ID
  "reason": "move_timeout",
  "timestamp": 1707000000000
}
```

#### 4.2.4 game_over 消息更新

```json
{
  "type": "game_over",
  "game_id": "room_123",
  "winner": 102,
  "reason": "win",            // 或 "move_timeout", "resignation", "draw"
  "move_times": [30, 35, 28, 42, 40],  // 每步用时
  "total_moves": 5,
  "timestamp": 1707000000000
}
```

---

## 5. 时间计算逻辑

### 5.1 服务器端时间计算

```rust
// 回合开始时
fn start_turn(room_state: &mut RoomState, player_id: u32) {
    let now = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap()
        .as_millis() as i64;
    
    room_state.move_timer.turn_started_at = now;
    room_state.move_timer.current_player_id = player_id;
}

// 检查是否超时
fn is_move_timeout(room_state: &RoomState) -> bool {
    let now = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap()
        .as_millis() as i64;
    
    let elapsed_ms = now - room_state.move_timer.turn_started_at;
    let timeout_ms = (MOVE_TIME_LIMIT + NETWORK_DELAY_BUFFER) * 1000;
    
    elapsed_ms > timeout_ms
}

// 计算用时
fn calculate_move_time(room_state: &RoomState) -> f32 {
    let now = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .unwrap()
        .as_millis() as i64;
    
    let elapsed_ms = (now - room_state.move_timer.turn_started_at) as f32;
    elapsed_ms / 1000.0  // 转换为秒
}
```

### 5.2 客户端倒计时计算

```kotlin
// Kotlin 示例
class MoveTimer {
    private var turnStartedAt: Long = 0
    private var moveTimeLimit: Int = 60
    
    fun startTurn(timeLimit: Int = 60) {
        moveTimeLimit = timeLimit
        turnStartedAt = System.currentTimeMillis()
    }
    
    fun getRemainingSeconds(): Int {
        val elapsed = (System.currentTimeMillis() - turnStartedAt) / 1000
        val remaining = moveTimeLimit - elapsed.toInt()
        return maxOf(0, remaining)  // 不能为负
    }
    
    fun isTimeUp(): Boolean {
        return getRemainingSeconds() <= 0
    }
    
    fun getElapsedSeconds(): Int {
        return ((System.currentTimeMillis() - turnStartedAt) / 1000).toInt()
    }
}
```

---

## 6. 实现流程

### 6.1 正常游戏流程

```
1. 玩家A 和 B 进入游戏
2. 黑棋（玩家A）开始
   ↓
3. 服务器调用 start_turn(A)
   - turn_started_at = now
   - current_player_id = A
   ↓
4. 服务器发送 your_turn 消息给 A
   {
     "time_limit": 60,
     "elapsed_time": 0,
     "remaining_time": 60
   }
   ↓
5. 客户端 A 显示倒计时 60 → 59 → 58 ... → 1 → 0
   ↓
6. 玩家 A 在 45 秒时落子
   - 客户端计算 move_time = 45
   - 发送 make_move { x, y, move_time: 45 }
   ↓
7. 服务器接收
   - 验证: 45 < 60 + 2 ✓
   - 执行落子
   - 记录: move_times.push(45)
   - 调用 start_turn(B)
   ↓
8. 服务器发送给 B: your_turn
   {
     "move_number": 2,
     "time_limit": 60,
     "elapsed_time": 0,
     "opponent_move_time": 45
   }
   ↓
9. 重复 3-8 直到游戏结束
```

### 6.2 超时流程

```
1. 服务器启动定时任务（每500ms检查一次）
   ↓
2. 检查是否有游戏处于超时状态
   - elapsed_time > 60 + 2 = 62 秒?
   ↓
3. 如果超时
   ↓
4. 生成 move_timeout 消息
   {
     "player_id": A,
     "actual_time": 62.5,
     "winner": B,
     "reason": "move_timeout"
   }
   ↓
5. 发送给 A 和 B
   ↓
6. 更新 GameState: is_game_over = true
   ↓
7. 记录到数据库（ELO更新，游戏历史）
   - B 获胜
   - 记录原因: move_timeout
   - 记录用时: move_times (包括 62.5 秒)
```

### 6.3 重连恢复流程

```
1. 玩家 A 重连
   ↓
2. 客户端发送 rejoin_room 或 get_game_state
   ↓
3. 服务器返回当前游戏状态
   {
     "board": [...],
     "is_my_turn": true,
     "turn_started_at": 1707000000000,
     "current_time": 1707000030000,  // 已消耗 30秒
     "time_limit": 60,
     "remaining_time": 30,
     "opponent_move_time": 45
   }
   ↓
4. 客户端恢复倒计时（从30开始）
   ↓
5. 继续游戏
```

---

## 7. 防止作弊机制

### 7.1 客户端时间验证

```
问题: 玩家修改客户端本地时间来延长时间
解决方案:
  1. 所有时间都由服务器计算
  2. 客户端只负责本地倒计时显示
  3. 服务器校验 move_time 是否合理
  4. 如果 move_time > 60 + BUFFER，拒绝落子
```

### 7.2 网络延迟处理

```
问题: 玩家因网络延迟导致超时
解决方案:
  1. 设置 2 秒网络延迟缓冲（NETWORK_DELAY_BUFFER）
  2. 服务器实际超时时间 = 60 + 2 = 62 秒
  3. 客户端显示倒计时时仍为 60 秒
  4. 如果在 62 秒内提交，仍视为有效
```

### 7.3 断线重连

```
问题: 玩家故意断线以延长思考时间
解决方案:
  1. 重连后显示正确的剩余时间（基于服务器时间）
  2. 不重置回合开始时间
  3. 继续倒计时直到超时或落子
```

---

## 8. 客户端UI设计

### 8.1 UI 组件

```
┌─────────────────────────────────────┐
│  Gomoku Game Board                  │
│                                     │
│  ┌─────────────────────────────┐   │
│  │     Game Board (15x15)      │   │
│  │                             │   │
│  │     ○ ● ○ ● ○             │   │
│  │     ● ○ ● ○ ●             │   │
│  │     ○ ● ○ ● ○             │   │
│  │                             │   │
│  └─────────────────────────────┘   │
│                                     │
│  ┌─────────────────────────────┐   │
│  │ 玩家: 对手                  │   │
│  │ 时间: 45秒                  │   │
│  │ 进度条: [████░░░░░░░░░░░░] │   │  (75% 已用)
│  └─────────────────────────────┘   │
│                                     │
│  ┌─────────────────────────────┐   │
│  │ 你的时间: 60秒              │   │
│  │ 落子等待中...               │   │
│  └─────────────────────────────┘   │
│                                     │
└─────────────────────────────────────┘
```

### 8.2 倒计时显示

```kotlin
// Compose UI
Box(
    modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
        .background(Color.White)
        .border(1.dp, Color.Gray)
        .padding(12.dp)
) {
    Column {
        Text(
            "对手思考中",
            style = MaterialTheme.typography.labelMedium
        )
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${remainingSeconds}s",
                style = MaterialTheme.typography.headlineSmall,
                color = when {
                    remainingSeconds > 30 -> Color.Green
                    remainingSeconds > 10 -> Color.Yellow
                    else -> Color.Red
                }
            )
            
            LinearProgressIndicator(
                progress = (totalSeconds - remainingSeconds).toFloat() / totalSeconds,
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .padding(horizontal = 12.dp)
            )
        }
    }
}
```

### 8.3 警告提示

```
30秒时: 显示 ⏱️ 时间即将用尽
10秒时: 显示 🔴 红色闪烁 + 声音警告
0秒时:  显示 ⏱️ 超时！对手获胜
```

---

## 9. 数据库更新

### 9.1 game_move 表扩展

```sql
ALTER TABLE game_move ADD COLUMN move_time INT DEFAULT 0 COMMENT '落子用时（秒）';

-- 示例数据
INSERT INTO game_move (game_id, move_number, player_id, x, y, move_time)
VALUES ('room_123', 1, 101, 7, 7, 0);    -- 首步通常为0（游戏开始）
INSERT INTO game_move (game_id, move_number, player_id, x, y, move_time)
VALUES ('room_123', 2, 102, 8, 8, 35);   -- 用时35秒
INSERT INTO game_move (game_id, move_number, player_id, x, y, move_time)
VALUES ('room_123', 3, 101, 6, 7, 42);   -- 用时42秒
```

### 9.2 game_history 表扩展

```sql
ALTER TABLE game_history ADD COLUMN move_times JSON DEFAULT '[]' COMMENT '每步用时列表';
ALTER TABLE game_history ADD COLUMN end_reason VARCHAR(50) DEFAULT 'win' COMMENT 'win|resignation|move_timeout|draw|disconnect';

-- 示例
UPDATE game_history 
SET move_times = '[0, 35, 42, 28, 50, 33, 61]',
    end_reason = 'move_timeout'
WHERE game_id = 'room_123';
```

---

## 10. 配置文件更新

```yaml
# config/game.yaml
game:
  # 时间限制配置
  move_time_limit_seconds: 60          # 基础时间限制
  network_delay_buffer_seconds: 2      # 网络延迟缓冲
  first_move_bonus_seconds: 0          # 首步额外时间
  
  # 超时处理
  timeout_check_interval_ms: 500       # 检查超时间隔
  auto_resign_on_timeout: true         # 超时自动认负
  
  # 其他
  enable_move_timer: true              # 启用时间限制
  max_game_duration_minutes: 30        # 整局最大时间（可选）
```

---

## 11. 测试用例

### 11.1 功能测试

| 测试用例 | 预期结果 |
|---------|---------|
| 正常落子（45秒内） | ✓ 落子生效，转到对手 |
| 在62秒内提交（网络延迟） | ✓ 落子生效 |
| 超过62秒提交 | ✗ 拒绝，对手获胜 |
| 客户端显示倒计时 | ✓ 从60递减到0 |
| 服务器自动超时 | ✓ 发送超时消息 |
| 重连后显示正确时间 | ✓ 显示剩余时间 |

### 11.2 性能测试

```
- 每秒500ms检查一次超时 → 低CPU占用
- 支持并发游戏 > 1000个 → 无性能瓶颈
- 消息延迟 < 500ms → 实时显示
```

---

## 12. 阶段实现计划

### Phase 1: 基础架构（1-2天）
- [ ] 数据模型扩展
- [ ] 服务器端计时逻辑
- [ ] 新增消息类型

### Phase 2: 自动超时（1天）
- [ ] 定时任务实现
- [ ] 超时检测和处理
- [ ] 游戏结束处理

### Phase 3: 客户端UI（2-3天）
- [ ] 倒计时显示
- [ ] 进度条显示
- [ ] 警告提示

### Phase 4: 测试和优化（2-3天）
- [ ] 单元测试
- [ ] 集成测试
- [ ] 性能测试

---

## 13. 关键设计决策

| 决策 | 原因 |
|------|------|
| 60秒时间限制 | 标准五子棋竞赛规则 |
| 2秒网络缓冲 | 考虑国内网络延迟 |
| 500ms检查间隔 | 平衡实时性和CPU负载 |
| 服务器端计时 | 防止客户端作弊 |
| 自动超时认负 | 不中断游戏流程 |
| 完整保存用时 | 便于分析和学习 |

---

## 14. 注意事项

### 14.1 向后兼容
- 现有客户端应优雅降级（忽略新字段）
- 服务器应支持旧版本客户端

### 14.2 时区处理
- 所有时间戳使用 Unix 毫秒（无时区问题）
- 客户端使用本地系统时间用于倒计时

### 14.3 断线处理
- 断线不重置回合开始时间
- 重连时服务器返回已消耗时间
- 客户端根据已消耗时间恢复倒计时

---

## 总结

这个系统设计提供了：
- ✅ 公平的时间限制
- ✅ 实时的用户反馈
- ✅ 完整的游戏历史记录
- ✅ 防止作弊的机制
- ✅ 良好的用户体验
