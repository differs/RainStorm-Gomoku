# Gomoku 游戏服务器与 Bot 架构设计文档

## 1. 概述

本文档描述了五子棋（Gomoku）游戏服务器与自动对战机器人（Bot）的完整架构设计，包括所有功能模块、组件关系、消息流程和状态管理机制。

### 1.1 系统架构概览

```
┌─────────────────────────────────────────────────────────────────┐
│                        客户端 / Bot                              │
│  ┌─────────────────┐                                            │
│  │  Gomoku Bot     │  连接 → WebSocket → 游戏服务器              │
│  │  - AI 决策      │  ←──────────────────────────────────       │
│  │  - 状态管理     │     ServerMessage (game_state, move_ok)   │
│  └─────────────────┘                                            │
└─────────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                      游戏服务器 (rainstorm-server)                │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │  WebSocket Handler                                       │   │
│  │  - 连接管理                                              │   │
│  │  - 消息路由                                              │   │
│  │  - Session 管理                                          │   │
│  └─────────────────────────────────────────────────────────┘   │
│                              │                                   │
│              ┌───────────────┼───────────────┐                   │
│              ▼               ▼               ▼                   │
│  ┌──────────────┐   ┌──────────────┐   ┌──────────────┐       │
│  │ Matchmaking   │   │    Room      │   │    Player    │       │
│  │   Service    │   │   Service    │   │  Database    │       │
│  │              │   │              │   │              │       │
│  │ - 队列管理   │   │ - 游戏逻辑   │   │ - ELO 统计   │       │
│  │ - 匹配算法   │   │ - 落子验证   │   │ - 玩家数据   │       │
│  │ - 房间创建   │   │ - 广播状态   │   │ - 游戏记录   │       │
│  └──────────────┘   └──────────────┘   └──────────────┘       │
│                                                                  │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │                    Redis Service                         │   │
│  │  - 游戏结果缓存                                           │   │
│  │  - 广告奖励追踪                                           │   │
│  └──────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
```

### 1.2 技术栈

| 组件 | 技术选型 | 说明 |
|------|---------|------|
| 服务器 | Actix-web + Actix-ws | 高性能异步 WebSocket 服务器 |
| 数据库 | PostgreSQL + Redis | 持久化存储 + 缓存 |
| 消息传递 | Tokio mpsc | 异步消息通道 |
| 序列化 | serde + JSON | WebSocket 消息格式 |
| Bot AI | gomoku-ai | 落子策略引擎 |
| 签名验证 | ed25519-dalek | 基于公钥的认证 |

---

## 2. 服务器架构详解

### 2.1 核心数据结构

#### AppState (应用状态)
```rust
pub struct AppState {
    /// 玩家热数据缓存 (DASHMAP 并发)
    player_hot_registry: PlayerHotRegistry,
    /// 数据库连接池
    db: PlayerDatabaseArc,
    /// Redis 连接
    redis: Option<Arc<Mutex<RedisService>>>,
    /// 匹配服务句柄
    matchmaking_handle: MatchmakingHandle,
    /// 房间管理器
    room_manager: RoomManagerHandle,
    /// 活跃房间注册表
    rooms: RoomRegistry,
    /// 服务器加密服务
    crypto: CryptoService,
    /// 配置
    config: Config,
}
```

#### RoomRegistry (房间注册表)
```rust
pub type RoomRegistry = Arc<DashMap<String, RoomHandle>>;

/// 房间句柄 - 用于向房间发送命令
#[derive(Clone, Debug)]
pub struct RoomHandle {
    pub tx: mpsc::UnboundedSender<RoomCommand>,
    pub room_id: String,
}
```

### 2.2 WebSocket 连接处理

#### 会话生命周期

```
连接建立 (TCP)
    │
    ▼
WebSocket 握手 (actix_ws)
    │
    ▼
创建 Session + tx/rx 通道
    │
    ├──────────────────────────────────────┐
    │                                      │
    ▼                                      ▼
消息转发任务 (rx → session)         主消息循环 (session → rx)
- 接收 ServerMessage                  - 接收 ClientMessage
- 序列化 → JSON                       - 反序列化 → 处理
- 发送给客户端                        - 发送响应                             
```

#### 核心消息循环 (`handle_ws_session`)

```rust
loop {
    tokio::select! {
        // 1. 接收客户端消息
        msg_result = msg_stream.try_next() => {
            // 解析 ClientMessage
            // 调用 handle_client_message()
            // 发送 ServerMessage 响应
        }
        
        // 2. 心跳超时检测 (30秒空闲 + 60秒超时)
        _ = tokio::time::sleep(Duration::from_secs(30)) => {
            if hb.elapsed() > Duration::from_secs(60) {
                break;  // 断开连接
            }
        }
    }
}
```

### 2.3 房间服务 (RoomService)

#### 房间状态 (RoomState)
```rust
pub struct RoomState {
    pub id: String,              // 房间 ID
    pub board: Vec<u8>,         // 棋盘 (225 字节)
    pub move_numbers: Vec<u8>,   // 每步的序号
    pub next_player: u8,         // 1=黑, 2=白
    pub move_number: u32,        // 当前步数
    pub last_move: Option<(u8, u8)>,  // 最后落子位置
    pub black_player: Option<String>,  // 黑方 ID
    pub white_player: Option<String>,  // 白方 ID
    pub black_elo: i32,          // 黑方 ELO
    pub white_elo: i32,          // 白方 ELO
    pub game_over: bool,         // 游戏是否结束
    pub winner: Option<String>,  // 胜者 ID
}
```

#### 房间命令 (RoomCommand)
```rust
pub enum RoomCommand {
    AddPlayer {
        player_id: String,
        public_key: String,
        elo: i32,
        tx: WsSessionTx,  // 玩家 WebSocket 通道
    },
    AddSpectator {
        spectator_id: String,
        tx: WsSessionTx,
    },
    MakeMove {
        player_id: String,
        x: u8,
        y: u8,
    },
    Resign { player_id: String },
    GetState { player_id: String },
    QueryTurn {
        player_id: String,
        respond_to: oneshot::Sender<ServerMessage>,
    },
    Stop,
}
```

#### 核心方法流程

**1. handle_make_move (落子处理)**

```
收到 Move 命令
    │
    ▼
验证回合顺序 (is_black && black_player == player_id)
    │
    ├──────────────────┐
    │                  │
    ▼                  ▼
坐标无效           位置已占用
返回 400          返回 400
    │                  │
    └──────────────────┤
                       ▼
              更新棋盘状态
              - board[idx] = next_player
              - move_number++
              - last_move = (x, y)
              - next_player = 3 - next_player  // 1↔2 切换
                       │
                       ▼
              检查胜负 (check_winner)
              - 连五判定
              - 平局判定 (225 步)
                       │
                       ▼
              广播 MoveOk + GameState
              - MoveOk → 双方玩家
              - GameState → 双方 + 观战者
```

**2. broadcast_game_state (广播游戏状态)**

```rust
async fn broadcast_game_state(&self) {
    let state = self.state.read().await;
    let msg = ServerMessage::GameState { ... };
    
    // 发送给黑方
    if let Some(black_tx) = &*self.black_tx.read().await {
        let _ = black_tx.send(msg.clone());
    }
    
    // 发送给白方
    if let Some(white_tx) = &*self.white_tx.read().await {
        let _ = white_tx.send(msg.clone());
    }
    
    // 发送给观战者
    for (_, tx) in spectators.iter() {
        let _ = tx.send(msg.clone());
    }
}
```

### 2.4 匹配服务 (MatchmakingService)

#### 匹配队列管理

```rust
pub struct MatchmakingService {
    /// 按规则分类的队列
    queues: DashMap<Ruleset, Vec<MatchmakingPlayer>>,
    /// 在线玩家
    online_players: DashMap<String, OnlinePlayer>,
    /// 事件订阅
    subscriptions: DashMap<String, mpsc::UnboundedSender<MatchmakingEvent>>,
    /// 房间管理器
    room_manager: RoomManagerHandle,
    /// 配置
    config: MatchmakingConfig,
}
```

#### 匹配算法 (process_queue_for_rules)

```
获取等待队列
    │
    ▼
按加入时间排序
    │
    ▼
遍历玩家，找最佳匹配
    │
    ├────────────────────────────────────┐
    │                                    │
    ▼                                    ▼
找到匹配 (ELO 差 ≤ 阈值)           未找到匹配
    │                                    │
    ▼                                    ▼
加入匹配列表                      继续下一个
    │
    ▼
ELO 阈值动态调整:
- 基础差值: 100
- 每等 1 秒: +10
- 最大: 500
    │
    ▼
移除已匹配玩家
    │
    ▼
为每对匹配创建房间
```

#### 匹配事件流程

```
MatchFound 事件
    │
    ├──────────────────────────────────────┐
    │                                      │
    ▼                                      ▼
主服务器处理                               匹配服务通知
- 注册房间到 rooms                        - 订阅者接收事件
- 发送 AddPlayer 到房间                   - 每个玩家收到 match_found
- 发送 MatchFound 给客户端
```

### 2.5 数据库与缓存

#### PostgreSQL 表结构

```sql
-- 玩家表
CREATE TABLE players (
    id VARCHAR(66) PRIMARY KEY,      -- 公钥哈希
    public_key VARCHAR(88),          -- 公钥
    elo INT DEFAULT 1000,             -- ELO 分数
    wins INT DEFAULT 0,
    losses INT DEFAULT 0,
    draws INT DEFAULT 0,
    streak INT DEFAULT 0,
    max_streak INT DEFAULT 0,
    country VARCHAR(2),
    created_at TIMESTAMP
);

-- 游戏记录表
CREATE TABLE games (
    id VARCHAR(36) PRIMARY KEY,      -- UUID
    black_player VARCHAR(66),
    white_player VARCHAR(66),
    winner VARCHAR(66),
    outcome VARCHAR(10),             -- 'win', 'loss', 'draw'
    elo_change_black INT,
    elo_change_white INT,
    rules VARCHAR(20),
    move_count INT,
    ad_bonus_claimed_by VARCHAR(66)[],
    created_at TIMESTAMP
);
```

#### Redis 数据结构

```
Key: game:{room_id}         → GameOutcome (游戏结果)
Key: player:{player_id}:last_game → room_id (最近游戏)
TTL: 24小时 (广告奖励领取期)
```

---

## 3. Bot 架构详解

### 3.1 核心状态机

```
┌─────────────────────────────────────────────────────────────────┐
│                          Bot State                              │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│   Disconnected ──→ Handshaking ──→ Idle                         │
│        ▲                              │                          │
│        │                              │                          │
│        │                              ▼                          │
│        │                      WaitingForRestart                   │
│        │                              │                          │
│        │                              │                          │
│        │                              ▼                          │
│        │                              InGame                      │
│        │                              │                          │
│        │                              │                          │
│        └──────────────────────────────┘                          │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘

InGame 状态详情:
┌───────────────────────────────────────┐
│ InGame {                              │
│   room_id: String,                   │
│   is_my_turn: bool,                   │
│   awaiting_confirmation: bool,        │
│   last_move_number: u32,              │
│ }                                     │
└───────────────────────────────────────┘
```

### 3.2 核心数据结构

```rust
pub struct Bot {
    pub player_color: PlayerColor,    // 黑/白
    pub variant: String,              // freestyle/renju
    pub engine: Box<dyn GameEngine>,  // AI 引擎
    pub ws: WebSocketClient,          // WebSocket 连接
    pub game_state: GameState,        // 本地棋盘状态
    pub state: BotState,              // 状态机
    pub timeout_ms: u64,              // AI 思考超时
    pub room_id: Option<String>,       // 当前房间 ID
    pub quick_match: bool,            // 是否快速匹配
    pub awaiting_game_state_since: Option<Instant>,  // 等待状态超时
    pub ad_bonus_available: bool,     // 广告奖励可用
    pub making_move: Arc<Mutex<bool>>, // 互斥锁防并发
}
```

### 3.3 消息处理循环

```rust
async fn message_loop(&mut self) -> Result<()> {
    loop {
        // 1. 接收消息 (1秒超时)
        let check_result = 
            tokio::time::timeout(Duration::from_secs(1), self.ws.receive()).await;
        
        // 2. 处理定时器
        self.process_timers(now).await;
        
        match check_result {
            Ok(Some(msg)) => {
                // 3. 处理消息
                self.process_message(msg).await?;
            }
            Ok(None) => break,  // 连接断开
            Err(_) => {}       // 超时，继续循环
        }
    }
}
```

### 3.4 关键消息处理

#### handshake → handshake_ok

```
发送 ClientMessage::Handshake { public_key, timestamp }
    │
    ▼
接收 ServerMessage::HandshakeOk { your_id, your_elo }
    │
    ▼
更新本地状态，开始游戏流程
```

#### quick_match → matchmaking_update → match_found

```
发送 ClientMessage::QuickMatch { variant }
    │
    ▼
接收 ServerMessage::MatchmakingUpdate { status, queue_size }
    │
    ▼
(可选) 重复接收状态更新
    │
    ▼
接收 ServerMessage::MatchFound {
    room_id, player_black, player_white, your_color
}
    │
    ▼
调用 start_game(room_id)
    │
    ├─────────────────────────────────────┐
    │                                     │
    ▼                                     ▼
黑棋 (my_turn = true)               白棋 (my_turn = false)
直接调用 make_move()                 等待 game_state
```

#### game_state 消息处理

```rust
async fn handle_game_state(&mut self, msg: serde_json::Value) {
    // 1. 解析消息
    let next_player = msg["next_player"].as_u64().unwrap_or(1);
    let move_number = msg["move_number"].as_u64().unwrap_or(0);
    let game_over = msg["game_over"].as_bool().unwrap_or(false);
    
    // 2. 同步棋盘状态
    if let Some(board) = msg["board"].as_array() {
        self.game_state.sync_from_server_board(board);
        self.engine.sync_from_board(&board_u8);
    }
    
    // 3. 判断是否轮到我
    let should_move = 
        (next_player == 1 && self.player_color == Black)
        || (next_player == 2 && self.player_color == White);
    
    // 4. 更新状态
    if let BotState::InGame(state) = &mut self.state {
        state.is_my_turn = should_move && !state.awaiting_confirmation;
        state.last_move_number = move_number;
        self.awaiting_game_state_since = None;
    }
    
    // 5. 如果该我走，调用 AI
    if state.is_my_turn {
        self.make_move().await?;
    }
}
```

#### make_move 流程 (防并发关键)

```rust
async fn make_move(&mut self) -> Result<()> {
    // 1. 互斥锁 - 防止并发调用
    let guard = match self.making_move.try_lock() {
        Ok(guard) => guard,
        Err(_) => {
            debug!("Another move in progress, skipping");
            return Ok(());
        }
    };
    let _guard = guard;  // 作用域结束时自动释放
    
    // 2. 立即标记为等待确认 (关键!)
    if let BotState::InGame(state) = &mut self.state {
        state.awaiting_confirmation = true;
        state.is_my_turn = false;  // 不再轮到我，直到 game_state 确认
    }
    
    // 3. AI 决策
    let start = Instant::now();
    let best_move = self.engine.get_best_move(my_color);
    
    if let Some(mv) = best_move {
        // 4. 思考延迟
        tokio::time::sleep(Duration::from_millis(AI_THINK_DELAY_MS)).await;
        
        // 5. 最终检查
        if self.game_state.is_game_over() { return Ok(()); }
        if !self.is_my_turn() { return Ok(()); }
        
        // 6. 发送落子
        self.ws.send_move(room_id, mv.col, mv.row).await?;
        
        // 7. 等待服务器处理
        tokio::time::sleep(Duration::from_millis(100)).await;
    }
    
    Ok(())
}
```

### 3.5 race condition 修复说明

#### 问题: 多次并发调用 make_move

**原流程 (有 bug)**:

```
时间线:
T0: handle_game_state → is_my_turn=true → make_move()
T1: make_move() 发送移动，开始 100ms 等待
T2: 另一个 handle_game_state 到来
     is_my_turn = true && !false = true  ← awaiting_confirmation 还是 false!
T3: 第二次 make_move() 被调用
T4: 又一个 game_state...
...
T100: 10 个移动已发送!
T101: move_ok 终于到来
```

**修复方案**:

1. **make_move() 入口立即设置状态**:
```rust
state.awaiting_confirmation = true;
state.is_my_turn = false;
```

2. **互斥锁作为第二道防线**:
```rust
let guard = self.making_move.try_lock()?;
```

**修复后流程**:

```
T0: handle_game_state → make_move()
T1: make_move() 入口: awaiting_confirmation=true, is_my_turn=false
T2: 另一个 handle_game_state 到来
     is_my_turn = true && !true = false  ← 不再触发 make_move
T100: move_ok 到来
T101: handle_game_state 检查 should_move
     如果该我走: make_move()
```

---

## 4. 消息流程图

### 4.1 完整游戏流程

```
┌────────┐                    ┌────────────────┐                    ┌────────┐
│ Bot A  │                    │    Server      │                    │ Bot B  │
└───┬────┘                    └───────┬────────┘                    └───┬────┘
    │                                  │                                │
    │ 1. WebSocket 连接                │                                │
    │ ─────────────────────────────────>│                                │
    │                                  │                                │
    │ 2. Handshake { public_key }     │                                │
    │ ─────────────────────────────────>│                                │
    │                                  │                                │
    │ 3. HandshakeOk { your_id, elo } │                                │
    │ <─────────────────────────────────│                                │
    │                                  │                                │
    │ 4. QuickMatch { variant }        │                                │
    │ ─────────────────────────────────>│                                │
    │                                  │                                │
    │                                  │  ← Bot B 也发起快速匹配          │
    │                                  │                                │
    │ 5. MatchmakingUpdate             │                                │
    │ <─────────────────────────────────│                                │
    │                                  │                                │
    │ 6. 匹配成功，创建房间              │                                │
    │                                  │                                │
    │ 7. MatchFound {                  │                                │
    │      room_id,                   │                                │
    │      player_black/white,         │                                │
    │      your_color=black            │                                │
    │ <─────────────────────────────────│                                │
    │                                  │                                │
    │ 8. GameState { next_player=1 }  │ ← 广播给双方                    │
    │ <─────────────────────────────────│                                │
    │                                  │                                │
    │ 9. 落子: Move { x, y }          │                                │
    │ ─────────────────────────────────>│                                │
    │                                  │                                │
    │ 10. MoveOk + GameState 广播      │                                │
    │ <─────────────────────────────────│ ───────────────────────────────>│
    │                                  │                                │
    │  (重复 9-10 步直到分出胜负)        │                                │
    │                                  │                                │
    │ 11. GameOver { winner, elo }    │                                │
    │ <─────────────────────────────────│ ───────────────────────────────>│
    │                                  │                                │
```

### 4.2 回合制状态流转

```
                    ┌─────────────────┐
                    │   游戏开始      │
                    │ next_player=1  │
                    └────────┬────────┘
                             │
                             │ 服务端广播 GameState
                             ▼
              ┌──────────────────────────────┐
              │        黑棋回合             │
              │ is_my_turn = true (Bot A)   │
              └─────────────┬──────────────┘
                            │
                            │ Bot A 调用 make_move()
                            ▼
              ┌──────────────────────────────┐
              │    发送 Move { x, y }       │
              └─────────────┬──────────────┘
                            │
                            │ 服务端处理
                            ▼
              ┌──────────────────────────────┐
              │ 更新 board, next_player=2   │
              │ 检查胜负                     │
              └─────────────┬──────────────┘
                            │
                            │ 广播 MoveOk + GameState
                            ▼
              ┌──────────────────────────────┐
              │        白棋回合              │
              │ is_my_turn = true (Bot B)   │
              └─────────────┬──────────────┘
                            │
                            │ Bot B 调用 make_move()
                            ▼
              ┌──────────────────────────────┐
              │    发送 Move { x, y }       │
              └─────────────┬──────────────┘
                            │
                            │ 服务端处理
                            ▼
              ┌──────────────────────────────┐
              │ 更新 board, next_player=1   │
              │ 检查胜负                     │
              └─────────────┬──────────────┘
                            │
                            │ (重复直到游戏结束)
                            ▼
                    ┌───────────────┐
                    │   GameOver    │
                    └───────────────┘
```

---

## 5. 组件关系矩阵

| 功能 | WebSocket Handler | MatchmakingService | RoomService | Database | Redis |
|------|------------------|-------------------|-------------|----------|-------|
| **连接管理** | 创建/销毁 session | - | - | - | - |
| **消息路由** | ClientMessage → Handler | - | - | - | - |
| **玩家认证** | Handshake 验证 | - | - | 查询 player | - |
| **快速匹配** | QuickMatch → MM | 队列管理, ELO 匹配 | - | - | - |
| **房间创建** | CreateRoom → Room | create_room() | 初始化 | - | - |
| **加入房间** | JoinRoom → Room | - | AddPlayer | - | - |
| **落子验证** | Move → Room | - | handle_make_move | - | - |
| **状态广播** | - | - | broadcast_game_state | - | - |
| **胜负判定** | - | - | check_winner | - | - |
| **ELO 更新** | - | - | handle_game_over | update_stats | - |
| **游戏记录** | - | - | handle_game_over | save_game | save_game_outcome |
| **广告奖励** | RequestAdBonus | - | - | - | set_player_last_game |

---

## 6. 关键配置项

### 6.1 服务器配置 (config.yaml)

```yaml
server:
  host: "0.0.0.0"
  port: 8765

matchmaking:
  max_wait_seconds: 60      # 最大等待时间
  max_elo_diff: 500          # 最大 ELO 差
  queue_check_interval_ms: 500 # 队列检查间隔
  elo_expansion_rate: 10     # ELO 扩展率 (每秒)
  base_elo_diff: 100         # 基础 ELO 差

room:
  cleanup_delay_seconds: 60  # 游戏结束清理延迟

database:
  host: "localhost"
  port: 5432
  name: "rainstorm"

redis:
  host: "localhost"
  port: 6379
```

### 6.2 Bot 配置

```rust
// 默认值
const AI_THINK_DELAY_MS: u64 = 50;           // AI 思考延迟
const DEFAULT_MOVE_TIMEOUT_MS: u64 = 5000;   // 移动超时
const GAME_STATE_TIMEOUT_SECS: u64 = 10;      // 状态超时
const GAME_OVER_RESTART_DELAY_SECS: u64 = 5; # 重启延迟
```

---

## 7. 已知问题与修复历史

### 7.1 Race Condition 修复 (2026-02-06)

**问题**: Bot 发送多个移动被服务器拒绝 (403 Not your turn)

**原因**:
1. `make_move()` 在 AI 决策后才设置 `awaiting_confirmation = true`
2. `game_state` 广播在 `make_move()` 返回前到达
3. 导致多个 `make_move()` 并发执行

**修复**:
1. 在 `make_move()` 入口立即设置状态
2. 添加 `Mutex` 互斥锁防止并发

### 7.2 房间注册修复 (2026-02-06)

**问题**: 匹配成功后房间找不到 (404 Room not found)

**原因**: Matchmaking 创建房间后未注册到 `state.rooms`

**修复**:
```rust
// 在 handle_client_message 中添加
rooms.insert(room_id.clone(), room_handle.clone());

// 添加 AddPlayer 命令
let _ = room_handle.send(RoomCommand::AddPlayer {
    player_id: player1_id.clone(),
    tx: player1_tx,  // 使用正确的 tx
});
```

---

## 8. 监控与调试

### 8.1 日志级别

```bash
# 生产环境
RUST_LOG=info

# 调试模式
RUST_LOG=debug,rainstorm::room=debug

# 详细追踪
RUST_LOG=trace
```

### 8.2 关键日志标识

| 日志 | 说明 |
|------|------|
| `[session_id] FORWARD:` | 服务器向客户端发送消息 |
| `WS received [session]:` | 服务器收到客户端消息 |
| `handle_make_move:` | 落子处理入口 |
| `Broadcasting game_state:` | 游戏状态广播 |
| `Matchmaking: status=` | 匹配状态更新 |

### 8.3 常见错误码

| 代码 | 含义 | 处理 |
|------|------|------|
| 400 | 无效请求 | 检查坐标范围 (0-14) |
| 403 | 无权操作 | 不是你的回合 |
| 404 | 资源不存在 | 房间 ID 不存在 |
| 409 | 冲突 | 房间已满 |
| 500 | 服务器错误 | 联系管理员 |

---

## 9. 性能考量

### 9.1 并发模型

- **WebSocket Handler**: 每个连接一个 Task ( Tokio 调度)
- **RoomService**: 每个房间一个 Actor (mpsc 消息处理)
- **MatchmakingService**: 单个全局服务 (DashMap 并发)

### 9.2 扩展建议

1. **房间服务**: 考虑使用 Actix Actor 替代 mpsc
2. **匹配服务**: 考虑分区 (按 ELO 段)
3. **数据库**: 添加读写分离
4. **Redis**: 集群模式支持

---

## 10. 文件结构

```
rainstorm/
├── src/
│   ├── main.rs              # 服务器入口 + WebSocket 处理
│   ├── messages.rs          # 消息定义
│   ├── db.rs               # PostgreSQL 操作
│   ├── redis.rs            # Redis 操作
│   ├── elo.rs              # ELO 计算
│   ├── game.rs             # 游戏规则
│   ├── matchmaking/
│   │   ├── mod.rs          # 匹配接口定义
│   │   └── service.rs      # 匹配服务实现
│   └── room/
│       ├── mod.rs          # 房间接口定义
│       └── service.rs       # 房间服务实现
│
rainstorm-auto-bot/
├── src/
│   ├── main.rs             # Bot 入口 + 状态机
│   ├── ws_client.rs        # WebSocket 客户端
│   ├── game_state.rs       # 本地游戏状态
│   ├── config.rs           # Bot 配置
│   └── rapfi/              # RAPFI AI 引擎
│
gomoku-ai/
└── src/
    ├── board.rs            # 棋盘表示
    └── engine.rs           # AI 引擎
```

---

*文档版本: 2026-02-06*
*作者: Rainstorm Development Team*
