# Gomoku 游戏协议 - AsyncAPI 规范

## 项目状态

| 状态 | 描述 |
|------|------|
| ✅ 已迁移 | 从 JSON Schema 迁移到 AsyncAPI 3.0.0 |
| ✅ 已验证 | 所有消息定义已与 Rust/Kotlin 代码同步 |
| ✅ 已文档化 | 提供完整的集成指南和快速参考 |

## 协议版本

- **当前版本**：1.0.0
- **规范格式**：AsyncAPI 3.0.0
- **协议类型**：WebSocket

## 快速开始

### 安装依赖（可选）

```bash
# 验证脚本依赖
pip3 install pyyaml

# AsyncAPI CLI（用于在线工具）
npm install -g @asyncapi/cli
```

### 验证协议

```bash
# 基础验证
python3 validate_asyncapi.py

# 完整验证（Rust + Kotlin）
python3 validate_asyncapi.py --all

# JSON 格式输出
python3 validate_asyncapi.py --json
```

## 客户端消息（C→S）

### 连接认证

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `handshake` | 初始握手 | `public_key`, `timestamp` |

### 匹配系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `quick_match` | 快速匹配 | `variant` |
| `cancel_match` | 取消匹配 | （无） |
| `create_room` | 创建私人房间 | `variant` |
| `join_room` | 加入私人房间 | `room_id` |

### 游戏操作

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `make_move` | 落子 | `room_id`, `x`, `y` |
| `resign` | 认输 | `room_id` |
| `get_turn` | 查询回合 | `room_id` |

### 观战系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `watch_room` | 观战 | `room_id` |

### 重连系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `reconnect` | 重连游戏 | `game_id` |
| `list_pending_games` | 列出待恢复游戏 | （无） |
| `resume_game` | 恢复游戏 | （无） |

### 心跳保活

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `ping` | 心跳包 | `timestamp` |

### 信息查询

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `get_stats` | 获取统计 | `player_id?` |
| `get_leaderboard` | 获取排行榜 | `limit?` |
| `get_game_history` | 获取游戏历史 | `player_id?`, `limit?` |

### 昵称系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `enable_nickname` | 启用昵称 | （无） |
| `set_nickname` | 设置昵称 | `nickname`, `signature` |

### 奖励系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `request_ad_bonus` | 请求广告加成 | （无） |

## 服务端消息（S→C）

### 连接认证响应

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `handshake_ok` | 握手成功 | `server_public_key`, `your_id`, `your_elo`, `your_nickname` |
| `pong` | 心跳响应 | `timestamp` |

### 错误响应

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `error` | 错误消息 | `code`, `message`, `hint?` |

### 房间系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `room_created` | 房间创建成功 | `room_id` |
| `room_joined` | 加入房间成功 | `room_id`, `opponent_*`, `color` |

### 匹配系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `match_found` | 匹配成功 | `room_id`, `player_*`, `your_color` |
| `matchmaking_update` | 匹配状态 | `status`, `queue_size`, `estimated_wait?` |

### 游戏进程

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `game_start` | 游戏开始 | `room_id`, `board`, `your_color`, `opponent_*` |
| `your_turn` | 轮到己方 | `room_id`, `move_number`, `remaining_time`, `time_limit` |
| `opponent_moved` | 对手落子 | `room_id`, `move_number`, `x`, `y`, `board` |
| `game_over` | 游戏结束 | `room_id`, `winner`, `reason`, `final_board`, `elo_*` |
| `move_ok` | 落子确认 | `room_id`, `move_number` |
| `turn_info` | 回合信息 | `room_id`, `next_player`, `can_move` |

### 观战系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `spectator_joined` | 观众加入 | `room_id`, `spectator_id`, `spectator_count` |
| `spectator_game_start` | 观众视角游戏开始 | `room_id`, `board`, `player_*` |
| `spectator_game_over` | 观众视角游戏结束 | `room_id`, `winner`, `reason` |

### 重连系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `reconnect_response` | 重连响应 | `game_id`, `game_state` |
| `list_pending_games_response` | 待恢复游戏列表 | `games` |

### 统计数据

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `stats_response` | 统计响应 | `player_id`, `elo`, `wins`, `losses`, `draws` |
| `leaderboard_response` | 排行榜响应 | `players` |
| `game_history_response` | 游戏历史响应 | `games` |

### 奖励系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `ad_bonus_applied` | 广告加成已应用 | `game_id`, `multiplier`, `elo_*` |

### 昵称系统

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `nickname_enabled` | 昵称启用响应 | `success`, `message` |
| `nickname_set` | 昵称设置响应 | `success`, `nickname`, `message` |

## 字段命名规范

```
JSON/AsyncAPI: snake_case    →  move_number, player_elo
Rust:           snake_case    →  move_number, player_elo
Kotlin:         camelCase      →  moveNumber, playerElo
```

## 类型映射

```
AsyncAPI Schema  →  Rust          →  Kotlin
─────────────────────────────────────────────
string          →  String         →  String
integer         →  i32 / u32      →  Int
number          →  f32 / f64      →  Float / Double
boolean         →  bool           →  Boolean
array           →  Vec<T>         →  List<T>
null            →  Option<T>      →  T?
enum            →  String         →  String
```

## 棋盘表示

```python
# 棋盘数组：225 个元素（15 × 15）
# 0 = 空位
# 1 = 黑子
# 2 = 白子

board = [0, 0, 0, ..., 0]  # 225 个元素

# 落子坐标：0-14
x = 7  # 第 8 列（从左到右）
y = 7  # 第 8 行（从上到下）
```

## 消息示例

### 握手请求

```json
{
  "type": "handshake",
  "public_key": "AxY8z2F...",
  "timestamp": 1699999999000
}
```

### 握手响应

```json
{
  "type": "handshake_ok",
  "server_public_key": "BxZ9y1E...",
  "your_id": "player_abc123",
  "your_elo": 1600,
  "your_nickname": null
}
```

### 快速匹配

```json
{
  "type": "quick_match",
  "variant": "freestyle"
}
```

### 落子

```json
{
  "type": "make_move",
  "room_id": "room_xyz789",
  "x": 7,
  "y": 7
}
```

### 游戏开始

```json
{
  "type": "game_start",
  "room_id": "room_xyz789",
  "board": [0, 0, 0, ..., 0],
  "your_color": "black",
  "opponent_id": "player_def456",
  "opponent_elo": 1650,
  "opponent_rank_name": "Expert",
  "opponent_color": "white",
  "next_turn": "black",
  "move_number": 0
}
```

### 轮到己方

```json
{
  "type": "your_turn",
  "room_id": "room_xyz789",
  "move_number": 1,
  "your_color": "black",
  "remaining_time": 55.5,
  "time_limit": 60
}
```

### 游戏结束

```json
{
  "type": "game_over",
  "room_id": "room_xyz789",
  "winner": "black",
  "reason": "five_in_a_row",
  "final_board": [0, 0, 1, ..., 2],
  "winning_line": [6, 7, 10, 7],
  "ad_bonus_available": true,
  "elo_before": 1600,
  "base_change": 25,
  "bonus": 25,
  "elo_after": 1650
}
```

## 文件说明

| 文件 | 描述 |
|------|------|
| `asyncapi.yaml` | AsyncAPI 规范主文件 |
| `game-protocol.json` | 原始 JSON Schema（保留） |
| `validate_asyncapi.py` | 协议验证工具 |
| `INTEGRATION.md` | 详细集成指南 |
| `README.md` | 本快速参考文档 |

## 相关链接

- **AsyncAPI 官方文档**：https://www.asyncapi.com/docs
- **Rainstorm 项目**：https://github.com/gomoku-classic/rainstorm
- **AsyncAPI Studio**：https://studio.asyncapi.com
