# Android Visual Test Module

## 概述

基于 ML Kit OCR 的 Android 自动化测试模块，用于识别界面元素和执行测试操作。

## 依赖

```kotlin
// build.gradle.kts
dependencies {
    implementation("com.google.mlkit:text-recognition:16.0.0")
}
```

## 文件结构

```
app/src/main/java/com/gomoku/client/test/
├── TextRecognitionHelper.kt    # ML Kit 文本识别
├── ScreenshotHelper.kt        # 截图工具
├── VisualTestHelper.kt        # 视觉测试助手
├── AutomatedTestRunner.kt      # 自动化测试运行器
├── VisualTestActivity.kt      # 测试Activity
└── package.kt                  # 包导出
```

## 使用方法

### 1. 初始化测试助手

```kotlin
val helper = VisualTestHelper(activity)
```

### 2. 捕获屏幕

```kotlin
val bitmap = helper.captureScreen()
```

### 3. 识别文本

```kotlin
// 识别所有文本
val textElements = helper.recognizeText()

// 查找特定文本
val buttons = helper.findText("Play Online")

// 查找最近的文本
val element = helper.findNearestText("Start", nearPoint = Pair(540, 960))
```

### 4. 点击操作

```kotlin
// 点击文本元素
helper.tapText("Play Online")

// 点击指定坐标
helper.tapAt(x, y)

// 点击棋盘位置
helper.tapOnBoard(row = 7, col = 7)
```

### 5. 屏幕识别

```kotlin
// 识别当前屏幕类型
val screenType = helper.recognizeScreen()
// ScreenType.SPLASH, MENU, GAME, etc.

// 等待特定屏幕
val success = helper.waitForScreen(ScreenType.GAME, timeoutSeconds = 30)
```

### 6. 获取游戏信息

```kotlin
val gameInfo = helper.getGameInfo()
println("当前回合: ${gameInfo.currentTurn}")
println("我的回合: ${gameInfo.isMyTurn}")
println("步数: ${gameInfo.moveNumber}")
println("游戏结束: ${gameInfo.isGameOver}")
```

## 自动化测试

```kotlin
val runner = AutomatedTestRunner(activity)
runner.runFullTest()
```

## 测试场景

| 场景 | 方法 | 说明 |
|------|------|------|
| 密钥生成 | testKeyGeneration() | 测试密钥生成流程 |
| 连接服务器 | testConnection() | 测试WebSocket连接 |
| 快速匹配 | testMatchmaking() | 测试匹配系统 |
| 游戏进行 | testGameplay() | 测试落子和回合 |
| 锁屏测试 | testScreenLock() | 测试锁屏重连 |
| 网络中断 | testNetworkInterrupt() | 测试网络重连 |
| 观战模式 | testSpectatorMode() | 测试观战功能 |

## 屏幕类型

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

## 示例代码

```kotlin
class MyTestActivity : AppCompatActivity() {
    private lateinit var helper: VisualTestHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        helper = VisualTestHelper(this)
    }

    fun runTest() {
        CoroutineScope(Dispatchers.Main).launch {
            // 1. 捕获屏幕
            val screen = helper.captureScreen()

            // 2. 识别文本
            val text = helper.recognizeText()
            println("识别到 ${text.size} 个文本元素")

            // 3. 点击按钮
            helper.tapText("Play Online")

            // 4. 等待游戏
            helper.waitForScreen(ScreenType.GAME, timeoutSeconds = 30)

            // 5. 获取游戏状态
            val gameInfo = helper.getGameInfo()
            println("游戏状态: ${gameInfo.status}")

            // 6. 清理
            helper.close()
        }
    }
}
```

## 注意事项

1. **权限**: 不需要额外权限，ML Kit 自动下载模型
2. **性能**: 首次使用会下载模型(约几MB)
3. **语言**: 默认支持英文，其他语言需额外配置
4. **协程**: 所有识别方法都是 suspend 函数

## 常见问题

Q: 文本识别失败?
A: 确保光线充足、文字清晰

Q: 点击位置不准?
A: 检查屏幕分辨率设置

Q: 首次运行很慢?
A: ML Kit 首次会下载语言模型

## 输出示例

```
识别到 15 个文本元素
当前回合: black
我的回合: true
步数: 3
游戏状态: Your Turn
```
