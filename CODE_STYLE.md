# Rainstorm 代码规范

## 1 概述

本文档定义了 Rainstorm Gomoku 服务器项目的代码规范，所有贡献者必须遵循这些规范。良好的代码规范是保证代码质量、降低维护成本、提升团队协作效率的基础。

## 2 代码风格

### 2.1 格式与缩进

所有 Rust 代码必须使用 `rustfmt` 进行格式化。项目的根目录下应包含 `rustfmt.toml` 配置文件，确保所有开发者使用一致的格式化规则。缩进使用 4 个空格，禁止使用制表符（Tab）。单行代码长度不应超过 100 个字符，对于超长的表达式或函数调用，应合理换行并保持缩进一致。空行的使用应保持克制，函数之间使用一个空行分隔，函数内部的逻辑块之间可以根据需要使用空行增加可读性。

### 2.2 导入排序

Rust 的 `use` 导入应按照标准库、外部 crate、内部模块的顺序排列，各部分之间使用空行分隔。标准库导入放在最前面，然后是外部 crate 的导入，最后是内部 `crate::` 或 `super::` 导入。在每个分组内部，应按字母顺序排列。例如：

```rust
use std::sync::Arc;
use std::time::Duration;

use actix_web::{web, HttpResponse, Responder};
use serde::{Deserialize, Serialize};
use tokio::sync::Mutex;

use crate::config::Config;
use crate::db::PlayerDatabase;
use crate::messages::{ClientMessage, ServerMessage};
```

### 2.3 括号与空格

在二元运算符（如 `+`、`-`、`==`）两侧应添加空格，但在前缀运算符（如 `&`、`*`、`!`）和后缀运算符（如 `?`、方法调用）周围不应添加空格。在大括号的位置上，`if`、`match`、函数等代码块的开括号应与关键字在同一行，中间添加一个空格。闭括号单独占一行，与开括号的关键字对齐。

## 3 命名规范

### 3.1 通用命名规则

命名应具有描述性，能够清晰表达变量、函数或类型的用途。避免使用无意义的缩写（如 `cnt` 代替 `count`、`usr` 代替 `user`），除非是广泛认可的缩写（如 `id`、`http`、`db`）。同一个概念在代码库中应使用一致的名称，避免同义词混用（如同时使用 `player` 和 `user` 指代同一实体）。

### 3.2 标识符命名风格

Rust 命名惯例要求使用 snake_case（小写字母加下划线）命名变量、函数和模块。结构体、枚举及其变体使用 PascalCase（每个单词首字母大写）。常量（`const`）和静态变量（`static`）使用 SCREAMING_SNAKE_CASE（全大写加下划线）。类型参数使用简短的 PascalCase 名称（如 `T`、`U`、`E`）。

```rust
// 变量与函数：snake_case
let player_count = 10;
fn get_player_hot_data(player_id: &str) -> Option<PlayerHotData> { }

// 结构体与枚举：PascalCase
struct RoomConfig {
    room_id: String,
    max_spectators: usize,
}

enum RoomCommand {
    AddPlayer { player_id: String },
    MakeMove { x: u8, y: u8 },
}

// 常量：SCREAMING_SNAKE_CASE
const MAX_CONNECTIONS: usize = 50000;
const K_FACTOR: f64 = 32.0;
```

### 3.3 特定领域的命名约定

在项目特定领域，应遵循以下命名约定。玩家标识统一使用 `player_id`，不应混用 `user_id`、`player_key` 或其他变体。房间标识统一使用 `room_id`。游戏标识统一使用 `game_id`。公钥相关变量使用 `public_key` 或其缩写 `pubkey`，私钥使用 `private_key` 或 `secret_key`。ELO 等级相关变量统一使用 `elo` 而非 `rating` 或 `score`。消息通道的发送端使用 `tx` 命名，接收端使用 `rx` 命名，与 Rust 生态的惯例保持一致。

## 4 错误处理

### 4.1 错误类型定义

所有自定义错误类型应使用 `thiserror` 库定义，实现 `std::fmt::Display` 和 `std::fmt::Debug` trait。错误类型应包含足够的上下文信息，便于调试和问题排查。对于模块级别的错误，应在模块内定义统一的错误枚举。例如：

```rust
#[derive(Error, Debug)]
pub enum RoomError {
    #[error("Room {room_id} not found")]
    RoomNotFound { room_id: String },

    #[error("Player {player_id} is not in room {room_id}")]
    PlayerNotInRoom { player_id: String, room_id: String },

    #[error("Not your turn")]
    NotYourTurn,

    #[error("Invalid move at ({x}, {y}): {reason}")]
    InvalidMove { x: u8, y: u8, reason: String },
}
```

### 4.2 错误传播策略

在异步代码中，应优先使用 `?` 运算符传播错误，而非显式的 `match` 或 `unwrap`。对于需要记录日志的错误，应在传播前添加适当的日志语句。当错误需要转换为调用方更合适的错误类型时，应实现 `From` trait 进行自动转换。

```rust
async fn handle_make_move(
    &self,
    player_id: String,
    x: u8,
    y: u8,
) -> Result<(), RoomError> {
    let state = self.state.read().await;

    // 检查游戏是否已结束
    if state.game_over {
        return Err(RoomError::GameAlreadyOver);
    }

    // 检查是否是该玩家的回合
    let expected_player = match state.next_player {
        1 => &state.black_player,
        2 => &state.white_player,
        _ => return Err(RoomError::InvalidGameState),
    };

    if expected_player.as_ref() != Some(&player_id) {
        warn!("Player {} attempted to move out of turn", player_id);
        return Err(RoomError::NotYourTurn);
    }

    // 验证坐标
    if x >= 15 || y >= 15 {
        return Err(RoomError::InvalidMove {
            x,
            y,
            reason: "Coordinates out of bounds".to_string(),
        });
    }

    Ok(())
}
```

### 4.3 错误码规范

对于需要暴露给客户端的错误，应在消息协议中定义统一的错误码体系。错误码应按功能模块划分，采用四位数字编码：千位表示模块类别，百位、十位、个位表示具体错误。建议的错误码划分如下：

| 模块 | 错误码范围 | 说明 |
|------|-----------|------|
| 通用 | 0001-0099 | 通用错误，如参数验证失败、认证失败 |
| 房间 | 1000-1999 | 房间相关错误，如房间不存在、无法加入 |
| 游戏 | 2000-2999 | 游戏相关错误，如无效移动、游戏已结束 |
| 匹配 | 3000-3999 | 匹配相关错误，如匹配失败、队列操作错误 |
| 数据库 | 4000-4999 | 数据库操作错误 |
| 缓存 | 5000-5999 | Redis 等缓存系统错误 |

## 5 日志规范

### 5.1 日志级别定义

日志级别的使用应遵循以下原则。`error!` 级别用于表示需要立即关注的严重问题，如服务崩溃、数据库连接失败、无法处理的错误等。`warn!` 级别用于表示潜在问题的警告信息，如配置缺失使用默认值、非预期的业务状态等。`info!` 级别用于表示正常的业务事件，如玩家登录、游戏开始、游戏结束等。`debug!` 级别用于详细的调试信息，如消息内容、函数调用参数、循环变量等。`trace!` 级别用于最细粒度的追踪信息，仅在排查特定问题时启用。

### 5.2 日志消息格式

所有日志消息应包含足够的上下文信息，便于问题排查。日志消息应使用大写字母开头，使用陈述句而非问句结尾。对于关键操作，应记录操作者标识和操作结果。以下是推荐的日志消息格式：

```rust
// 玩家登录日志
info!("Player {} logged in from {}", player_id, country);

// 游戏创建日志
info!("Room {} created by player {} with rules {:?}", room_id, player_id, rules);

// 匹配成功日志
info!("Match found for player {}: vs {} in room {}", player_id, opponent_id, room_id);

// 错误日志应包含上下文
error!("Failed to save game outcome for room {}: {}", room_id, e);

// 警告日志应说明原因和建议
warn!("Player {} has exceeded max connections ({}), disconnecting oldest",
      player_id, max_connections);
```

### 5.3 禁止的日志模式

以下日志模式应严格禁止。禁止在循环体内使用 `info!` 级别日志，除非是有限次数的调试循环。禁止记录敏感信息，如密码、私钥、会话 token 等。禁止使用 `println!` 或 `eprintln!` 进行日志输出，应始终使用 `tracing` 框架。禁止记录完整的消息体或请求数据，如需调试应使用 `debug!` 级别并考虑脱敏处理。

## 6 安全规范

### 6.1 认证与授权

所有需要身份验证的 API 端点必须验证请求者的身份。对于 WebSocket 连接，客户端必须在建立连接后的首个消息中提供身份凭证，服务器应验证该凭证的有效性和所有权。禁止在身份验证流程中使用容易被预测或重放的令牌。所有身份验证相关的错误消息应保持通用，避免泄露用户是否存在的信息。

### 6.2 输入验证

所有外部输入在处理前必须进行验证。数值类型应检查范围（如坐标必须在 0-14 之间）。字符串类型应检查长度和格式（如公钥必须是有效的十六进制编码）。枚举类型的输入必须验证是否属于已定义的变体。禁止直接使用外部输入作为 SQL 查询的一部分，必须使用参数化查询。

```rust
// 坐标验证示例
fn validate_move(x: u8, y: u8) -> Result<(), GameError> {
    if x >= BOARD_SIZE || y >= BOARD_SIZE {
        return Err(GameError::InvalidCoordinates {
            x,
            y,
            max: BOARD_SIZE - 1,
        });
    }
    Ok(())
}

// 数据库查询必须使用参数化查询
pub async fn get_player_stats(&self, player_id: &str) -> Result<PlayerStats, sqlx::Error> {
    sqlx::query_as!(
        PlayerStats,
        r#"SELECT player_id, elo, wins, losses, draws, streak, max_streak, country
           FROM player_stats WHERE player_id = $1"#,
        player_id
    )
    .fetch_one(&self.pool)
    .await
}
```

### 6.3 加密与密钥管理

敏感数据（如私钥、会话密钥）必须从环境变量或安全的密钥管理系统加载，禁止硬编码在源代码中。密钥在使用时应尽可能减少内存中的暴露时间。加密算法应使用业界公认的标准化算法，避免自行实现加密逻辑。临时密钥（如会话密钥）应定期轮换。

```rust
// 从环境变量加载密钥
fn load_private_key() -> Result<SigningKey, CryptoError> {
    let key_hex = std::env::var("PRIVATE_KEY")
        .map_err(|_| CryptoError::MissingKey)?;

    let key_bytes = hex::decode(key_hex)
        .map_err(|_| CryptoError::InvalidKeyFormat)?;

    if key_bytes.len() < 32 {
        return Err(CryptoError::InvalidKeyFormat);
    }

    let sk_bytes: [u8; 32] = key_bytes[..32]
        .try_into()
        .map_err(|_| CryptoError::InvalidKeyFormat)?;

    Ok(SigningKey::from_bytes(&sk_bytes))
}
```

### 6.4 速率限制与资源保护

所有公开的 API 端点必须实现速率限制。WebSocket 连接应限制单 IP 的最大连接数。数据库连接池必须有明确的容量限制，禁止无限制创建连接。应实现连接超时机制，避免资源被长时间占用。

## 7 配置管理

### 7.1 配置结构规范

所有配置项应定义在 `config` 模块中，使用 `serde` 进行反序列化。配置结构体应实现 `Default` trait，提供安全的默认值。配置结构体应实现 `Clone` trait，便于在异步任务中传递。敏感配置（如数据库密码）应标注并在文档中说明其敏感性。

```rust
#[derive(Debug, Clone, Deserialize)]
pub struct DatabaseConfig {
    pub host: String,
    pub port: u16,
    pub username: String,
    #[serde(skip_serializing)]
    pub password: String,
    pub database: String,
    #[serde(default = "default_pool_size")]
    pub pool_size: u32,
    pub ssl_mode: String,
}

fn default_pool_size() -> u32 {
    10
}

impl Default for DatabaseConfig {
    fn default() -> Self {
        Self {
            host: "localhost".to_string(),
            port: 5432,
            username: "gomoku".to_string(),
            password: String::new(),
            database: "gomoku".to_string(),
            pool_size: 10,
            ssl_mode: "prefer".to_string(),
        }
    }
}
```

### 7.2 配置加载规范

配置应支持多级来源，按优先级从高到低为：环境变量、命令行参数、指定配置文件、默认配置文件、系统默认路径。配置加载错误应有清晰的错误消息，说明缺失或错误的配置项。配置值的验证应在加载后立即进行，拒绝无效的配置组合。

### 7.3 配置项命名

配置项名称应使用 snake_case，与代码中的变量命名保持一致。配置项应有文档注释说明其用途、默认值和有效范围。相关配置项应分组，形成逻辑上的配置节。

## 8 测试规范

### 8.1 测试分类

测试应分为三个级别：单元测试、集成测试和端到端测试。单元测试测试单个函数或模块的功能，应覆盖核心业务逻辑。集成测试测试多个模块的协作，如房间服务与数据库的交互。端到端测试从客户端视角验证完整的功能流程。所有测试代码应放在模块的 `#[cfg(test)]` 块或 `tests/` 目录下。

### 8.2 单元测试要求

每个公开函数和重要的私有函数应至少有一个对应的测试用例。测试应覆盖正常流程、边界条件和错误处理路径。测试应保持独立，不依赖于特定的执行顺序或全局状态。测试名称应描述测试的场景和预期结果。

```rust
#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_expected_score_equal_ratings() {
        let expected = EloCalculator::expected_score(1000.0, 1000.0);
        assert!((expected - 0.5).abs() < 0.001);
    }

    #[test]
    fn test_expected_score_higher_rated() {
        let expected = EloCalculator::expected_score(1200.0, 1000.0);
        assert!(expected > 0.5);
        assert!((expected - 0.76).abs() < 0.01);
    }

    #[test]
    fn test_invalid_move_coordinates() {
        assert!(validate_move(15, 0).is_err());
        assert!(validate_move(0, 15).is_err());
        assert!(validate_move(u8::MAX, 0).is_err());
    }
}
```

### 8.3 测试覆盖率

核心模块（elo、room、matchmaking、db）的测试覆盖率应达到 80% 以上。新功能提交必须包含对应的测试代码。测试失败应阻止代码合并。

## 9 文档规范

### 9.1 代码注释

每个公开的模块、结构体、函数应添加文档注释（`///` 注释）。文档注释应描述类型或函数的用途、参数含义、返回值说明和可能的错误情况。复杂的算法或有特殊约定的逻辑应在代码中添加解释性注释。禁止使用注释禁用代码（应使用版本控制系统保留历史）。

```rust
/// 五子棋房间服务
///
/// 负责管理房间的生命周期、玩家加入、落子判定和游戏结束处理。
/// 每个房间维护独立的状态，不与其他房间共享。
pub struct RoomService {
    state: Arc<RwLock<RoomState>>,
    players: RoomPlayers,
    // ...
}

/// 处理玩家落子
///
/// # 参数
/// * `player_id` - 执行落子操作的玩家 ID
/// * `x` - 落子横坐标 (0-14)
/// * `y` - 落子纵坐标 (0-14)
///
/// # 返回值
/// 成功时返回 `Ok(())`，失败时返回具体的错误类型
///
/// # 错误
/// * `RoomError::NotYourTurn` - 非当前回合玩家执行落子
/// * `RoomError::InvalidCoordinates` - 坐标超出棋盘范围
/// * `RoomError::PositionOccupied` - 指定位置已有棋子
pub async fn make_move(
    &self,
    player_id: &str,
    x: u8,
    y: u8,
) -> Result<(), RoomError> {
    // ...
}
```

### 9.2 API 文档

WebSocket 消息协议应有完整的 API 文档，说明每种消息的用途、字段含义和响应格式。错误响应应有统一的格式定义和错误码说明。文档应与代码保持同步更新。

## 10 性能规范

### 10.1 异步编程规范

异步函数应避免使用阻塞操作，所有 I/O 操作应使用异步版本。应合理使用并发，通过 `tokio::spawn` 或 `join!`、`try_join!` 等并发原语提升吞吐量。应避免在持有锁的情况下执行异步操作，减少锁的持有时间。

### 10.2 内存管理

应及时释放不再使用的大型数据结构，避免内存泄漏。应使用适当的容器类型（如 `Vec`、`HashMap`、`DashMap`）并设置合理的容量。避免在热路径中分配内存，如有必要应使用对象池或预分配。

### 10.3 数据库访问

数据库查询应使用参数化查询，防止 SQL 注入并提升查询计划缓存效率。应合理使用数据库连接池，配置适当的池大小。应实现必要的缓存策略，减少对数据库的直接访问。

## 11 提交规范

### 11.1 提交信息格式

提交信息应遵循以下格式：

```
<类型>(<模块>): 简短描述

详细说明（可选）

- 破坏性变更说明（可选）
- 相关 Issues（可选）
```

类型标识包括：`feat` 新功能、`fix` 修复 bug、`docs` 文档更新、`style` 代码格式调整、`refactor` 重构、`test` 测试相关、`chore` 构建或辅助工具更新。

### 11.2 提交频率

应进行小步提交，每次提交只包含一个逻辑完整的变更。大规模重构应分解为多个可独立审查和测试的提交。功能开发应保持主分支始终处于可部署状态。

## 12 审查清单

代码提交前应确认以下检查项：

- [ ] 代码已使用 `rustfmt` 格式化
- [ ] 新增功能包含对应的单元测试
- [ ] 所有编译警告已处理
- [ ] 日志输出符合级别规范，不包含敏感信息
- [ ] 输入验证已实现，错误处理完整
- [ ] 配置项已添加文档说明
- [ ] API 变更已更新文档
- [ ] 性能影响已评估，不存在明显的性能问题

## 13 附录

### 13.1 术语表

| 术语 | 定义 |
|------|------|
| Hot Data | 存储在内存中的活跃数据，如在线玩家状态 |
| Cold Data | 持久化存储的数据，如玩家历史战绩 |
| 房间 | 正在进行或等待开始的对战环境 |
| 匹配 | 根据条件将玩家配对组成房间的过程 |

### 13.2 参考资源

- [Rust 代码规范](https://rust-lang.github.io/api-guidelines/)
- [Rust API 指南](https://rust-lang-nursery.github.io/api-guidelines/)
- [Effective Rust](https://www.lurklurk.org/effective-rust/)
