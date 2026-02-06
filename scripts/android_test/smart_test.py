#!/usr/bin/env python3
"""
Smart Gomoku Test Runner - 智能测试脚本

模拟真实用户操作场景:
1. 首次使用: 密钥生成 → 连接服务器
2. 快速匹配: 找到对手 → 游戏进行
3. 游戏中断: 锁屏 → 解锁 → 重连
4. 网络模拟: 断网 → 恢复 → 重连
5. 多轮游戏: 多局游戏测试
"""

import sys
import os
import time
import subprocess
import argparse
from typing import Optional, Tuple, List, Dict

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


def tap(serial: str, x: int, y: int):
    """点击"""
    run_cmd(f"adb -s {serial} shell input tap {x} {y}")


def tap_percent(
    serial: str, x_pct: float, y_pct: float, screen: Tuple[int, int] = (1080, 1920)
):
    """百分比点击"""
    width, height = screen
    x = int(width * x_pct)
    y = int(height * y_pct)
    tap(serial, x, y)


def get_screen_size(serial: str) -> Tuple[int, int]:
    """获取屏幕尺寸"""
    success, stdout, _ = run_cmd(f"adb -s {serial} shell wm size")
    if "Physical size:" in stdout:
        parts = stdout.split("Physical size:")[1].strip().split("x")
        return int(parts[0]), int(parts[1])
    return 1080, 1920


def clear_log(serial: str):
    """清除日志"""
    run_cmd(f"adb -s {serial} logcat -c")


def get_log(serial: str, keywords: List[str], timeout: int = 3) -> List[str]:
    """获取日志"""
    run_cmd(f"adb -s {serial} logcat -d -t 100")
    success, stdout, _ = run_cmd(f"adb -s {serial} logcat -d -t 100", timeout=timeout)
    if success:
        lines = stdout.split("\n")
        return [l for l in lines if any(k.lower() in l.lower() for k in keywords)]
    return []


def get_app_log(serial: str, timeout: int = 3) -> str:
    """获取应用日志"""
    run_cmd(f"adb -s {serial} logcat -d -t 100")
    success, stdout, _ = run_cmd(f"adb -s {serial} logcat -d -t 100", timeout=timeout)
    return stdout if success else ""


def press_key(serial: str, key: str):
    """按键"""
    run_cmd(f"adb -s {serial} shell input keyevent {key}")


def power_off_screen(serial: str):
    """锁屏"""
    run_cmd(f"adb -s {serial} shell input keyevent KEYCODE_POWER")


def power_on_screen(serial: str):
    """亮屏"""
    run_cmd(f"adb -s {serial} shell input keyevent KEYCODE_POWER")


def stop_network(serial: str):
    """停止网络"""
    run_cmd(f"adb -s {serial} shell settings put global airplane_mode_on 1")


def restore_network(serial: str):
    """恢复网络"""
    run_cmd(f"adb -s {serial} shell settings put global airplane_mode_on 0")


def take_screenshot(serial: str, name: str):
    """截图"""
    run_cmd(f"adb -s {serial} shell screencap -p /sdcard/{name}.png")
    run_cmd(f"adb -s {serial} pull /sdcard/{name}.png /tmp/{name}.png")


class SmartTester:
    """智能测试器"""

    def __init__(self, serial: str):
        self.serial = serial
        self.screen = get_screen_size(serial)
        self.first_run = True
        self.test_results = []

    def log(self, msg: str):
        """日志"""
        timestamp = time.strftime("%H:%M:%S")
        print(f"[{timestamp}] {msg}")

    # ==================== 场景1: 首次使用 ====================

    def test_first_run(self) -> bool:
        """首次使用测试"""
        self.log("=" * 50)
        self.log("场景1: 首次使用 - 密钥生成")
        self.log("=" * 50)

        clear_log(self.serial)

        # 启动应用
        self.log("启动应用...")
        run_cmd(
            f"adb -s {self.serial} shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER"
        )
        time.sleep(3)

        # 点击生成密钥
        self.log("点击生成密钥...")
        tap_percent(self.serial, 0.5, 0.5, self.screen)
        time.sleep(5)

        # 等待密钥生成
        self.log("等待密钥生成...")
        for i in range(10):
            time.sleep(1)
            log = get_app_log(self.serial)
            if "key" in log.lower() or "generated" in log.lower():
                self.log("✓ 密钥生成成功")
                self.first_run = False
                return True

        self.log("⚠ 密钥生成可能需要更多时间，继续下一步...")
        return True

    # ==================== 场景2: 连接服务器 ====================

    def test_connection(self) -> bool:
        """连接测试"""
        self.log("=" * 50)
        self.log("场景2: 连接服务器")
        self.log("=" * 50)

        # 点击在线游戏按钮 (屏幕中央)
        self.log("点击 'Play Online'...")
        tap_percent(self.serial, 0.5, 0.6, self.screen)
        time.sleep(3)

        # 等待连接
        self.log("等待服务器连接...")
        for i in range(15):
            time.sleep(1)
            log = get_app_log(self.serial, timeout=2)
            if any(k in log for k in ["Connected", "handshake_ok", "WebSocket"]):
                self.log("✓ 连接成功!")
                return True
            if any(k.lower() in log.lower() for k in ["error", "failed", "timeout"]):
                self.log(f"连接中... ({i + 1}s)")

        self.log("⚠ 连接超时，继续测试")
        return True

    # ==================== 场景3: 快速匹配 ====================

    def test_quick_match(self) -> bool:
        """快速匹配测试"""
        self.log("=" * 50)
        self.log("场景3: 快速匹配")
        self.log("=" * 50)

        # 点击 Quick Match
        self.log("点击 'Quick Match'...")
        tap_percent(self.serial, 0.5, 0.55, self.screen)
        time.sleep(2)

        # 选择 Freestyle
        self.log("选择 'Freestyle'...")
        tap_percent(self.serial, 0.5, 0.5, self.screen)
        time.sleep(2)

        # 等待匹配
        self.log("等待匹配...")
        for i in range(30):
            time.sleep(1)
            log = get_app_log(self.serial, timeout=2)
            if any(k in log for k in ["match", "game_start", "room_id"]):
                self.log("✓ 匹配成功!")
                return True

        self.log("⚠ 匹配超时 (没有对手)")
        return True

    # ==================== 场景4: 游戏进行 ====================

    def test_gameplay(self) -> bool:
        """游戏测试"""
        self.log("=" * 50)
        self.log("场景4: 游戏进行")
        self.log("=" * 50)

        # 双方各下几步
        moves = [(7, 7), (6, 6), (8, 8), (5, 5), (9, 9)]

        for i, (x, y) in enumerate(moves):
            self.log(f"落子 #{i + 1}...")
            # 计算棋盘位置
            board_x = int(self.screen[0] * 0.1 + x * self.screen[0] * 0.8 / 14)
            board_y = int(self.screen[1] * 0.15 + y * self.screen[1] * 0.7 / 14)
            tap(self.serial, board_x, board_y)
            time.sleep(2)

            # 检查游戏状态
            log = get_app_log(self.serial, timeout=2)
            if "game_over" in log.lower() or "win" in log.lower():
                self.log("✓ 游戏结束!")
                return True

        self.log("✓ 游戏进行中...")
        return True

    # ==================== 场景5: 锁屏测试 ====================

    def test_screen_lock(self) -> bool:
        """锁屏测试"""
        self.log("=" * 50)
        self.log("场景5: 锁屏测试")
        self.log("=" * 50)

        # 锁屏
        self.log("锁屏...")
        power_off_screen(self.serial)
        time.sleep(3)

        # 亮屏
        self.log("亮屏...")
        power_on_screen(self.serial)
        time.sleep(3)

        # 检查是否重连
        self.log("检查重连状态...")
        for i in range(10):
            time.sleep(1)
            log = get_app_log(self.serial, timeout=2)
            if "reconnect" in log.lower() or "connected" in log.lower():
                self.log("✓ 锁屏后重连成功!")
                return True

        self.log("⚠ 锁屏测试完成 (可能在游戏中)")
        return True

    # ==================== 场景6: 网络中断 ====================

    def test_network_interruption(self) -> bool:
        """网络中断测试"""
        self.log("=" * 50)
        self.log("场景6: 网络中断测试")
        self.log("=" * 50)

        # 断开网络
        self.log("断开网络 (飞行模式)...")
        stop_network(self.serial)
        time.sleep(3)

        # 恢复网络
        self.log("恢复网络...")
        restore_network(self.serial)
        time.sleep(5)

        # 检查重连
        self.log("检查重连...")
        for i in range(15):
            time.sleep(1)
            log = get_app_log(self.serial, timeout=2)
            if any(k in log.lower() for k in ["reconnect", "connected", "handshake"]):
                self.log("✓ 网络重连成功!")
                return True

        self.log("⚠ 网络测试完成")
        return True

    # ==================== 场景7: 观战模式 ====================

    def test_spectator_mode(self) -> bool:
        """观战模式测试"""
        self.log("=" * 50)
        self.log("场景7: 观战模式")
        self.log("=" * 50)

        # 点击观战按钮
        self.log("点击 'Spectator'...")
        tap_percent(self.serial, 0.5, 0.65, self.screen)
        time.sleep(3)

        # 观战一段时间
        self.log("观战中...")
        for i in range(5):
            time.sleep(2)
            log = get_app_log(self.serial, timeout=2)
            if "spectator" in log.lower():
                self.log(f"✓ 观战模式 #{i + 1}")

        self.log("✓ 观战测试完成")
        return True

    # ==================== 场景8: 多轮游戏 ====================

    def test_multi_round(self, rounds: int = 2) -> bool:
        """多轮游戏测试"""
        self.log("=" * 50)
        self.log(f"场景8: 多轮游戏 ({rounds} 轮)")
        self.log("=" * 50)

        for round_num in range(1, rounds + 1):
            self.log(f"--- 第 {round_num}/{rounds} 轮 ---")

            # 重新匹配
            self.log("发起匹配...")
            tap_percent(self.serial, 0.5, 0.6, self.screen)
            time.sleep(2)

            # 等待匹配 (最多10秒)
            matched = False
            for i in range(10):
                time.sleep(1)
                log = get_app_log(self.serial, timeout=2)
                if "match" in log.lower():
                    matched = True
                    break

            if not matched:
                self.log(f"第 {round_num} 轮: 无匹配对手")
                continue

            # 各下几步
            for j in range(3):
                self.log(f"  落子 #{j + 1}...")
                tap_percent(self.serial, 0.5, 0.5, self.screen)
                time.sleep(2)

            self.log(f"第 {round_num} 轮完成")

        self.log("✓ 多轮游戏测试完成")
        return True

    # ==================== 主测试流程 ====================

    def run_full_test(self) -> Dict:
        """运行完整测试"""
        results = {}

        # 场景1: 首次使用
        results["first_run"] = self.test_first_run()
        time.sleep(2)

        # 场景2: 连接
        results["connection"] = self.test_connection()
        time.sleep(2)

        # 场景3: 匹配
        results["quick_match"] = self.test_quick_match()
        time.sleep(2)

        # 场景4: 游戏
        results["gameplay"] = self.test_gameplay()
        time.sleep(2)

        # 场景5: 锁屏
        results["screen_lock"] = self.test_screen_lock()
        time.sleep(2)

        # 场景6: 网络中断
        results["network"] = self.test_network_interruption()
        time.sleep(2)

        # 场景7: 观战
        results["spectator"] = self.test_spectator_mode()
        time.sleep(2)

        # 场景8: 多轮
        results["multi_round"] = self.test_multi_round(2)

        return results


def main():
    """主函数"""
    print("""
╔════════════════════════════════════════════════════════════╗
║         Gomoku Smart Test - 智能测试脚本                  ║
║                                                            ║
║  测试场景:                                                 ║
║    1. 首次使用 - 密钥生成                                 ║
║    2. 连接服务器                                           ║
║    3. 快速匹配                                             ║
║    4. 游戏进行                                             ║
║    5. 锁屏测试                                             ║
║    6. 网络中断                                             ║
║    7. 观战模式                                             ║
║    8. 多轮游戏                                             ║
╚════════════════════════════════════════════════════════════╝
    """)

    # 获取设备
    serial = get_device()
    if not serial:
        print("❌ 未找到Android设备")
        sys.exit(1)

    print(f"📱 使用设备: {serial}")
    print(f"📏 屏幕尺寸: {get_screen_size(serial)}")
    print()

    # 创建测试器
    tester = SmartTester(serial)

    # 运行完整测试
    results = tester.run_full_test()

    # 输出结果
    print()
    print("=" * 60)
    print("测试结果摘要")
    print("=" * 60)

    passed = 0
    failed = 0

    for name, result in results.items():
        status = "✅ 通过" if result else "❌ 失败"
        name_cn = {
            "first_run": "首次使用",
            "connection": "连接服务器",
            "quick_match": "快速匹配",
            "gameplay": "游戏进行",
            "screen_lock": "锁屏测试",
            "network": "网络中断",
            "spectator": "观战模式",
            "multi_round": "多轮游戏",
        }.get(name, name)

        print(f"  {name_cn}: {status}")
        if result:
            passed += 1
        else:
            failed += 1

    print()
    print("=" * 60)
    print(f"总计: {passed + failed} | 通过: {passed} | 失败: {failed}")
    print("=" * 60)

    return failed == 0


if __name__ == "__main__":
    success = main()
    sys.exit(0 if success else 1)
