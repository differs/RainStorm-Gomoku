# Rainstorm 代码问题跟踪文档

> 创建日期：2026-02-06
> 最后更新：2026-02-06
> 状态：待修复

本文档跟踪所有代码审查中发现的问题，按优先级分类，使用 `[ ]` 标记未完成，`[x]` 标记已完成。

---

## 目录

- [高优先级问题](#高优先级问题)
- [中优先级问题](#中优先级问题)
- [低优先级问题](#低优先级问题)
- [架构设计问题](#架构设计问题)
- [已修复问题](#已修复问题)

---

## 高优先级问题

> 必须在下个迭代修复的问题

### H-001: 数据库层使用全局 Mutex 阻塞并发

**严重程度**: 🔴 严重
**状态**: `[x] 已修复`

**位置**: `src/db/mod.rs:40`

```rust
// 当前正确设计
pub type PlayerDatabaseArc = Arc<PlayerDatabase>;  // 无需 Mutex
```

**修复内容** (2026-02-06):
- 移除 `tokio::sync::Mutex<PlayerDatabase>` 包装
- `PlayerDatabaseArc` 现在直接持有 `Arc<PlayerDatabase>`
- 删除了所有 `.lock().await` 调用
- 所有数据库调用改为直接访问 `state.db.method().await`

**验证结果**:
```bash
cargo check --bin rainstorm-server  # ✅ 通过
cargo test --lib                    # ✅ 通过
```

---

### H-002: 模块文档缺失

**严重程度**: 🟠 高
**状态**: `[x] 已修复`

**已添加文档的模块**:
| 模块 | 文件位置 |
|------|---------|
| config | `src/config/mod.rs` |
| crypto | `src/crypto/mod.rs` |
| db | `src/db/mod.rs` |
| elo | `src/elo/mod.rs` |
| game | `src/game/mod.rs` |
| geo | `src/geo/mod.rs` |
| messages | `src/messages.rs` |
| redis | `src/redis/mod.rs` |
| room | `src/room/mod.rs` |
| room_manager | `src/room_manager/mod.rs` |
| state | `src/state.rs` |

**修复内容** (2026-02-06):
- 添加模块级文档注释 (`//!`)
- 添加 `lib.rs` 中的类型别名和常量文档

---

### H-003: 日志级别误用

**严重程度**: 🟠 高
**状态**: `[x] 已修复`

**位置**: `src/main.rs`

| 行号 | 修复前 | 修复后 |
|------|--------|--------|
| 84 | `info!("WS received [session]: ...")` | `debug!(...)` |
| 86 | `info!("Parsed [session]: {:?}")` | `debug!(...)` |
| 105 | `info!("[{}] SENDING: ...")` | `debug!(...)` |
| 400 | `info!("[{}] Move: ...")` | `debug!(...)` |
| 408 | `info!("[{}] Move sent")` | `debug!(...)` |

**验证结果**:
- `cargo check --lib` ✅ 通过
- `cargo test --lib` ✅ 通过 (35 tests)

---

### H-004: Renju 禁手规则未实现

**严重程度**: 🟠 高
**状态**: `[x] 已修复`

**位置**: `src/game/mod.rs`

**新增内容** (2026-02-06):
1. **ForbiddenMove 错误变体** - 添加到 `InvalidMoveError` 枚举
2. **`is_forbidden_move` 方法** - 检测禁手模式:
   - 长连 (Overline): 超过5子
   - 双三 (Double-three): 两个活三
   - 双四 (Double-four): 两个冲四
3. **`make_move` 验证** - 在 `GameState::make_move` 中检查禁手

**禁手规则**:
- 仅对黑棋 (player == 1) 检查
- 仅在 Renju 规则下检查 (`has_forbidden_moves == true`)

**验证结果**:
- `cargo check --lib` ✅ 通过
- `cargo test --lib` ✅ 通过 (35 tests)

---

### H-005: MatchmakingCommand 枚举缺失变体

**严重程度**: 🔴 严重
**状态**: `[x] 已验证 - 非问题`

**调查结果** (2026-02-06):
- `ReconnectPlayer` 变体在代码库中**不存在**
- `MatchmakingCommand` 枚举已完整实现所有必要变体
- 原始 issue 中提到的 `service.rs:103` 引用不存在

**结论**: 此问题可能是误报或已在早期重构中解决，无需额外修复。

---

## 中优先级问题

> 建议在后续版本中修复

### M-001: 中英文注释混用

**严重程度**: 🟡 中
**状态**: `[ ] 待修复`

**位置**: `src/room/service.rs`

| 行号 | 当前 | 应改为 |
|------|------|--------|
| 11 | `/// Room command enum - 替代原来的 RoomMsg` | `/// Room command enum` |
| 42 | `/// 房间内部状态` | `/// Internal room state` |
| 176 | `/// 启动房间服务` | `/// Start room service` |
| 220 | `/// 处理玩家加入` | `/// Handle player joining` |

---

### M-002: 函数文档注释不完整

**严重程度**: 🟡 中
**状态**: `[ ] 待修复`

| 文件 | 函数 | 缺失内容 |
|------|------|---------|
| `src/main.rs:61` | `handle_ws_session` | 参数说明 (`state`, `ip`) |
| `src/main.rs:191` | `handle_client_message` | 整体功能描述 |
| `src/room/service.rs:292` | `handle_make_move` | 错误情况说明 |
| `src/matchmaking/service.rs:116` | `handle_join_queue` | 副作用说明 |

---

### M-003: Matchmaking 服务内部无定时轮询

**严重程度**: 🟡 中
**状态**: `[ ] 待修复`

**位置**: `src/matchmaking/service.rs:64-80`

**问题**: 匹配处理依赖外部定时发送 `Process` 命令，不够稳健

**当前实现**:
```rust
// main.rs 外部定时触发
actix_web::rt::spawn(async move {
    let mut interval = tokio::time::interval(Duration::from_millis(500));
    loop {
        interval.tick().await;
        let _ = matchmaking_handle_for_process.send(MatchmakingCommand::Process);
    }
});
```

**建议改进**: `MatchmakingService` 内部自行管理定时任务

---

### M-004: 房间超时清理不完善

**严重程度**: 🟡 中
**状态**: `[ ] 待修复`

**位置**: `src/room/service.rs:689-693`

```rust
async fn cleanup(&self) {
    let room_id = self.state.read().await.id.clone();
    self.rooms.remove(&room_id);
}
```

**问题**:
- 仅在收到 `Stop` 命令时清理
- 无独立超时检测机制
- 依赖外部 `RoomManagerService` 不可靠

**建议**: 在 `RoomService.run()` 循环中添加超时检测

---

### M-005: Redis/数据库错误处理不一致

**严重程度**: 🟡 中
**状态**: `[ ] 待修复`

**位置**: `src/room/service.rs:695rust
// 仅记录警告，未-726`

```向上传播错误
if let Err(e) = redis_clone.lock().await.save_game_outcome(...) {
    warn!("Failed to save game outcome: {}", e);
    // 静默失败，可能导致数据丢失
}
```

---

## 低优先级问题

> 可在资源允许时处理

### L-001: rustfmt.toml 配置不完整

**严重程度**: 🟢 低
**状态**: `[ ] 待修复`

**建议添加配置**:
```toml
overflow_delimited_eq = true    # 长类型定义换行
fn_args_layout = "Vertical"     # 函数参数垂直布局
error_on_line_overflow = true  # 超长行报错
```

---

### L-002: CI 缺少格式检查

**严重程度**: 🟢 低
**状态**: `[ ] 待修复`

**建议**添加到 CI 流程:
```yaml
- name: Check formatting
  run: cargo fmt --check -- --diff
```

---

### L-003: K_FACTOR 应可配置

**严重程度**: 🟢 低
**状态**: `[ ] 待修复`

**位置**: `src/elo/mod.rs:3`

```rust
pub(crate) const K_FACTOR: f64 = 32.0;
```

**建议**: 移入配置系统，支持运行时调整

---

### L-004: 锁获取顺序不一致风险

**严重程度**: 🟢 低
**状态**: `[ ] 待修复`

**位置**: `src/room/service.rs:599-636`

**问题**: 多处分别获取 `state`、`black_tx`、`white_tx`、`spectators` 读锁

**建议**: 统一锁获取顺序，避免潜在死锁

---

### L-005: 提供更友好的 ELO API

**严重程度**: 🟢 低
**状态**: `[ ] 待修复`

**建议**添加便利方法:
```rust
impl EloCalculator {
    pub fn calculate_for_win(rating: f64, opponent_rating: f64) -> i32 { }
    pub fn calculate_for_loss(rating: f64, opponent_rating: f64) -> i32 { }
    pub fn calculate_for_draw(rating: f64) -> i32 { }
}
```

---

## 架构设计问题

### A-001: 全局 Mutex 设计缺陷

**状态**: `[ ] 待修复`
**优先级**: 🔴 最高
**相关**: [H-001](#h-001-数据库层使用全局-mutex-阻塞并发)

### A-002: 状态访问模式

**状态**: `[ ] 待审查`
**描述**: `AppState` 中多处独立访问 `matchmaking_handle` 和 `room_manager_handle`

**位置**: `src/main.rs:88-96`

```rust
// 可能的状态同步问题
match handle_client_message(
    &client_msg,
    &state,           // 传递 &AppState
    &mut player_id,
    // ...
).await
```

**建议**: 审查所有状态访问点，确保一致性

---

## 已修复问题

> 以下问题已在重构中解决

### ✅ F-001: lib.rs 模块入口

**状态**: `[x] 已修复`
**修复日期**: 2026-02-06

创建 `src/lib.rs` 作为核心库入口，统一导出所有模块和类型。

---

### ✅ F-002: 单元测试覆盖

**状态**: `[x] 已修复`
**修复日期**: 2026-02-06

添加测试:
- `src/elo/tests.rs` (15+ 测试)
- `src/game/tests.rs` (12+ 测试)
- `src/config/tests.rs` (3+ 测试)
- `src/matchmaking/tests.rs` (2+ 测试)

---

### ✅ F-003: 性能基准框架

**状态**: `[x] 已修复`
**修复日期**: 2026-02-06

创建 `benches/benchmarks.rs` 和 `benches/Cargo.toml`

---

### ✅ F-004: 压力测试脚本

**状态**: `[x] 已修复`
**修复日期**: 2026-02-06

创建 `scripts/stress_test.py`

---

### ✅ F-005: rustfmt.toml 配置

**状态**: `[x] 已修复`
**修复日期**: 2026-02-06

创建统一格式化配置文件

---

### ✅ F-006: game/mod.rs Board 实现

**状态**: `[x] 已修复`
**修复日期**: 2026-02-06

修复 `make_move` 错误类型返回顺序

---

## 快速修复清单

复制以下内容到终端执行:

```bash
# 1. 检查格式
cargo fmt --check -- --diff

# 2. 运行测试
cargo test --lib

# 3. 检查警告
cargo check --all-targets 2>&1 | grep -E "warning:"

# 4. 查看文档
cargo doc --no-deps --document-private-items
```

---

## 更新日志

| 日期 | 更新内容 | 更新人 |
|------|---------|--------|
| 2026-02-06 | 创建初始文档 | AI Assistant |
| 2026-02-06 | 完成 H-001: 数据库 Mutex 重构 | AI Assistant |
| 2026-02-06 | 完成 H-002: 添加模块文档 (config, crypto, db, elo, geo, messages, redis, room, room_manager, state) | AI Assistant |
| 2026-02-06 | 完成 H-003: 日志级别优化 (WS消息、Move消息改为debug) | AI Assistant |
| 2026-02-06 | 完成 H-004: Renju 禁手规则实现 (长连、双三、双四检测) | AI Assistant |
| 2026-02-06 | 完成 H-005: 验证 ReconnectPlayer 非问题 | AI Assistant |

---

> 建议：每周更新本文档状态，标记已完成问题，记录新发现问题
