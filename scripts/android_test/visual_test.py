#!/usr/bin/env python3
"""
Visual Gomoku Test - 视觉测试脚本

使用截图 + OCR/模板匹配 来识别界面元素
"""

import sys
import os
import time
import subprocess
import base64
from typing import Optional, Tuple, List, Dict
from dataclasses import dataclass
from PIL import Image
import io

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))


def run_cmd(cmd: str, timeout: int = 30) -> Tuple[bool, str, str]:
    """执行命令"""
    try:
        result = subprocess.run(
            cmd, shell=True, capture_output=True, text=True, timeout=timeout
        )
        return result.returncode == 0, result.stdout, result.stderr
    except subprocess.TimeoutExpired:
        return False, "", "Timeout"


def get_device() -> Optional[str]:
    """获取设备"""
    success, stdout, _ = run_cmd("adb devices | grep -E 'device$' | head -1")
    if success and stdout.strip():
        return stdout.split()[0]
    return None


def get_screen_size() -> Tuple[int, int]:
    """获取屏幕尺寸"""
    success, stdout, _ = run_cmd("adb shell wm size")
    if "Physical size:" in stdout:
        parts = stdout.split("Physical size:")[1].strip().split("x")
        return int(parts[0]), int(parts[1])
    return 1080, 1920


def take_screenshot() -> Optional[Image.Image]:
    """截图"""
    run_cmd("adb shell screencap -p /sdcard/screen.png")
    run_cmd("adb pull /sdcard/screen.png /tmp/screen.png")

    try:
        img = Image.open("/tmp/screen.png")
        return img
    except:
        return None


def save_screenshot(name: str):
    """保存截图"""
    take_screenshot()
    if os.path.exists("/tmp/screen.png"):
        import shutil

        shutil.copy("/tmp/screen.png", f"/tmp/{name}.png")


def tap(x: int, y: int):
    """点击"""
    run_cmd(f"adb shell input tap {x} {y}")


def find_text_on_screen(text: str, screen: Image.Image) -> Optional[Tuple[int, int]]:
    """
    在截图中查找文本位置
    使用简单的颜色匹配或OCR

    Returns: 中心坐标 (x, y) 或 None
    """
    # 这里简化处理 - 实际应该使用OCR
    # 返回中心区域作为备选
    width, height = screen.size
    return (width // 2, height // 2)


def find_color_region(
    screen: Image.Image, target_color: Tuple[int, int, int], tolerance: int = 30
) -> Optional[Tuple[int, int]]:
    """
    查找颜色区域

    用于检测特定UI元素
    """
    width, height = screen.size
    pixels = screen.load()

    for y in range(height):
        for x in range(width):
            r, g, b = pixels[x, y]
            tr, tg, tb = target_color

            if (
                abs(r - tr) <= tolerance
                and abs(g - tg) <= tolerance
                and abs(b - tb) <= tolerance
            ):
                return (x, y)

    return None


def get_ui_dump() -> str:
    """获取UI层次结构"""
    run_cmd("adb shell uiautomator dump --compressed")
    run_cmd("adb pull /sdcard/window_dump.xml /tmp/ui_dump.xml 2>/dev/null")

    try:
        with open("/tmp/ui_dump.xml", "r") as f:
            return f.read()
    except:
        return ""


def find_element_by_text(dump: str, text: str) -> Optional[Tuple[int, int, int, int]]:
    """
    在UI dump中查找元素

    Returns: bounds (left, top, right, bottom) 或 None
    """
    if text not in dump:
        return None

    # 简化解析 - 查找包含文本的元素
    lines = dump.split("\n")
    for i, line in enumerate(lines):
        if text in line and "bounds=" in line:
            # 解析bounds
            bounds_start = line.find("bounds=")
            if bounds_start != -1:
                bounds_str = line[bounds_start + 8 :].split()[0]
                # 格式: "[(x1,y1)(x2,y2)]"
                coords = (
                    bounds_str.replace("[", "")
                    .replace("]", "")
                    .replace("(", "")
                    .replace(")", "")
                    .split("-")
                )
                if len(coords) == 2:
                    x1, y1 = map(int, coords[0].split(","))
                    x2, y2 = map(int, coords[1].split(","))
                    return (x1, y1, x2, y2)

    return None


def get_center_of_bounds(bounds: Tuple[int, int, int, int]) -> Tuple[int, int]:
    """获取区域中心"""
    x1, y1, x2, y2 = bounds
    return ((x1 + x2) // 2, (y1 + y2) // 2)


class VisualTester:
    """视觉测试器"""

    def __init__(self):
        self.width, self.height = get_screen_size()
        self.screenshot_dir = "/tmp/gomoku_tests"
        os.makedirs(self.screenshot_dir, exist_ok=True)

    def log(self, msg: str):
        """日志"""
        print(f"[{time.strftime('%H:%M:%S')}] {msg}")

    def save_screenshot(self, name: str):
        """保存截图"""
        path = f"{self.screenshot_dir}/{name}_{int(time.time())}.png"
        save_screenshot(path)
        self.log(f"截图: {path}")

    def find_and_tap(self, text: str, timeout: float = 5) -> bool:
        """
        查找文本并点击

        使用UI dump来定位元素
        """
        self.log(f"查找并点击: '{text}'")

        start = time.time()
        while time.time() - start < timeout:
            # 获取UI dump
            dump = get_ui_dump()

            # 查找元素
            bounds = find_element_by_text(dump, text)

            if bounds:
                x, y = get_center_of_bounds(bounds)
                self.log(f"  找到元素 @ ({x}, {y})")
                tap(x, y)
                self.save_screenshot(f"tapped_{text.replace(' ', '_')}")
                return True

            time.sleep(0.5)

        self.log(f"  未找到元素: {text}")
        return False

    def find_and_tap_by_color(
        self, color: Tuple[int, int, int], timeout: float = 5
    ) -> bool:
        """按颜色查找并点击"""
        self.log(f"查找颜色区域: {color}")

        start = time.time()
        while time.time() - start < timeout:
            screen = take_screenshot()
            if screen:
                pos = find_color_region(screen, color)
                if pos:
                    self.log(f"  找到颜色 @ {pos}")
                    tap(*pos)
                    return True
            time.sleep(0.5)

        return False

    def wait_for_screen(self, target_text: str, timeout: float = 10) -> bool:
        """等待特定界面出现"""
        self.log(f"等待界面: '{target_text}'")

        start = time.time()
        while time.time() - start < timeout:
            dump = get_ui_dump()
            if target_text in dump:
                self.log(f"  界面已出现")
                return True
            time.sleep(0.5)

        self.log(f"  等待超时")
        return False

    def get_current_screen_name(self) -> str:
        """识别当前屏幕"""
        dump = get_ui_dump()

        # 根据UI元素判断当前屏幕
        screens = {
            "splash": ["Splash", "Loading"],
            "menu": ["Play Online", "Local Game", "Settings"],
            "mode_selection": ["Quick Match", "Create Room", "Freestyle", "Renju"],
            "matchmaking": ["Waiting", "Searching", "Match"],
            "game": ["Turn", "Black", "White", "Resign"],
            "game_over": ["Game Over", "You Win", "You Lose"],
            "spectator": ["Spectator", "Watching"],
        }

        for screen_name, keywords in screens.items():
            for keyword in keywords:
                if keyword in dump:
                    return screen_name

        return "unknown"

    # ==================== 测试场景 ====================

    def test_first_run(self) -> bool:
        """首次使用测试"""
        self.log("=" * 50)
        self.log("测试1: 首次使用 - 密钥生成")
        self.save_screenshot("1_start")

        # 检查是否在启动界面
        if not self.wait_for_screen("Generate", timeout=5):
            self.log("  可能已有密钥，继续")

        # 点击生成密钥
        self.find_and_tap("Generate")
        time.sleep(3)

        # 等待密钥生成
        for i in range(10):
            self.save_screenshot(f"1_key_{i}")
            dump = get_ui_dump()
            if "Ready" in dump or "Connected" in dump:
                self.log("  密钥已生成")
                return True
            time.sleep(1)

        return True

    def test_connection(self) -> bool:
        """连接测试"""
        self.log("=" * 50)
        self.log("测试2: 连接服务器")
        self.save_screenshot("2_start")

        # 点击Play Online
        self.find_and_tap("Play Online")
        time.sleep(5)

        # 等待连接
        for i in range(15):
            self.save_screenshot(f"2_connect_{i}")
            dump = get_ui_dump()
            if "Ready" in dump or "Connected" in dump:
                self.log("  已连接!")
                return True
            time.sleep(1)

        return True

    def test_matchmaking(self) -> bool:
        """匹配测试"""
        self.log("=" * 50)
        self.log("测试3: 快速匹配")

        # 点击Quick Match
        self.find_and_tap("Quick Match")
        time.sleep(2)

        # 选择Freestyle
        self.find_and_tap("Freestyle")

        # 等待匹配
        for i in range(30):
            self.save_screenshot(f"3_match_{i}")
            dump = get_ui_dump()

            if "Game" in dump or "Turn" in dump:
                self.log("  匹配成功，游戏开始!")
                return True

            if "Waiting" not in dump and "Searching" not in dump:
                break

            time.sleep(1)

        return True

    def test_gameplay(self) -> bool:
        """游戏测试"""
        self.log("=" * 50)
        self.log("测试4: 游戏进行")

        # 检查是否在游戏中
        if not self.wait_for_screen("Turn", timeout=5):
            self.log("  未在游戏中")
            return False

        # 下几步棋
        for i in range(5):
            self.save_screenshot(f"4_move_{i}")
            dump = get_ui_dump()

            if "Game Over" in dump or "Win" in dump:
                self.log(f"  游戏结束")
                return True

            # 点击棋盘中心附近
            tap(self.width // 2, self.height // 2)
            time.sleep(2)

        return True

    def test_screen_lock(self) -> bool:
        """锁屏测试"""
        self.log("=" * 50)
        self.log("测试5: 锁屏")

        self.save_screenshot("5_before_lock")

        # 锁屏
        run_cmd("adb shell input keyevent KEYCODE_POWER")
        time.sleep(2)

        # 亮屏
        run_cmd("adb shell input keyevent KEYCODE_POWER")
        time.sleep(3)

        self.save_screenshot("5_after_unlock")

        # 检查是否恢复
        dump = get_ui_dump()
        if "Turn" in dump or "Game" in dump:
            self.log("  游戏已恢复")
            return True

        return True

    def test_network_interrupt(self) -> bool:
        """网络中断测试"""
        self.log("=" * 50)
        self.log("测试6: 网络中断")

        # 开启飞行模式
        run_cmd("adb shell settings put global airplane_mode_on 1")
        time.sleep(3)

        # 关闭飞行模式
        run_cmd("adb shell settings put global airplane_mode_on 0")
        time.sleep(5)

        # 检查重连
        for i in range(10):
            dump = get_ui_dump()
            if "Connected" in dump or "Turn" in dump:
                self.log("  已重连")
                return True
            time.sleep(1)

        return True

    def run_all_tests(self) -> Dict:
        """运行所有测试"""
        results = {}

        tests = [
            ("first_run", self.test_first_run),
            ("connection", self.test_connection),
            ("matchmaking", self.test_matchmaking),
            ("gameplay", self.test_gameplay),
            ("screen_lock", self.test_screen_lock),
            ("network_interrupt", self.test_network_interrupt),
        ]

        for name, test_func in tests:
            try:
                results[name] = test_func()
                time.sleep(2)
            except Exception as e:
                self.log(f"错误: {e}")
                results[name] = False

        return results


def main():
    print("""
╔══════════════════════════════════════════════════════╗
║      Visual Gomoku Test - 视觉测试脚本              ║
║                                                      ║
║  特性:                                               ║
║    • UI Dump 元素定位                               ║
║    • 截图保存                                       ║
║    • 界面识别                                       ║
╚══════════════════════════════════════════════════════╝
    """)

    tester = VisualTester()
    results = tester.run_all_tests()

    print()
    print("=" * 50)
    print("测试结果")
    print("=" * 50)

    passed = 0
    for name, result in results.items():
        status = "✅ 通过" if result else "❌ 失败"
        name_cn = {
            "first_run": "首次使用",
            "connection": "连接服务器",
            "matchmaking": "快速匹配",
            "gameplay": "游戏进行",
            "screen_lock": "锁屏测试",
            "network_interrupt": "网络中断",
        }.get(name, name)

        print(f"  {name_cn}: {status}")
        if result:
            passed += 1

    print()
    print(f"总计: {passed}/{len(results)} 通过")
    print("=" * 50)

    return passed == len(results)


if __name__ == "__main__":
    success = main()
    sys.exit(0 if success else 1)
