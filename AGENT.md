# Rainstorm Rust 代码规范指南

本文档记录了 Rainstorm Gomoku 服务器项目的 Rust 代码规范和最佳实践。

## Clippy 修复规则

### 1. 方法命名规范
- **避免使用 `from_str` 作为方法名** - 这会与标准库的 `FromStr` trait 混淆
- **推荐使用 `parse`** 作为解析方法名
- 示例：
  ```rust
  // ❌ 错误
  pub fn from_str(result: &str) -> Self { ... }
  
  // ✅ 正确
  pub fn parse(result: &str) -> Self { ... }
  ```

### 2. 类型转换
- **避免不必要的 `as Type` 转换** - 当类型已经匹配时
- 示例：
  ```rust
  // ❌ 错误 - i32 到 i32 的转换
  elo_before: Some(black_elo as i32)
  
  // ✅ 正确
  elo_before: Some(black_elo)
  ```

### 3. 集合参数
- **使用切片 `&[T]` 而不是 `&Vec<T>`**
- 示例：
  ```rust
  // ❌ 错误
  fn process_board(board: &Vec<u8>) { ... }
  
  // ✅ 正确
  fn process_board(board: &[u8]) { ... }
  ```

### 4. Option 处理
- **使用 `as_deref()` 替代 `as_ref().map(|s| s.as_str())`**
- 示例：
  ```rust
  // ❌ 错误
  let is_black = state.black_player.as_ref().map(|s| s.as_str()) == Some(player_id.as_str());
  
  // ✅ 正确
  let is_black = state.black_player.as_deref() == Some(player_id.as_str());
  ```

### 5. 可折叠的 if 语句
- **合并嵌套的 if 语句**
- 示例：
  ```rust
  // ❌ 错误
  if condition1 {
      if condition2 {
          // do something
      }
  }
  
  // ✅ 正确
  if condition1 && condition2 {
      // do something
  }
  ```

### 6. 变量命名
- **未使用的变量添加 `_` 前缀**
- 示例：
  ```rust
  // ❌ 错误
  let player1_country = ...;
  
  // ✅ 正确（如果确实未使用）
  let player1_country = ...;
  match ... {
      player1_country: _,  // 在模式匹配中
  }
  ```

### 7. 模式匹配优化
- **单模式匹配使用 `if let` 替代 `match`**
- 示例：
  ```rust
  // ❌ 错误
  match respond_rx.await {
      Ok(...) => { ... },
      _ => {},
  }
  
  // ✅ 正确
  if let Ok(...) = respond_rx.await {
      ...
  }
  ```

### 8. 枚举变体大小
- **大型枚举变体使用 `#[allow(clippy::large_enum_variant)]`**
- 当枚举变体大小差异不可避免时使用

### 9. 函数参数数量
- **超过7个参数的函数添加 `#[allow(clippy::too_many_arguments)]`**
- 考虑使用配置对象或 builder 模式来减少参数

### 10. Clippy 配置文件
- **`.clippy.toml` 只支持特定的配置选项**
- 不支持 `warn` 和 `deny` 列表
- 配置示例：
  ```toml
  # .clippy.toml
  # 注意：lint 级别应在代码中通过 #![warn(...)] 配置
  ```

## Cargo 功能定义

### 标准功能
```toml
[features]
default = []
e2e-tests = []
test-integration = []
loom = []  # 并发测试（loom）
```

## 文档规范

### 必需文档
- 所有 `pub` 模块、结构体、函数、方法必须有文档注释
- 使用 `#![warn(missing_docs)]` 强制文档检查

### 文档示例
```rust
/// Metrics collection and reporting for the Rainstorm Gomoku server.
///
/// This module provides metrics tracking for server performance monitoring,
/// including connection counts, game statistics, ELO tracking, and message latency.
```

## 常见警告处理

### `unexpected_cfgs`
- 在 `Cargo.toml` 的 `[features]` 中正确定义所有 `cfg` 条件

### `missing_docs`
- 添加完整的文档注释
- 或使用 `#![allow(missing_docs)]` 在模块级别禁用

### `dead_code`
- 添加 `#[allow(dead_code)]` 属性
- 或删除未使用的代码

## 开发流程

1. **提交前检查**
   ```bash
   cargo clippy
   cargo check
   cargo test
   ```

2. **自动修复**
   ```bash
   cargo clippy --fix
   ```

3. **严格模式**
   ```bash
   cargo clippy -- -D warnings
   ```

## 参考资源

- [Rust Clippy 文档](https://rust-lang.github.io/rust-clippy/)
- [Rust API 指南](https://rust-lang.github.io/api-guidelines/)
- [Rust 惯用用法](https://doc.rust-lang.org/book/ch18-00-patterns.html)
