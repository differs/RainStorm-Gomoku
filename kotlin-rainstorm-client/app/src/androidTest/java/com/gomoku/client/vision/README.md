# 棋盘视觉测试框架

## 概述

本框架使用 **OpenCV** + **AI (YOLOv8)** 进行五子棋游戏的自动化视觉测试。

## 架构

```
┌─────────────────────────────────────────────────────────────────┐
│                      测试流程                                    │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│   1. Android 端测试 (Instrumented Test)                         │
│      ┌──────────────┐                                           │
│      │ Kaspresso   │ 截图                                      │
│      └──────┬───────┘                                          │
│             ↓                                                   │
│      ┌──────────────┐                                           │
│      │ OpenCV      │ 实时图像分析                               │
│      │ (Android)   │ - 棋子检测                                 │
│      │             │ - 数量统计                                 │
│      └──────┬───────┘                                          │
│             ↓                                                   │
│      ┌──────────────┐                                           │
│      │ 结果验证     │ 断言                                       │
│      └──────────────┘                                           │
│                                                                 │
├─────────────────────────────────────────────────────────────────┤
│                                                                 │
│   2. Python 端分析 (高级)                                       │
│      ┌──────────────┐                                           │
│      │ 截图导出     │                                            │
│      └──────┬───────┘                                          │
│             ↓                                                   │
│      ┌──────────────┐                                           │
│      │ YOLOv8       │ 深度学习检测                              │
│      │ + OpenCV     │ - 高准确率                                 │
│      │             │ - 自动标注                                 │
│      └──────────────┘                                           │
│                                                                 │
└─────────────────────────────────────────────────────────────────┘
```

## 文件结构

```
app/src/androidTest/
├── java/com/gomoku/client/
│   ├── vision/
│   │   ├── GameBoardAnalyzer.kt      # OpenCV 棋盘分析器
│   │   ├── GameVerificationTest.kt   # 基础验证测试
│   │   ├── GameVisionIntegrationTest.kt # 集成测试
│   │   └── README.md                 # 本文档
│   └── ui/
│       └── SimpleComposeTest.kt     # UI 测试
└── python/
    ├── yolo_analyzer.py              # YOLOv8 分析脚本
    ├── requirements.txt              # Python 依赖
    └── run_analysis.sh               # 运行脚本
```

## 使用方法

### 方法 1: Android 端测试

```bash
# 运行棋盘视觉测试
./gradlew connectedAndroidTest -PtestClass=GameVerificationTest

# 运行集成测试
./gradlew connectedAndroidTest -PtestClass=GameVisionIntegrationTest
```

### 方法 2: Python 端分析 (需要安装依赖)

```bash
# 安装依赖
pip install -r app/src/androidTest/python/requirements.txt

# 运行分析
python app/src/androidTest/python/yolo_analyzer.py screenshot.png

# 带 YOLOv8 模型
python yolo_analyzer.py screenshot.png -m best.pt -v

# 验证预期结果
python yolo_analyzer.py screenshot.png -eb 10 -ew 8
```

## 测试场景

| 场景 | 测试方法 | 说明 |
|------|---------|------|
| 游戏开始 | `testGameStart_EmptyBoard` | 验证空棋盘 |
| 第一步棋 | `testFirstMove` | 验证第一步落子 |
| 多回合 | `testMultipleMoves` | 验证多个回合 |
| 胜负判定 | `testWinCondition` | 验证连五子 |
| 边界情况 | `testEdgeCases` | 异常情况处理 |
| 颜色判断 | `testStoneColorDetection` | 棋子颜色识别 |

## API 参考

### GameBoardAnalyzer

```kotlin
val analyzer = GameBoardAnalyzer()

// 分析棋盘截图
val result = analyzer.analyzeBoard(bitmap)

// 结果
result.success           // 是否成功
result.blackStoneCount   // 黑子数量
result.whiteStoneCount   // 白子数量
result.totalStones       // 总棋子数
result.getCurrentTurn()  // 当前回合
result.confidence        // 置信度
result.isReasonable()    // 是否合理
```

### 命令行工具

```bash
# 基本分析
./run_analysis.sh screenshot.png

# 详细模式
./run_analysis.sh screenshot.png -v

# 带预期值验证
./run_analysis.sh screenshot.png -eb 10 -ew 8

# 使用 YOLOv8 模型
./run_analysis.sh screenshot.png -m best.pt
```

## 性能对比

| 方案 | 准确率 | 速度 | 资源 | 离线 |
|------|--------|------|------|------|
| OpenCV | 85-95% | <10ms | ~50MB | ✅ |
| YOLOv8 | 90-98% | ~50ms | ~500MB | ✅ |

## YOLOv8 模型训练 (可选)

### 1. 收集数据

```bash
# 截图保存到 dataset/images/
adb shell screencap -p /sdcard/screen.png
adb pull /sdcard/screen.png dataset/images/
```

### 2. 标注数据

使用 [LabelImg](https://github.com/tzutalin/labelImg) 进行标注：

```bash
labelImg dataset/images/
```

### 3. 训练模型

```python
from ultralytics import YOLO

model = YOLO('yolov8n.pt')
model.train(
    data='dataset/data.yaml',
    epochs=100,
    imgsz=640,
    batch=16
)
```

### 4. 导出模型

```python
model.export(format='torchscript')  # 或 'tflite'
```

## 常见问题

### Q: OpenCV 初始化失败?
A: 确保在 build.gradle.kts 中添加了 OpenCV 依赖

### Q: 棋子检测不准确?
A: 尝试：1) 提高截图质量 2) 调整棋子大小参数 3) 使用 YOLOv8

### Q: 如何调试?
A: 设置 `saveDebug=true` 保存调试图像

## 下一步

- [ ] 集成到 CI/CD
- [ ] 添加实时视频流分析
- [ ] 训练自定义 YOLOv8 模型
- [ ] 添加手势识别
