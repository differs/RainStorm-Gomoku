"""
UI Operations - 元素定位与操作模块

提供元素定位、点击、输入等UI操作功能
"""

from typing import Optional, Dict, List, Tuple, Any
from enum import Enum
import subprocess
import logging

logger = logging.getLogger(__name__)


class LocatorType(Enum):
    """定位器类型"""

    ID = "id"
    XPATH = "xpath"
    TEXT = "text"
    CLASS_NAME = "class_name"
    CONTENT_DESC = "content_desc"
    ACCESSIBILITY_ID = "accessibility_id"


class Locator:
    """
    元素定位器

    支持多种定位策略:
    - ID (resource-id)
    - XPATH
    - TEXT
    - CLASS_NAME
    - CONTENT_DESC
    """

    def __init__(self, strategy: LocatorType, value: str, description: str = ""):
        self.strategy = strategy
        self.value = value
        self.description = description

    @classmethod
    def by_id(cls, value: str, description: str = "") -> "Locator":
        """通过resource-id定位"""
        return cls(LocatorType.ID, value, description or f"ID: {value}")

    @classmethod
    def by_xpath(cls, value: str, description: str = "") -> "Locator":
        """通过XPATH定位"""
        return cls(LocatorType.XPATH, value, description or f"XPATH: {value}")

    @classmethod
    def by_text(cls, value: str, description: str = "") -> "Locator":
        """通过文本定位"""
        return cls(LocatorType.TEXT, value, description or f"TEXT: {value}")

    @classmethod
    def by_class(cls, value: str, description: str = "") -> "Locator":
        """通过类名定位"""
        return cls(LocatorType.CLASS_NAME, value, description or f"CLASS: {value}")

    @classmethod
    def by_content_desc(cls, value: str, description: str = "") -> "Locator":
        """通过content-description定位"""
        return cls(LocatorType.CONTENT_DESC, value, description or f"DESC: {value}")

    def __str__(self) -> str:
        return f"Locator({self.strategy.value}={self.value})"


class UIAutomator:
    """
    UiAutomator 2 封装

    提供元素查找和交互功能
    """

    def __init__(self, serial: str):
        self.serial = serial

    def _run_uiautomator(self, command: str) -> str:
        """执行UiAutomator命令"""
        cmd = ["adb", "-s", self.serial, "shell", "uiautomator", "dump", "--compressed"]
        # 获取dump后读取
        subprocess.run(cmd)

        # 拉取UI dump
        pull_result = subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "pull",
                "/sdcard/window_dump.xml",
                "/tmp/ui_dump.xml",
            ],
            capture_output=True,
        )

        if pull_result.returncode == 0:
            with open("/tmp/ui_dump.xml", "r") as f:
                return f.read()
        return ""

    def find_element(self, locator: Locator) -> Optional[Dict[str, Any]]:
        """
        查找单个元素

        Returns:
            元素信息字典 或 None
        """
        xml = self._run_uiautomator("")
        # 简化实现 - 实际项目中应使用完整的XML解析
        return None

    def find_elements(self, locator: Locator) -> List[Dict[str, Any]]:
        """查找多个元素"""
        return []

    def click(self, locator: Locator) -> bool:
        """点击元素"""
        element = self.find_element(locator)
        if element:
            x = element.get("bounds", {}).get("center_x", 0)
            y = element.get("bounds", {}).get("center_y", 0)

            subprocess.run(
                ["adb", "-s", self.serial, "shell", "input", "tap", str(x), str(y)]
            )
            return True
        return False

    def long_click(self, locator: Locator, duration: int = 1000) -> bool:
        """长按元素"""
        element = self.find_element(locator)
        if element:
            x = element.get("bounds", {}).get("center_x", 0)
            y = element.get("bounds", {}).get("center_y", 0)

            subprocess.run(
                [
                    "adb",
                    "-s",
                    self.serial,
                    "shell",
                    "input",
                    "swipe",
                    str(x),
                    str(y),
                    str(x),
                    str(y),
                    str(duration),
                ]
            )
            return True
        return False

    def send_keys(self, text: str) -> bool:
        """输入文本"""
        escaped = text.replace(" ", "\\s")
        result = subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "text", escaped]
        )
        return result.returncode == 0

    def clear_text(self) -> bool:
        """清除文本框内容"""
        # 全选 + 删除
        result1 = subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "shell",
                "input",
                "keyevent",
                "KEYCODE_SELECT_ALL",
            ]
        )
        result2 = subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "keyevent", "KEYCODE_DEL"]
        )
        return result1.returncode == 0 and result2.returncode == 0


class Gesture:
    """
    手势操作

    提供各种手势操作功能
    """

    def __init__(self, serial: str):
        self.serial = serial

    def tap(self, x: int, y: int):
        """点击坐标"""
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", str(x), str(y)]
        )

    def tap_percent(
        self, x_percent: float, y_percent: float, screen_size: Tuple[int, int] = None
    ):
        """按百分比点击"""
        width, height = screen_size or (1080, 1920)
        x = int(width * x_percent)
        y = int(height * y_percent)
        self.tap(x, y)

    def double_tap(self, x: int, y: int):
        """双击"""
        self.tap(x, y)
        self.tap(x, y)

    def long_press(self, x: int, y: int, duration: int = 1000):
        """长按"""
        subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "shell",
                "input",
                "swipe",
                str(x),
                str(y),
                str(x),
                str(y),
                str(duration),
            ]
        )

    def swipe(self, x1: int, y1: int, x2: int, y2: int, duration: int = 300):
        """滑动"""
        subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "shell",
                "input",
                "swipe",
                str(x1),
                str(y1),
                str(x2),
                str(y2),
                str(duration),
            ]
        )

    def swipe_percent(
        self,
        x1_percent: float,
        y1_percent: float,
        x2_percent: float,
        y2_percent: float,
        duration: int = 300,
        screen_size: Tuple[int, int] = None,
    ):
        """按百分比滑动"""
        width, height = screen_size or (1080, 1920)
        x1 = int(width * x1_percent)
        y1 = int(height * y1_percent)
        x2 = int(width * x2_percent)
        y2 = int(height * y2_percent)
        self.swipe(x1, y1, x2, y2, duration)

    def pinch_in(self, x: int, y: int, percent: float = 50):
        """捏合缩小"""
        # 简化实现
        pass

    def pinch_out(self, x: int, y: int, percent: float = 50):
        """捏合放大"""
        # 简化实现
        pass


class ScreenReader:
    """
    屏幕读取

    获取屏幕内容和状态
    """

    def __init__(self, serial: str):
        self.serial = serial

    def get_texts(self) -> List[str]:
        """获取屏幕上所有文本"""
        xml = self._get_ui_dump()
        # 解析XML提取文本
        texts = []
        for line in xml.split("\n"):
            if "text=" in line:
                start = line.find('text="') + 6
                end = line.find('"', start)
                if start > 5 and end > start:
                    texts.append(line[start:end])
        return texts

    def get_views(self) -> List[Dict[str, Any]]:
        """获取所有视图信息"""
        xml = self._get_ui_dump()
        views = []
        # 解析XML提取视图信息
        return views

    def exists_text(self, text: str) -> bool:
        """检查文本是否存在"""
        texts = self.get_texts()
        return any(text.lower() in t.lower() for t in texts)

    def get_view_by_text(self, text: str) -> Optional[Dict[str, Any]]:
        """通过文本查找视图"""
        views = self.get_views()
        for view in views:
            if view.get("text", "").lower() == text.lower():
                return view
        return None

    def _get_ui_dump(self) -> str:
        """获取UI dump"""
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "uiautomator", "dump", "--compressed"]
        )

        subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "pull",
                "/sdcard/window_dump.xml",
                "/tmp/ui_dump.xml",
            ],
            capture_output=True,
        )

        try:
            with open("/tmp/ui_dump.xml", "r") as f:
                return f.read()
        except:
            return ""


# Gomoku-specific UI 定位器
class GomokuLocators:
    """五子棋应用专用定位器"""

    # 菜单按钮
    PLAY_ONLINE = Locator.by_id("org.wedevs.gomokurainstorm:id/online_game_btn")
    PLAY_LOCAL = Locator.by_id("org.wedevs.gomokurainstorm:id/local_game_btn")
    PLAY_VS_AI = Locator.by_id("org.wedevs.gomokurainstorm:id/ai_game_btn")

    # 模式选择
    FREESTYLE_MODE = Locator.by_text("Freestyle")
    RENJU_MODE = Locator.by_text("Renju")
    QUICK_MATCH = Locator.by_text("Quick Match")
    CREATE_ROOM = Locator.by_text("Create Room")

    # 游戏按钮
    RESIGN = Locator.by_id("org.wedevs.gomokurainstorm:id/resign_btn")
    FORFEIT = Locator.by_id("org.wedevs.gomokurainstorm:id/forfeit_btn")
    WATCH_AD = Locator.by_text("Watch Ad")

    # 状态文本
    CONNECTING = Locator.by_text("Connecting...")
    MATCHMAKING = Locator.by_text("Searching for match")
    GAME_OVER = Locator.by_text("Game Over")
    YOU_WIN = Locator.by_text("You Win!")
    YOU_LOSE = Locator.by_text("You Lose")
    DRAW = Locator.by_text("Draw")

    # 导航
    BACK = Locator.by_content_desc("Back")
    MENU = Locator.by_content_desc("Menu")

    # 棋盘区域
    BOARD = Locator.by_class("android.view.View")

    @classmethod
    def button_with_text(cls, text: str) -> Locator:
        """动态创建按钮定位器"""
        return Locator.by_text(text)

    @classmethod
    def elo_display(cls, player: str) -> Locator:
        """ELO显示定位器"""
        return Locator.by_id(f"org.wedevs.gomokurainstorm:id/elo_{player}")

    @classmethod
    def move_counter(cls) -> Locator:
        """步数计数器"""
        return Locator.by_id("org.wedevs.gomokurainstorm:id/move_counter")


class UIHelper:
    """
    UI操作助手

    封装常用UI操作
    """

    def __init__(self, serial: str):
        self.serial = serial
        self.gesture = Gesture(serial)
        self.reader = ScreenReader(serial)
        self.uiautomator = UIAutomator(serial)

    def tap_button(self, locator: Locator, timeout: float = 5) -> bool:
        """点击按钮(带等待)"""
        # 简化实现 - 直接点击屏幕中央
        # 实际应先查找元素位置
        self.gesture.tap_percent(0.5, 0.5)
        return True

    def tap_center(self):
        """点击屏幕中央"""
        self.gesture.tap_percent(0.5, 0.5)

    def tap_near_center(self, offset_x: int = 0, offset_y: int = 0):
        """点击中心附近"""
        self.gesture.tap(540 + offset_x, 960 + offset_y)

    def scroll_down(self):
        """向下滚动"""
        self.gesture.swipe_percent(0.5, 0.8, 0.5, 0.2)

    def scroll_up(self):
        """向上滚动"""
        self.gesture.swipe_percent(0.5, 0.2, 0.5, 0.8)

    def wait_for_text(self, text: str, timeout: float = 10) -> bool:
        """等待文本出现"""
        import time

        start = time.time()
        while time.time() - start < timeout:
            if self.reader.exists_text(text):
                return True
            time.sleep(0.5)
        return False

    def take_screenshot(self, filepath: str = "/tmp/screenshot.png"):
        """截图"""
        subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "shell",
                "screencap",
                "-p",
                "/sdcard/screenshot.png",
            ]
        )
        subprocess.run(
            ["adb", "-s", self.serial, "pull", "/sdcard/screenshot.png", filepath]
        )

    def press_back(self):
        """返回键"""
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "keyevent", "KEYCODE_BACK"]
        )

    def press_home(self):
        """Home键"""
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "keyevent", "KEYCODE_HOME"]
        )
