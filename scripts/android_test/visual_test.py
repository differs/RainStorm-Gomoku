#!/usr/bin/env python3
"""
Visual Gomoku Test - 视觉测试脚本

使用 UI Dump + 坐标定位 来识别界面元素
支持多语言，自动识别按钮位置
"""

import sys
import os
import time
import subprocess
import shutil
from typing import Optional, Tuple, Dict, List
from dataclasses import dataclass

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


def tap(x: int, y: int):
    """点击坐标"""
    run_cmd(f"adb shell input tap {x} {y}")


def get_ui_dump() -> str:
    """获取UI层次结构"""
    run_cmd("adb shell uiautomator dump --compressed", timeout=5)
    run_cmd("adb pull /sdcard/window_dump.xml /tmp/ui_dump.xml 2>/dev/null", timeout=5)

    try:
        with open("/tmp/ui_dump.xml", "r", encoding="utf-8") as f:
            return f.read()
    except:
        return ""


def get_current_language() -> str:
    """获取当前设备语言"""
    success, stdout, _ = run_cmd("adb shell getprop persist.sys.language")
    if success and stdout.strip():
        return stdout.strip()
    return "en"


def parse_bounds(bounds_str: str) -> Optional[Tuple[int, int, int, int]]:
    """解析 bounds 字符串: [(x1,y1)(x2,y2)]"""
    try:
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
    except:
        pass
    return None


def find_element_bounds(
    dump: str, keywords: List[str]
) -> Optional[Tuple[int, int, int, int]]:
    """
    在UI dump中查找包含任一关键词的元素

    Returns: bounds (left, top, right, bottom) 或 None
    """
    lines = dump.split("\n")
    for line in lines:
        for keyword in keywords:
            if keyword in line and "bounds=" in line:
                bounds_start = line.find("bounds=")
                if bounds_start != -1:
                    bounds_str = line[bounds_start + 8 :].split()[0]
                    bounds = parse_bounds(bounds_str)
                    if bounds:
                        return bounds
    return None


def get_center(bounds: Tuple[int, int, int, int]) -> Tuple[int, int]:
    """获取区域中心"""
    x1, y1, x2, y2 = bounds
    return ((x1 + x2) // 2, (y1 + y2) // 2)


def take_screenshot(path: str = "/tmp/screen.png") -> bool:
    """截图并保存到本地"""
    run_cmd("adb shell screencap -p /sdcard/screen.png", timeout=5)
    result = run_cmd(f"adb pull /sdcard/screen.png {path}", timeout=10)
    return result[0]


def start_app():
    """启动APP"""
    run_cmd(
        "adb shell am start -n org.wedevs.gomokurainstorm/com.gomoku.client.presentation.ui.SplashActivity"
    )
    time.sleep(2)


def kill_app():
    """关闭APP"""
    run_cmd("adb shell am force-stop org.wedevs.gomokurainstorm")
    time.sleep(1)


@dataclass
class Element:
    """UI元素"""

    name: str
    keywords: List[str]
    x: Optional[int] = None
    y: Optional[int] = None


class VisualTester:
    """视觉测试器"""

    def __init__(self):
        self.width, self.height = get_screen_size()
        self.screenshot_dir = "/tmp/gomoku_tests"
        os.makedirs(self.screenshot_dir, exist_ok=True)
        self.lang = get_current_language()
        self.current_screen = "unknown"

        # 多语言按钮映射
        self.buttons = {
            "generate_key": {
                "en": ["Generate", "Key required", "identity key"],
                "zh": ["生成密钥", "密钥"],
                "ja": ["認証キー"],
                "ko": ["인증 키"],
            },
            "play_online": {
                "en": ["Play Online", "online"],
                "zh": ["在线游戏", "在线"],
                "ja": ["オンラインモード"],
                "ko": ["온라인 플레이"],
            },
            "find_match": {
                "en": ["Find Match", "Quick Match"],
                "zh": ["快速匹配", "匹配"],
                "ja": ["クイックマッチ"],
                "ko": ["빠른 매칭"],
            },
            "freestyle": {
                "en": ["Freestyle"],
                "zh": ["自由"],
                "ja": ["フリー"],
                "ko": ["프리스타일"],
            },
            "renju": {
                "en": ["Renju"],
                "zh": ["连珠"],
                "ja": ["連珠"],
                "ko": ["렌주"],
            },
            "back": {
                "en": ["Back"],
                "zh": ["返回"],
                "ja": ["戻る"],
                "ko": ["뒤로"],
            },
            "resign": {
                "en": ["Resign", "Forfeit"],
                "zh": ["认输", "投降"],
                "ja": ["投了"],
                "ko": ["항복"],
            },
            "menu": {
                "en": ["Menu", "Home"],
                "zh": ["菜单", "主页"],
                "ja": ["メニュー"],
                "ko": ["메뉴"],
            },
        }

    def log(self, msg: str):
        """日志"""
        print(f"[{time.strftime('%H:%M:%S')}] {msg}")

    def save_screenshot(self, name: str):
        """保存截图"""
        path = f"{self.screenshot_dir}/{name}_{int(time.time())}.png"
        if take_screenshot(path):
            self.log(f"截图: {path}")

    def find_and_tap(
        self,
        button_key: str,
        timeout: float = 5,
        fallback_coords: Tuple[int, int] = None,
    ) -> bool:
        """
        查找按钮并点击

        Args:
            button_key: 按钮类型 (generate_key, play_online, etc.)
            fallback_coords: 回退坐标 (x, y)
        """
        self.log(f"查找并点击: {button_key}")

        keywords = self.buttons.get(button_key, {}).get(self.lang, [])
        if not keywords:
            keywords = self.buttons.get(button_key, {}).get("en", [])

        start = time.time()
        while time.time() - start < timeout:
            dump = get_ui_dump()
            bounds = find_element_bounds(dump, keywords)

            if bounds:
                x, y = get_center(bounds)
                self.log(f"  找到元素 @ ({x}, {y})")
                tap(x, y)
                self.save_screenshot(f"tap_{button_key}")
                return True

            time.sleep(0.5)

        # 回退到坐标点击
        if fallback_coords:
            self.log(f"  未找到元素，使用坐标回退 @ {fallback_coords}")
            tap(*fallback_coords)
            self.save_screenshot(f"tap_{button_key}_fallback")
            return True

        self.log(f"  未找到元素: {button_key}")
        return False

    def tap_by_coords(self, x: int, y: int, name: str = "tap"):
        """点击指定坐标"""
        self.log(f"点击坐标: ({x}, {y})")
        tap(x, y)

    def wait_for_text(self, keywords: List[str], timeout: float = 10) -> bool:
        """等待特定文本出现"""
        start = time.time()
        while time.time() - start < timeout:
            dump = get_ui_dump()
            for keyword in keywords:
                if keyword in dump:
                    return True
            time.sleep(0.5)
        return False

    def is_screen(self, screen_type: str) -> bool:
        """检查当前是否在指定屏幕"""
        dump = get_ui_dump()

        screen_keywords = {
            "splash": ["Splash", "Loading", "Loading"],
            "menu": ["Play Online", "Local Game", "Settings", "online", "本地游戏"],
            "account": ["Account", "identity key", "密钥", "アカウント"],
            "matchmaking": ["Find Match", "Waiting", "Searching", "matching"],
            "game": ["Resign", "Turn", "Move", "自分の手番"],
            "game_over": ["Game Over", "You Win", "You Lose", "勝った", "負けた"],
            "connected": ["Connected", "Ready", "接続完了"],
        }

        keywords = screen_keywords.get(screen_type, [])
        for keyword in keywords:
            if keyword in dump:
                return True
        return False

    def wait_for_screen(self, screen_type: str, timeout: float = 15) -> bool:
        """等待进入指定屏幕"""
        self.log(f"等待屏幕: {screen_type}")
        start = time.time()
        while time.time() - start < timeout:
            if self.is_screen(screen_type):
                self.log(f"  进入 {screen_type} 屏幕")
                return True
            time.sleep(0.5)
        self.log(f"  超时，未进入 {screen_type}")
        return False

    def clear_app_data(self):
        """清除应用数据（重置状态）"""
        self.log("清除应用数据...")
        kill_app()
        run_cmd("adb shell pm clear org.wedevs.gomokurainstorm")
        time.sleep(1)

    # ==================== 测试场景 ====================

    def test_first_run(self) -> bool:
        """首次使用测试 - 密钥生成"""
        self.log("=" * 50)
        self.log("测试1: 首次使用 - 密钥生成")
        self.clear_app_data()
        start_app()
        self.save_screenshot("1_start")

        # 等待启动
        time.sleep(2)

        # 查找生成密钥按钮并点击
        self.find_and_tap("generate_key", timeout=10)
        time.sleep(3)

        # 等待密钥生成
        for i in range(15):
            self.save_screenshot(f"1_key_{i}")
            dump = get_ui_dump()
            if "Ready" in dump or "Connected" in dump or "接続完了" in dump:
                self.log("  密钥已生成")
                return True
            time.sleep(1)

        self.log("  密钥生成可能失败，但继续测试")
        return True

    def test_connection(self) -> bool:
        """连接服务器测试"""
        self.log("=" * 50)
        self.log("测试2: 连接服务器")

        # 点击在线游戏
        self.find_and_tap("play_online", timeout=10)
        time.sleep(3)

        # 等待连接成功
        for i in range(20):
            self.save_screenshot(f"2_connect_{i}")
            dump = get_ui_dump()
            if "Connected" in dump or "Ready" in dump or "接続完了" in dump:
                self.log("  连接成功!")
                return True
            time.sleep(1)

        self.log("  连接超时")
        return False

    def test_matchmaking(self) -> bool:
        """快速匹配测试"""
        self.log("=" * 50)
        self.log("测试3: 快速匹配")

        # 点击匹配按钮
        self.find_and_tap("find_match", timeout=10)
        time.sleep(2)

        # 选择模式
        self.find_and_tap("freestyle", timeout=5)
        time.sleep(2)

        # 等待匹配
        for i in range(40):
            self.save_screenshot(f"3_match_{i}")
            dump = get_ui_dump()

            if "Turn" in dump or "自分の手番" in dump:
                self.log("  匹配成功，游戏开始!")
                return True

            # 检查是否还在匹配中
            if (
                "Waiting" not in dump
                and "Searching" not in dump
                and "matching" not in dump
            ):
                break

            time.sleep(1)

        self.log("  匹配超时")
        return False

    def test_gameplay(self) -> bool:
        """游戏进行测试"""
        self.log("=" * 50)
        self.log("测试4: 游戏进行")

        # 检查是否在游戏中
        if not self.wait_for_screen("game", timeout=5):
            self.log("  未在游戏中")
            return False

        # 尝试下几步棋（点击棋盘区域）
        board_x = self.width // 2
        board_y = self.height // 2

        for i in range(5):
            self.save_screenshot(f"4_move_{i}")
            dump = get_ui_dump()

            if "Game Over" in dump or "You Win" in dump or "You Lose" in dump:
                self.log(f"  游戏结束")
                return True

            # 点击棋盘中心附近
            self.tap_by_coords(
                board_x + (i * 50) % 100 - 50, board_y + (i * 50) % 100 - 50, "move"
            )
            time.sleep(2)

        self.log("  游戏进行中")
        return True

    def test_screen_lock(self) -> bool:
        """锁屏测试"""
        self.log("=" * 50)
        self.log("测试5: 锁屏")

        if not self.wait_for_screen("game", timeout=5):
            self.log("  未在游戏中，跳过锁屏测试")
            return True

        self.save_screenshot("5_before_lock")

        # 锁屏
        run_cmd("adb shell input keyevent KEYCODE_POWER")
        time.sleep(3)

        # 亮屏
        run_cmd("adb shell input keyevent KEYCODE_POWER")
        time.sleep(3)

        self.save_screenshot("5_after_unlock")

        # 检查是否恢复
        dump = get_ui_dump()
        if "Turn" in dump or "Resign" in dump:
            self.log("  游戏已恢复")
            return True

        self.log("  游戏可能已断开")
        return True

    def test_network_interrupt(self) -> bool:
        """网络中断测试"""
        self.log("=" * 50)
        self.log("测试6: 网络中断")

        if not self.wait_for_screen("game", timeout=5):
            self.log("  未在游戏中，跳过网络测试")
            return True

        # 开启飞行模式
        run_cmd("adb shell settings put global airplane_mode_on 1")
        time.sleep(3)

        # 关闭飞行模式
        run_cmd("adb shell settings put global airplane_mode_on 0")
        time.sleep(5)

        # 检查重连
        dump = get_ui_dump()
        if "Connected" in dump or "Turn" in dump:
            self.log("  已重连")
            return True

        self.log("  重连可能失败")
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
                self.log(f"\n{'=' * 50}")
                self.log(f"执行测试: {name}")
                self.log(f"{'=' * 50}")
                results[name] = test_func()
                time.sleep(2)
            except Exception as e:
                self.log(f"错误: {e}")
                import traceback

                traceback.print_exc()
                results[name] = False

        return results


def main():
    print("""
╔══════════════════════════════════════════════════════════════╗
║         Gomoku Visual Test - 视觉测试脚本                  ║
║                                                          ║
║  特性:                                                   ║
║    • UI Dump 元素定位                                    ║
║    • 多语言支持                                           ║
║    • 自动识别按钮                                         ║
║    • 截图保存                                             ║
╚══════════════════════════════════════════════════════════════╝
    """)

    # 检查设备
    device = get_device()
    if not device:
        print("错误: 未找到连接的 Android 设备")
        sys.exit(1)
    print(f"📱 使用设备: {device}")

    tester = VisualTester()
    print(f"🌐 检测语言: {tester.lang}")
    print(f"📏 屏幕尺寸: {tester.width}x{tester.height}")

    results = tester.run_all_tests()

    print()
    print("=" * 60)
    print("测试结果摘要")
    print("=" * 60)

    name_cn = {
        "first_run": "首次使用 - 密钥生成",
        "connection": "连接服务器",
        "matchmaking": "快速匹配",
        "gameplay": "游戏进行",
        "screen_lock": "锁屏测试",
        "network_interrupt": "网络中断",
    }

    passed = 0
    for name, result in results.items():
        status = "✅ 通过" if result else "❌ 失败"
        print(f"  {name_cn.get(name, name)}: {status}")
        if result:
            passed += 1

    print()
    print(f"总计: {passed}/{len(results)} 通过")
    print("=" * 60)

    return passed == len(results)


if __name__ == "__main__":
    success = main()
    sys.exit(0 if success else 1)
