#!/usr/bin/env python3
"""
Gomoku Android Test Runner

Android模拟器自动化测试运行器

用法:
    python3 test_runner.py                    # 运行所有测试
    python3 test_runner.py --quick-match      # 运行快速匹配测试
    python3 test_runner.py --gameplay         # 运行游戏测试
    python3 test_runner.py --spectator       # 运行观战测试
    python3 test_runner.py --reconnect        # 运行断线重连测试
    python3 test_runner.py --all              # 运行所有测试
"""

import sys
import os
import time
import argparse
import logging
from typing import Dict, Any, Optional

# 添加android_test到路径
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from android_test import (
    DeviceManager,
    AppManager,
    Logcat,
    Screen,
    Wait,
    create_test_environment,
)
from android_test.ui import UIHelper, GomokuLocators, Gesture, ScreenReader
from android_test.game import (
    BoardHelper,
    Matchmaker,
    SpectatorHelper,
    GameLogger,
    GameRecorder,
)

# 配置日志
logging.basicConfig(
    level=logging.INFO, format="%(asctime)s - %(name)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)


class TestRunner:
    """
    测试运行器

    功能:
    - 初始化测试环境
    - 运行测试用例
    - 生成测试报告
    """

    def __init__(self, package: str = "org.wedevs.gomokurainstorm"):
        self.package = package
        self.env: Optional[Dict[str, Any]] = None
        self.suite = None

    def setup(self) -> bool:
        """
        初始化测试环境

        Returns:
            是否初始化成功
        """
        logger.info("Setting up test environment...")

        try:
            # 设备管理
            device_manager = DeviceManager()
            device = device_manager.get_first_available()

            if not device:
                logger.error("No Android device found")
                return False

            serial = device.serial
            logger.info(f"Using device: {serial}")

            # 获取屏幕尺寸
            screen = Screen(device_manager)
            screen_size = screen.get_size()
            logger.info(f"Screen size: {screen_size}")

            # 应用管理
            app = AppManager(device_manager, self.package)

            # 日志管理
            logcat = Logcat(device_manager, self.package)

            # UI操作
            ui = UIHelper(serial)

            # 游戏操作
            board = BoardHelper(serial, screen_size)
            matcher = Matchmaker(serial)
            spectator = SpectatorHelper(serial)
            game_logger = GameLogger(serial)
            recorder = GameRecorder(serial)

            # 等待工具
            wait = Wait(device_manager)

            # 定位器
            locators = GomokuLocators()

            # 保存环境
            self.env = {
                "serial": serial,
                "device_manager": device_manager,
                "app": app,
                "logcat": logcat,
                "screen": screen,
                "ui": ui,
                "board": board,
                "matcher": matcher,
                "spectator": spectator,
                "logger": game_logger,
                "recorder": recorder,
                "wait": wait,
                "locators": locators,
                "screenshot_dir": f"/tmp/gomoku_tests_{int(time.time())}",
                "package": self.package,
            }

            # 创建截图目录
            os.makedirs(self.env["screenshot_dir"], exist_ok=True)

            logger.info("Test environment ready")
            return True

        except Exception as e:
            logger.error(f"Setup failed: {e}")
            return False

    def cleanup(self):
        """清理测试环境"""
        if self.env:
            if self.env["logcat"]:
                self.env["logcat"].stop()

            # 导出日志
            try:
                log_path = f"/tmp/gomoku_test_log_{int(time.time())}.txt"
                with open(log_path, "w") as f:
                    f.write("\n".join(self.env["logger"].events))
                logger.info(f"Log exported to {log_path}")
            except:
                pass

    def run_test(self, test_class, name: str) -> bool:
        """
        运行单个测试

        Args:
            test_class: 测试类
            name: 测试名称

        Returns:
            是否通过
        """
        from android_test.tests import TestResult

        logger.info(f"Running {name}...")

        test = test_class(self.env)
        result = test.run()

        if result.is_success:
            logger.info(f"✓ {name} PASSED ({result.duration:.2f}s)")
            return True
        else:
            logger.error(f"✗ {name} FAILED: {result.message}")
            if result.error:
                logger.error(f"  Error: {result.error}")
            return False

    def run_all_tests(self) -> bool:
        """运行所有测试"""
        from android_test.tests import (
            TestSuite,
            TestKeyGeneration,
            TestConnection,
            TestQuickMatch,
            TestGameplay,
            TestSpectatorMode,
            TestAdBonus,
            TestReconnect,
        )

        self.suite = TestSuite("Gomoku Full Test Suite")

        # 添加测试用例
        self.suite.add_test(TestKeyGeneration(self.env))
        self.suite.add_test(TestConnection(self.env))
        self.suite.add_test(TestQuickMatch(self.env))
        self.suite.add_test(TestGameplay(self.env))
        self.suite.add_test(TestSpectatorMode(self.env))
        self.suite.add_test(TestAdBonus(self.env))
        self.suite.add_test(TestReconnect(self.env))

        # 运行测试
        logger.info("Running all tests...")
        results = self.suite.run_all()

        # 输出摘要
        summary = self.suite.get_summary()
        logger.info("\n" + "=" * 50)
        logger.info("TEST SUMMARY")
        logger.info("=" * 50)
        logger.info(f"Total:    {summary['total']}")
        logger.info(f"Passed:   {summary['passed']}")
        logger.info(f"Failed:   {summary['failed']}")
        logger.info(f"Errors:   {summary['errors']}")
        logger.info(f"Skipped:  {summary['skipped']}")
        logger.info(f"Pass Rate: {summary['pass_rate']:.1f}%")
        logger.info("=" * 50)

        # 生成报告
        report_path = f"/tmp/gomoku_test_report_{int(time.time())}.html"
        self.suite.generate_report(report_path)
        logger.info(f"Report saved to: {report_path}")

        return summary["failed"] == 0 and summary["errors"] == 0

    def run_quick_match(self) -> bool:
        """运行快速匹配测试"""
        from android_test.tests import TestQuickMatch

        return self.run_test(TestQuickMatch, "Quick Match")

    def run_gameplay(self) -> bool:
        """运行游戏测试"""
        from android_test.tests import TestGameplay

        return self.run_test(TestGameplay, "Gameplay")

    def run_spectator(self) -> bool:
        """运行观战测试"""
        from android_test.tests import TestSpectatorMode

        return self.run_test(TestSpectatorMode, "Spectator Mode")

    def run_reconnect(self) -> bool:
        """运行断线重连测试"""
        from android_test.tests import TestReconnect

        return self.run_test(TestReconnect, "Reconnect")

    def run_connection(self) -> bool:
        """运行连接测试"""
        from android_test.tests import TestConnection

        return self.run_test(TestConnection, "Connection")


def main():
    """主函数"""
    parser = argparse.ArgumentParser(description="Gomoku Android Test Runner")
    parser.add_argument(
        "--quick-match", action="store_true", help="Run quick match test"
    )
    parser.add_argument("--gameplay", action="store_true", help="Run gameplay test")
    parser.add_argument(
        "--spectator", action="store_true", help="Run spectator mode test"
    )
    parser.add_argument(
        "--reconnect", action="store_true", help="Run reconnection test"
    )
    parser.add_argument("--connection", action="store_true", help="Run connection test")
    parser.add_argument("--all", action="store_true", help="Run all tests")
    parser.add_argument(
        "--package", default="org.wedevs.gomokurainstorm", help="Package name"
    )

    args = parser.parse_args()

    # 如果没有指定测试，运行交互式菜单
    if not any(
        [
            args.quick_match,
            args.gameplay,
            args.spectator,
            args.reconnect,
            args.connection,
            args.all,
        ]
    ):
        print("""
Gomoku Android Test Runner
==========================

Usage: python3 test_runner.py [OPTIONS]

Options:
  --quick-match   Run quick match test
  --gameplay      Run gameplay test
  --spectator     Run spectator mode test
  --reconnect     Run reconnection test
  --connection    Run connection test
  --all           Run all tests
  --package       Package name (default: org.wedevs.gomokurainstorm)

Examples:
  python3 test_runner.py --all
  python3 test_runner.py --quick-match
  python3 test_runner.py --gameplay --connection
""")
        return

    # 初始化测试运行器
    runner = TestRunner(args.package)

    if not runner.setup():
        logger.error("Failed to setup test environment")
        runner.cleanup()
        sys.exit(1)

    try:
        success = True

        if args.all:
            success = runner.run_all_tests()
        else:
            if args.quick_match:
                success = runner.run_quick_match() and success
            if args.gameplay:
                success = runner.run_gameplay() and success
            if args.spectator:
                success = runner.run_spectator() and success
            if args.reconnect:
                success = runner.run_reconnect() and success
            if args.connection:
                success = runner.run_connection() and success

        runner.cleanup()

        if success:
            logger.info("\n✓ All tests passed!")
            sys.exit(0)
        else:
            logger.error("\n✗ Some tests failed")
            sys.exit(1)

    except KeyboardInterrupt:
        logger.info("\nTest interrupted by user")
        runner.cleanup()
        sys.exit(1)
    except Exception as e:
        logger.error(f"Test runner error: {e}")
        runner.cleanup()
        sys.exit(1)


if __name__ == "__main__":
    main()
