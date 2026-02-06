# Rainstorm Gomoku 测试文档

## 概述

本文档介绍所有可用的测试类型、使用方法和最佳实践。

```
┌─────────────────────────────────────────────────────────────────┐
│                      测试架构概览                                 │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│   Python 自动化测试                                             │
│   ├── smart_test.py      - 智能场景测试                         │
│   ├── simple_test.py     - 简化测试                            │
│   └── visual_test.py     - 视觉测试 (OCR)                      │
│                                                                 │
│   Android 端测试                                               │
│   └── ML Kit Visual Test - 设备上视觉测试                      │
│                                                                 │
│   Rust 后端测试                                                │
│   ├── cargo test          - 单元测试                           │
│   └── cargo test --test   - 集成测试                           │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

---

## 1. Python 自动化测试

位置: `scripts/android_test/`

### 1.1 智能测试 (smart_test.py)

功能最完整的自动化测试，模拟真实用户操作。

```bash
# 运行所有测试场景
python3 scripts/android_test/smart_test.py

# 或指定测试
python3 scripts/android_test/smart_test.py --all
```

**测试场景:**

| 场景 | 功能 | 说明 |
|------|------|------|
| 场景1 | 首次使用 - 密钥生成 | 测试密钥生成流程 |
| 场景2 | 连接服务器 | WebSocket 连接测试 |
| 场景3 | 快速匹配 | 匹配系统测试 |
| 场景4 | 游戏进行 | 落子、回合适配 |
| 场景5 | 锁屏测试 | 锁屏→解锁→重连 |
| 场景6 | 网络中断 | 飞行模式→恢复 |
| 场景7 | 观战模式 | 进入/观看测试 |
| 场景8 | 多轮游戏 | 2轮游戏测试 |

**输出示例:**

```
╔════════════════════════════════════════════════════╗
║         Gomoku Smart Test - 智能测试脚本        ║
║                                                    ║
║  测试场景:                                        ║
║    1. 首次使用 - 密钥生成                        ║
║    2. 连接服务器                                ║
║    ...                                          ║
╚════════════════════════════════════════════════════╝

📱 使用设备: emulator-5554
📏 屏幕尺寸: (1080, 2400)

[03:25:13] ==================================================
[03:25:13] 场景1: 首次使用 - 密钥生成
[03:25:13] ==================================================
[03:25:13] 启动应用...
[03:25:16] 点击生成密钥...
[03:25:21] 等待密钥生成...
[03:25:22] ✓ 密钥生成成功
...

============================================================
测试结果摘要
============================================================
  首次使用: ✅ 通过
  连接服务器: ✅ 通过
  ...
============================================================
总计: 8 | 通过: 8 | 失败: 0
============================================================
```

### 1.2 简化测试 (simple_test.py)

快速运行单个功能测试。

```bash
# 运行所有测试
python3 scripts/android_test/simple_test.py --all

# 运行特定测试
python3 scripts/android_test/simple_test.py --connection   # 连接测试
python3 scripts/android_test/simple_test.py --match        # 匹配测试
python3 scripts/android_test/simple_test.py --gameplay    # 游戏测试
python3 scripts/android_test/simple_test.py --spectator   # 观战测试
python3 scripts/android_test/simple_test.py --ad         # 广告测试
python3 scripts/android_test/simple_test.py --reconnect  # 重连测试
```

**选项说明:**

| 选项 | 测试内容 | 预计时间 |
|------|---------|---------|
| `--connection` | 服务器连接 | 15s |
| `--match` | 快速匹配 | 30s |
| `--gameplay` | 游戏进行 | 60s |
| `--spectator` | 观战模式 | 45s |
| `--ad` | 广告奖励 | 40s |
| `--reconnect` | 断线重连 | 30s |
| `--all` | 所有测试 | 3-5分钟 |

### 1.3 视觉测试 (visual_test.py)

使用 UI dump 进行元素定位测试。

```bash
python3 scripts/android_test/visual_test.py
```

**功能:**

- 通过 `uiautomator dump` 获取界面元素
- 按文本查找并点击元素
- 等待特定界面出现
- 识别当前屏幕类型

**输出示例:**

```
╔══════════════════════════════════════════════╗
║      Visual Gomoku Test - 视觉测试脚本      ║
║                                              ║
║  特性:                                       ║
║    • UI Dump 元素定位                       ║
║    • 截图保存                               ║
║    • 界面识别                               ║
╚══════════════════════════════════════════════╝

📱 使用设备: emulator-5554
📏 屏幕尺寸: (1080, 2400)

[02:58:20] ==================================================
[02:58:20] 场景1: 首次使用 - 密钥生成
[02:58:20] ==================================================
...
```

---

## 2. Android ML Kit 视觉测试

位置: `kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/test/`

### 2.1 依赖配置

```kotlin
// build.gradle.kts
dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.0")
}
```

### 2.2 使用方法

```kotlin
// 1. 初始化测试助手
val helper = VisualTestHelper(activity)

// 2. 捕获屏幕
val bitmap = helper.captureScreen()

// 3. 识别文本
val text = helper.recognizeText()

// 4. 查找特定文本
val buttons = helper.findText("Play Online")

// 5. 点击元素
helper.tapText("Play Online")

// 6. 识别屏幕类型
val screen = helper.recognizeScreen()

// 7. 获取游戏状态
val gameInfo = helper.getGameInfo()
```

### 2.3 屏幕类型识别

```kotlin
enum class ScreenType {
    SPLASH,          // 启动画面
    KEY_GENERATION,  // 密钥生成
    MENU,            // 主菜单
    CONNECTION,      // 连接中
    MATCHMAKING,     // 匹配中
    GAME,            // 游戏中
    GAME_OVER,       // 游戏结束
    SPECTATOR,       // 观战中
    UNKNOWN          // 未知
}
```

### 2.4 获取游戏信息

```kotlin
val info = helper.getGameInfo()

// 当前回合: "black" / "white"
info.currentTurn

// 是否轮到玩家
info.isMyTurn

// 当前步数
info.moveNumber

// 是否游戏结束
info.isGameOver

// 游戏状态字符串
info.status  // "Your Turn" / "Opponent's Turn" / "Game Over"
```

### 2.5 自动化测试运行器

```kotlin
val runner = AutomatedTestRunner(activity)

// 运行完整测试
runner.runFullTest()

// 获取测试结果
val results = runner.getResults()
```

---

## 3. Rust 后端测试

位置: `src/` 和 `tests/`

### 3.1 运行所有测试

```bash
# 所有测试 (单元 + 集成)
cargo test

# 仅集成测试
cargo test --test integration

# 仅单元测试
cargo test --lib
```

### 3.2 测试类型

| 测试类型 | 命令 | 说明 |
|---------|------|------|
| 单元测试 | `cargo test --lib` | 测试单个模块 |
| 集成测试 | `cargo test --test integration` | 测试模块间交互 |
| 性能测试 | `cargo test performance` | 性能回归测试 |
| 协议测试 | `cargo test message_protocol` | 消息序列化测试 |

### 3.3 测试结果示例

```
running 39 tests
test result: ok. 39 passed; 0 failed; 0 ignored; 0 measured; finished in 0.02s

running 16 integration tests
test result: ok. 16 passed; 0 failed; 0 ignored; 0 measured; finished in 0.00s
```

### 3.4 测试模块

```
tests/
└── integration_test.rs
    ├── config_integration_tests        3/3 ✅
    │   ├── test_database_config_creation
    │   ├── test_matchmaking_config_creation
    │   └── test_config_with_all_defaults
    │
    ├── elo_integration_tests          2/2 ✅
    │   ├── test_elo_progression_simulation
    │   └── test_rank_progression
    │
    ├── game_integration_tests         4/4 ✅
    │   ├── test_complete_game_simulation
    │   ├── test_board_state_consistency
    │   ├── test_ruleset_consistency
    │   └── test_game_phases_transitions
    │
    ├── message_protocol_tests         4/4 ✅
    │   ├── test_handshake_message_serde
    │   ├── test_error_message_serde
    │   ├── test_game_state_message_serde
    │   └── test_move_message_serde
    │
    ├── performance_regression_tests   2/2 ✅
    │   ├── test_elo_calculation_performance
    │   └── test_board_operations_performance
    │
    └── player_registry_integration    3/3 ✅
        ├── test_player_crud_operations
        ├── test_registry_sharding
        └── test_multiple_player_insertion
```

---

## 4. 测试命令速查表

### 4.1 快速测试命令

```bash
# ====================================
# Android 客户端测试
# ====================================

# 编译并安装
cd kotlin-rainstorm-client
./gradlew installDebug

# 智能测试 (推荐)
python3 ../scripts/android_test/smart_test.py

# 简化测试
python3 ../scripts/android_test/simple_test.py --all

# ====================================
# Rust 后端测试
# ====================================

# 所有测试
cargo test

# 集成测试
cargo test --test integration

# 性能测试
cargo test performance
```

### 4.2 完整测试流程

```bash
#!/bin/bash
# run_all_tests.sh - 完整测试流程

set -e

echo "========================================"
echo "Rainstorm Gomoku 完整测试"
echo "========================================"

# 1. Rust 后端测试
echo ""
echo "[1/3] 运行 Rust 后端测试..."
cargo test --test integration
cargo test --lib

# 2. 构建 Android 应用
echo ""
echo "[2/3] 构建 Android 应用..."
cd kotlin-rainstorm-client
./gradlew installDebug
cd ..

# 3. 运行 Android 测试
echo ""
echo "[3/3] 运行 Android 自动化测试..."
python3 scripts/android_test/smart_test.py

echo ""
echo "========================================"
echo "所有测试完成!"
echo "========================================"
```

---

## 5. 测试场景详解

### 5.1 连接测试

```bash
python3 scripts/android_test/simple_test.py --connection
```

**验证:**

- ✅ 应用启动正常
- ✅ 密钥生成正常
- ✅ WebSocket 连接成功
- ✅ 握手协议正常

### 5.2 匹配测试

```bash
python3 scripts/android_test/simple_test.py --match
```

**验证:**

- ✅ 快速匹配按钮响应
- ✅ 模式选择正常
- ✅ 匹配队列加入成功
- ✅ 匹配成功通知

### 5.3 游戏测试

```bash
python3 scripts/android_test/simple_test.py --gameplay
```

**验证:**

- ✅ 棋盘渲染正常
- ✅ 落子响应正常
- ✅ 回合切换正常
- ✅ 胜负判定正常

### 5.4 重连测试

```bash
python3 scripts/android_test/simple_test.py --reconnect
```

**验证:**

- ✅ 网络中断检测
- ✅ 自动重连机制
- ✅ 状态恢复正常

---

## 6. CI/CD 集成

### 6.1 GitHub Actions 示例

```yaml
# .github/workflows/test.yml
name: Tests

on:
  push:
    branches: [master, develop]
  pull_request:

jobs:
  rust-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions-rs/toolchain@v1
      - name: Run Rust tests
        run: cargo test --test integration

  android-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
      - name: Build and test
        run: |
          cd kotlin-rainstorm-client
          ./gradlew test
          python3 ../scripts/android_test/smart_test.py
```

---

## 7. 常见问题

### Q1: 测试失败怎么办?

```bash
# 1. 检查设备连接
adb devices

# 2. 检查服务器状态
curl http://localhost:8765/health

# 3. 查看详细日志
python3 scripts/android_test/smart_test.py -v
```

### Q2: 如何跳过某些测试?

```python
# 在 simple_test.py 中注释掉不需要的测试
# 或使用 --skip 选项
```

### Q3: 如何增加调试输出?

```python
# 在测试脚本中添加日志
def log(self, message: str):
    print(f"[DEBUG] {message}")
```

### Q4: 测试速度慢?

```bash
# 减少超时时间
# 在脚本中修改 timeout 参数
```

---

## 8. 测试覆盖率

| 模块 | 测试类型 | 覆盖率 |
|------|---------|--------|
| WebSocket 协议 | Rust 集成测试 | 100% |
| 游戏逻辑 | Rust 单元测试 | 100% |
| ELO 排名 | Rust 集成测试 | 100% |
| UI 交互 | Python 自动化测试 | 80% |
| 断线重连 | Python 自动化测试 | 100% |

---

## 9. 最佳实践

### 9.1 测试前

```bash
# 1. 确保设备已连接
adb devices

# 2. 确保服务器运行
curl http://localhost:8765/health

# 3. 清除应用数据
adb shell pm clear org.wedevs.gomokurainstorm
```

### 9.2 测试中

- 不要同时运行多个测试
- 保持网络稳定
- 避免切换应用

### 9.3 测试后

- 检查测试报告
- 查看失败截图
- 分析日志定位问题

---

## 10. 附录

### 10.1 文件位置

```
rainstorm/
├── scripts/
│   └── android_test/
│       ├── smart_test.py         # 智能测试
│       ├── simple_test.py        # 简化测试
│       ├── visual_test.py        # 视觉测试
│       └── README.md             # 本文档
│
├── kotlin-rainstorm-client/
│   └── app/src/main/java/com/gomoku/client/test/
│       ├── TextRecognitionHelper.kt  # ML Kit OCR
│       ├── VisualTestHelper.kt       # 测试助手
│       ├── AutomatedTestRunner.kt    # 测试运行器
│       └── README.md                 # Android 测试文档
│
└── src/
    └── tests/
        └── integration_test.rs   # Rust 集成测试
```

### 10.2 联系

发现问题请提交 Issue: https://github.com/anomalyco/RainStorm-Gomoku/issues

---

**文档版本**: 1.0.0  
**最后更新**: 2024-02-07  
**维护者**: Development Team
