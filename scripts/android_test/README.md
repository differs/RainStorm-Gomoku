# Android Test Framework

Android模拟器自动化测试框架

## 目录结构

```
android_test/
├── __init__.py          # 核心模块 (DeviceManager, AppManager, Logcat, Screen, Wait)
├── ui/                  # UI操作模块
│   └── __init__.py      # Locator, Gesture, ScreenReader, UIHelper
├── game/                # 游戏操作模块
│   └── __init__.py      # BoardHelper, Matchmaker, SpectatorHelper
├── tests/               # 测试用例模块
│   └── __init__.py      # TestCase, TestSuite, 具体测试类
├── test_runner.py       # 主测试运行器
└── simple_test.py       # 简化测试脚本
```

## 核心模块 (core)

### DeviceManager - 设备管理
```python
from android_test import DeviceManager

# 获取设备列表
devices = DeviceManager().get_devices()

# 获取第一个可用设备
device = DeviceManager().get_first_available()
serial = device.serial
```

### AppManager - 应用管理
```python
from android_test import AppManager

app = AppManager(device_manager, "org.wedevs.gomokurainstorm")

app.start()        # 启动应用
app.force_stop()   # 强制停止
app.clear_data()   # 清除数据
app.is_running()   # 检查是否运行
```

### Logcat - 日志管理
```python
from android_test import Logcat

logcat = Logcat(device_manager, package)

logcat.start()                    # 开始日志采集
logs = logcat.get_output()        # 获取日志
errors = logcat.find_error()      # 查找错误
logcat.stop()                     # 停止采集
```

### Screen - 屏幕操作
```python
from android_test import Screen

screen = Screen(device_manager)

width, height = screen.get_size()  # 获取屏幕尺寸
screen.tap(x, y)                    # 点击坐标
screen.swipe(x1, y1, x2, y2)        # 滑动
screen.screenshot("file.png")       # 截图
```

### Wait - 等待条件
```python
from android_test import Wait

wait = Wait(device_manager)

wait.for_network(host="10.0.2.2", port=8765)  # 等待网络
wait.for_condition(condition, timeout=10)     # 等待条件
```

## UI模块 (ui)

### Locator - 元素定位
```python
from android_test.ui import Locator, GomokuLocators

# 使用预定义定位器
button = GomokuLocators.PLAY_ONLINE
button = GomokuLocators.QUICK_MATCH

# 自定义定位
locator = Locator.by_id("my_button")
locator = Locator.by_text("Play")
locator = Locator.by_xpath("//button")
```

### UIHelper - UI操作
```python
from android_test.ui import UIHelper

ui = UIHelper(serial)

ui.tap_button(locator)        # 点击按钮
ui.tap_center()              # 点击中心
ui.scroll_down()             # 向下滚动
ui.wait_for_text("Play", 10) # 等待文本
ui.take_screenshot()          # 截图
```

### Gesture - 手势操作
```python
from android_test.ui import Gesture

gesture = Gesture(serial)

gesture.tap(x, y)                    # 点击
gesture.tap_percent(0.5, 0.5)        # 百分比点击
gesture.double_tap(x, y)            # 双击
gesture.long_press(x, y, 1000)      # 长按
gesture.swipe(x1, y1, x2, y2)       # 滑动
```

## 游戏模块 (game)

### BoardHelper - 棋盘操作
```python
from android_test.game import BoardHelper

board = BoardHelper(serial, screen_size)

# 坐标转换
screen_x, screen_y = board.point_to_coords(Point(7, 7))
point = board.coords_to_point(x, y)

# 落子
board.tap(Point(7, 7))           # 点击位置
board.tap_random(board_state)    # 随机落子
```

### Matchmaker - 匹配系统
```python
from android_test.game import Matchmaker, GameVariant

matcher = Matchmaker(serial)

matcher.start_quick_match(GameVariant.FREESTYLE)  # 开始匹配
matcher.cancel_match()                             # 取消匹配
matcher.wait_for_match(timeout=60)                 # 等待匹配
```

### SpectatorHelper - 观战模式
```python
from android_test.game import SpectatorHelper

spectator = SpectatorHelper(serial)

spectator.enter_spectator_mode()  # 进入观战
spectator.select_room("room_id")  # 选择房间
spectator.exit_spectator()        # 退出观战
logs = spectator.watch_game(30)   # 观战30秒
```

## 测试用例 (tests)

### 运行测试
```python
from android_test.tests import TestSuite, TestQuickMatch
from android_test import create_test_environment

# 创建测试环境
env = create_test_environment()

# 创建测试套件
suite = TestSuite("My Tests")

# 添加测试
suite.add_test(TestQuickMatch(env))
suite.add_test(TestGameplay(env))

# 运行测试
results = suite.run_all()

# 获取摘要
summary = suite.get_summary()
print(f"Passed: {summary['passed']}/{summary['total']}")
```

### 预定义测试类

| 测试类 | 描述 |
|--------|------|
| `TestKeyGeneration` | 密钥生成测试 |
| `TestConnection` | 连接测试 |
| `TestQuickMatch` | 快速匹配测试 |
| `TestGameplay` | 游戏进行测试 |
| `TestSpectatorMode` | 观战模式测试 |
| `TestAdBonus` | 广告奖励测试 |
| `TestReconnect` | 断线重连测试 |

## 运行测试

### 简单测试
```bash
# 运行单个测试
python3 android_test/simple_test.py --connection
python3 android_test/simple_test.py --match
python3 android_test/simple_test.py --gameplay

# 运行所有测试
python3 android_test/simple_test.py --all
```

### 主测试运行器
```bash
# 运行所有测试
python3 android_test/test_runner.py --all

# 运行特定测试
python3 android_test/test_runner.py --quick-match
python3 android_test/test_runner.py --gameplay
python3 android_test/test_runner.py --spectator
python3 android_test/test_runner.py --reconnect

# 组合运行
python3 android_test/test_runner.py --connection --gameplay
```

## 输出

### 测试报告
测试完成后会生成HTML格式的测试报告:
- 路径: `/tmp/gomoku_test_report_*.html`
- 包含: 测试摘要、详细结果、截图链接

### 日志
- 应用日志: `/tmp/gomoku_test_log_*.txt`
- 截图: `/tmp/gomoku_tests_*/screenshot_*.png`

## 扩展测试

### 创建自定义测试
```python
from android_test.tests import GomokuTestCase

class MyCustomTest(GomokuTestCase):
    def __init__(self, env):
        super().__init__("My Custom Test", env)
    
    def setup(self) -> bool:
        # 测试前准备
        return True
    
    def execute(self) -> bool:
        # 执行测试
        self.log("Running my test...")
        return True
    
    def teardown(self) -> bool:
        # 测试后清理
        return True
```

## 最佳实践

1. **使用模拟器**: 推荐使用Android Studio模拟器
2. **清理环境**: 每次测试前清除应用数据
3. **等待时间**: 给应用足够的启动和响应时间
4. **日志分析**: 及时检查日志发现错误
5. **截图记录**: 记录关键步骤的截图
