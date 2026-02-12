# 协议集成指南

## 概述

Rainstorm 游戏协议现已迁移到 **AsyncAPI 3.0.0** 格式。AsyncAPI 是专门为事件驱动架构设计的规范，非常适合描述 WebSocket 通信协议。

使用 AsyncAPI 可以获得以下优势：
- 原生支持 WebSocket 协议定义
- 自动生成多语言代码（Rust、Kotlin、TypeScript 等）
- 内置规范验证工具
- 可视化文档支持（AsyncAPI Studio）
- 与现有 Rust/Kotlin 代码保持一致

## 目录结构

```
shared-schema/
├── asyncapi.yaml                    # AsyncAPI 规范主文件（单一数据源）
├── game-protocol.json              # 原始 JSON Schema（保留用于兼容性）
├── validate_asyncapi.py            # 协议验证工具
├── generate_code.py                 # 代码生成脚本（可选）
├── INTEGRATION.md                  # 本集成指南
└── README.md                       # 快速参考
```

## 快速开始

### 1. 安装依赖（可选）

```bash
# 安装 AsyncAPI CLI（用于在线验证和代码生成）
npm install -g @asyncapi/cli

# 安装 PyYAML（用于本地验证脚本）
pip3 install pyyaml
```

### 2. 验证规范

```bash
# 使用本地验证脚本
python3 validate_asyncapi.py

# 或使用 AsyncAPI CLI（需要先安装）
asyncapi validate asyncapi.yaml
```

### 3. 完整验证（包括 Rust 和 Kotlin）

```bash
python3 validate_asyncapi.py --all
```

## 消息类型总览

### 客户端消息（C→S）

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `handshake` | 初始握手 | `public_key`, `timestamp` |
| `quick_match` | 快速匹配 | `variant` |
| `cancel_match` | 取消匹配 | （无） |
| `create_room` | 创建私人房间 | `variant` |
| `join_room` | 加入私人房间 | `room_id` |
| `make_move` | 落子 | `room_id`, `x`, `y` |
| `resign` | 认输 | `room_id` |
| `get_turn` | 查询回合 | `room_id` |
| `watch_room` | 观战 | `room_id` |
| `reconnect` | 重连游戏 | `game_id` |
| `list_pending_games` | 列出待恢复游戏 | （无） |
| `ping` | 心跳 | `timestamp` |
| `get_stats` | 获取统计 | `player_id?` |
| `get_leaderboard` | 获取排行榜 | `limit?` |
| `get_game_history` | 获取游戏历史 | `player_id?`, `limit?` |
| `request_ad_bonus` | 请求广告加成 | （无） |
| `enable_nickname` | 启用昵称 | （无） |
| `set_nickname` | 设置昵称 | `nickname`, `signature` |

### 服务端消息（S→C）

| 消息类型 | 描述 | 必需字段 |
|---------|------|---------|
| `handshake_ok` | 握手成功 | `server_public_key`, `your_id`, `your_elo`, `your_nickname` |
| `error` | 错误响应 | `code`, `message` |
| `room_created` | 房间创建 | `room_id` |
| `room_joined` | 加入房间 | `room_id`, `opponent_*`, `color` |
| `match_found` | 匹配成功 | `room_id`, `player_*`, `your_color` |
| `matchmaking_update` | 匹配状态 | `status`, `queue_size` |
| `game_start` | 游戏开始 | `room_id`, `board`, `your_color`, `opponent_*` |
| `your_turn` | 轮到己方 | `room_id`, `move_number`, `remaining_time`, `time_limit` |
| `opponent_moved` | 对手落子 | `room_id`, `move_number`, `x`, `y`, `board` |
| `game_over` | 游戏结束 | `room_id`, `winner`, `reason`, `final_board`, `elo_*` |
| `reconnect_response` | 重连响应 | `game_id`, `game_state` |
| `list_pending_games_response` | 待恢复游戏列表 | `games` |
| `pong` | 心跳响应 | `timestamp` |
| `stats_response` | 统计响应 | `player_id`, `elo`, `wins`, `losses`, `draws` |
| `leaderboard_response` | 排行榜响应 | `players` |
| `game_history_response` | 游戏历史响应 | `games` |
| `spectator_joined` | 观众加入 | `room_id`, `spectator_id`, `spectator_count` |
| `spectator_game_start` | 观众视角游戏开始 | `room_id`, `board`, `player_*` |
| `spectator_game_over` | 观众视角游戏结束 | `room_id`, `winner`, `reason` |
| `turn_info` | 回合信息 | `room_id`, `next_player`, `can_move` |
| `ad_bonus_applied` | 广告加成已应用 | `game_id`, `multiplier`, `elo_*` |
| `nickname_enabled` | 昵称启用响应 | `success`, `message` |
| `nickname_set` | 昵称设置响应 | `success`, `nickname`, `message` |

## 字段命名规范

| 上下文 | 命名风格 | 示例 |
|-------|---------|------|
| AsyncAPI/YAML | snake_case | `move_number`, `player_elo` |
| JSON | snake_case | `move_number`, `player_elo` |
| Rust | snake_case | `move_number`, `player_elo` |
| Kotlin | camelCase | `moveNumber`, `playerElo` |

## 类型映射

### AsyncAPI 到代码类型映射

| AsyncAPI 类型 | Rust 类型 | Kotlin 类型 |
|--------------|----------|------------|
| `string` | `String` | `String` |
| `integer` | `i32` / `u32` | `Int` |
| `number` | `f32` / `f64` | `Float` / `Double` |
| `boolean` | `bool` | `Boolean` |
| `array` | `Vec<T>` | `List<T>` |
| `null` | `Option<T>` | `T?` |
| `enum` | `String` | `String` |

### 特殊棋盘类型

| 字段 | AsyncAPI 定义 | Rust | Kotlin |
|-----|--------------|------|--------|
| 棋盘状态 | `array[integer, 225]` | `Vec<u8>` | `List<Int>` |
| 落子坐标 | `integer (0-14)` | `u8` | `Int` |
| 棋子颜色 | `enum[black, white]` | `String` | `String` |
| ELO 分数 | `integer` | `i32` | `Int` |

## 添加新消息

### 1. 更新 AsyncAPI 规范（asyncapi.yaml）

```yaml
# 在 ClientMessage 或 ServerMessage 的 oneOf 中添加
- $ref: '#/components/schemas/NewMessage'

# 定义新消息结构
NewMessage:
  title: 新消息名称
  description: 消息描述
  type: object
  additionalProperties: false
  required: [type, field1, field2]
  properties:
    type:
      const: new_message_type
    field1:
      type: string
    field2:
      type: integer
```

### 2. 运行验证

```bash
python3 validate_asyncapi.py --rust ../src/messages.rs --kotlin ../kotlin-rainstorm-client/.../dto/Messages.kt
```

### 3. 更新 Rust 代码（src/messages.rs）

```rust
#[serde(rename = "new_message_type")]
NewMessageType {
    field1: String,
    field2: i32,
}
```

### 4. 更新 Kotlin 代码（dto/Messages.kt）

```kotlin
@SerialName("new_message_type")
data class NewMessageType(
    val field1: String,
    val field2: Int
)
```

## 常见问题

### 1. 验证失败：缺少必需字段

**问题**：验证报告提示缺少必需字段。

**解决**：确保在 AsyncAPI 规范的 `required` 数组中列出所有必需字段，同时在 Rust/Kotlin 定义中包含这些字段。

### 2. 字段类型不匹配

**问题**：Rust 的 `i32` 与 Kotlin 的 `Int` 不一致。

**解决**：这些都是对应语言中的等效类型，无需修改。验证脚本会自动处理此类映射。

### 3. 棋盘状态不同步

**问题**：客户端和服务器棋盘状态不一致。

**解决**：
- 确保使用 `opponent_moved` 消息同步完整棋盘状态
- 使用 225 元素的数组表示 15×15 棋盘
- 值定义：0=空，1=黑，2=白

### 4. 消息类型重复定义

**问题**：`oneOf` 中出现重复的消息类型。

**解决**：每个消息类型在 `oneOf` 列表中只能出现一次。检查 `game-protocol.json` 和 `asyncapi.yaml` 是否都定义了相同的消息。

## 工具使用

### 验证脚本选项

```bash
# 基本验证
python3 validate_asyncapi.py

# 指定文件
python3 validate_asyncapi.py --asyncapi my-spec.yaml

# 验证 Rust 代码
python3 validate_asyncapi.py --rust ../src/messages.rs

# 验证 Kotlin 代码
python3 validate_asyncapi.py --kotlin ../app/src/main/java/.../dto/Messages.kt

# 完整验证
python3 validate_asyncapi.py --all

# JSON 格式输出
python3 validate_asyncapi.py --json
```

### AsyncAPI CLI 命令

```bash
# 安装 CLI
npm install -g @asyncapi/cli

# 验证规范
asyncapi validate asyncapi.yaml

# 生成 Markdown 文档
asyncapi generate docs asyncapi.yaml

# 生成 HTML 文档
asyncapi generate html asyncapi.yaml -o docs.html

# 查看规范（需要网络）
asyncapi studio asyncapi.yaml
```

## 最佳实践

1. **单一数据源**：始终以 `asyncapi.yaml` 为协议定义的核心数据源
2. **先改规范**：添加新消息时，先更新 AsyncAPI 规范，再更新代码
3. **运行验证**：每次修改后运行验证脚本确保一致性
4. **使用验证工具**：在 CI/CD 中集成验证步骤
5. **文档同步**：更新消息定义时，同步更新相关文档
6. **版本控制**：规范修改时，更新版本号和变更日志

## 相关资源

- **AsyncAPI 官方文档**：https://www.asyncapi.com/docs
- **AsyncAPI Studio**：https://studio.asyncapi.com
- **官方模板**：https://github.com/search?q=topic%3Aasyncapi+topic%3Atemplate
- **项目源码**：https://github.com/gomoku-classic/rainstorm
