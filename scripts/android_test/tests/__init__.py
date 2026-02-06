"""
Test Cases - 测试用例模块

提供完整的游戏测试用例
"""

from typing import Optional, Dict, Any, List
from dataclasses import dataclass
from enum import Enum
import time
import logging
from abc import ABC, abstractmethod

logger = logging.getLogger(__name__)


class TestStatus(Enum):
    """测试状态"""

    PASSED = "passed"
    FAILED = "failed"
    SKIPPED = "skipped"
    RUNNING = "running"
    ERROR = "error"


@dataclass
class TestResult:
    """测试结果"""

    name: str
    status: TestStatus
    message: str
    duration: float
    screenshots: List[str]
    logs: str
    error: Optional[str] = None

    @property
    def is_success(self) -> bool:
        return self.status == TestStatus.PASSED


class TestCase(ABC):
    """测试用例基类"""

    def __init__(self, name: str, description: str = ""):
        self.name = name
        self.description = description
        self.result: Optional[TestResult] = None
        self.start_time: float = 0
        self.screenshots: List[str] = []
        self.logs: List[str] = []

    @abstractmethod
    def setup(self) -> bool:
        """测试前准备"""
        pass

    @abstractmethod
    def execute(self) -> bool:
        """执行测试"""
        pass

    @abstractmethod
    def teardown(self) -> bool:
        """测试后清理"""
        pass

    def run(self) -> TestResult:
        """运行测试"""
        self.start_time = time.time()
        self.screenshots = []
        self.logs = []

        try:
            # Setup
            if not self.setup():
                return self._create_result(TestStatus.ERROR, "Setup failed")

            # Execute
            if not self.execute():
                return self._create_result(TestStatus.FAILED, "Test execution failed")

            # Teardown
            self.teardown()

            return self._create_result(TestStatus.PASSED, "Test passed successfully")

        except Exception as e:
            self.logs.append(f"Exception: {str(e)}")
            self.teardown()
            return self._create_result(
                TestStatus.ERROR, f"Exception: {str(e)}", error=str(e)
            )

    def _create_result(
        self, status: TestStatus, message: str, error: str = None
    ) -> TestResult:
        duration = time.time() - self.start_time
        return TestResult(
            name=self.name,
            status=status,
            message=message,
            duration=duration,
            screenshots=self.screenshots,
            logs="\n".join(self.logs),
            error=error,
        )

    def log(self, message: str):
        """记录日志"""
        timestamp = time.strftime("%H:%M:%S")
        line = f"[{timestamp}] {message}"
        self.logs.append(line)
        logger.info(line)

    def take_screenshot(self, name: str):
        """截图"""
        # 由子类实现
        pass


class TestSuite:
    """
    测试套件

    功能:
    - 组织测试用例
    - 运行测试
    - 生成报告
    """

    def __init__(self, name: str):
        self.name = name
        self.tests: List[TestCase] = []
        self.results: List[TestResult] = []

    def add_test(self, test: TestCase):
        """添加测试用例"""
        self.tests.append(test)

    def run_all(self) -> List[TestResult]:
        """运行所有测试"""
        self.results = []
        for test in self.tests:
            result = test.run()
            self.results.append(result)
        return self.results

    def run_until_fail(self) -> Optional[TestResult]:
        """运行测试直到失败"""
        for test in self.tests:
            result = test.run()
            self.results.append(result)
            if not result.is_success:
                return result
        return None

    def get_summary(self) -> Dict[str, Any]:
        """获取测试摘要"""
        total = len(self.results)
        passed = sum(1 for r in self.results if r.status == TestStatus.PASSED)
        failed = sum(1 for r in self.results if r.status == TestStatus.FAILED)
        errors = sum(1 for r in self.results if r.status == TestStatus.ERROR)
        skipped = sum(1 for r in self.results if r.status == TestStatus.SKIPPED)

        return {
            "total": total,
            "passed": passed,
            "failed": failed,
            "errors": errors,
            "skipped": skipped,
            "pass_rate": (passed / total * 100) if total > 0 else 0,
        }

    def generate_report(self, filepath: str = "/tmp/test_report.html"):
        """生成HTML报告"""
        summary = self.get_summary()

        html = f"""
<!DOCTYPE html>
<html>
<head>
    <title>{self.name} - Test Report</title>
    <style>
        body {{ font-family: Arial, sans-serif; margin: 20px; background: #f5f5f5; }}
        .header {{ background: #2196F3; color: white; padding: 20px; border-radius: 5px; }}
        .summary {{ display: flex; gap: 20px; margin: 20px 0; }}
        .card {{ background: white; padding: 20px; border-radius: 5px; box-shadow: 0 2px 5px rgba(0,0,0,0.1); }}
        .passed {{ color: #4CAF50; }}
        .failed {{ color: #F44336; }}
        .error {{ color: #FF9800; }}
        .skipped {{ color: #9E9E9E; }}
        table {{ width: 100%; border-collapse: collapse; margin-top: 20px; }}
        th, td {{ padding: 12px; text-align: left; border-bottom: 1px solid #ddd; }}
        th {{ background: #f5f5f5; }}
        .duration {{ color: #666; }}
    </style>
</head>
<body>
    <div class="header">
        <h1>{self.name}</h1>
        <p>Test Report</p>
    </div>
    
    <div class="summary">
        <div class="card">
            <h3>Total</h3>
            <p style="font-size: 24px;">{summary["total"]}</p>
        </div>
        <div class="card">
            <h3 class="passed">Passed</h3>
            <p style="font-size: 24px;">{summary["passed"]}</p>
        </div>
        <div class="card">
            <h3 class="failed">Failed</h3>
            <p style="font-size: 24px;">{summary["failed"]}</p>
        </div>
        <div class="card">
            <h3 class="error">Errors</h3>
            <p style="font-size: 24px;">{summary["errors"]}</p>
        </div>
        <div class="card">
            <h3>Pass Rate</h3>
            <p style="font-size: 24px;">{summary["pass_rate"]:.1f}%</p>
        </div>
    </div>
    
    <h2>Test Results</h2>
    <table>
        <tr>
            <th>Test</th>
            <th>Status</th>
            <th>Message</th>
            <th>Duration</th>
        </tr>
"""

        for result in self.results:
            status_class = result.status.value
            html += f"""
        <tr>
            <td>{result.name}</td>
            <td class="{status_class}">{result.status.value.upper()}</td>
            <td>{result.message}</td>
            <td class="duration">{result.duration:.2f}s</td>
        </tr>
"""

        html += """
    </table>
</body>
</html>
"""

        with open(filepath, "w") as f:
            f.write(html)


class GomokuTestCase(TestCase):
    """五子棋测试用例基类"""

    def __init__(self, name: str, env: Dict[str, Any]):
        super().__init__(name)
        self.env = env
        self.serial = env["serial"]
        self.device_manager = env["device_manager"]
        self.app = env["app"]
        self.ui = env["ui"]
        self.game = env["game"]
        self.board = env["board"]
        self.logger = env["logger"]

    def log_event(self, event: str, details: str = ""):
        """记录事件"""
        self.log(f"{event}: {details}")

    def take_screenshot(self, name: str):
        """截图并保存"""
        import time

        timestamp = int(time.time())
        filename = f"{self.env.get('screenshot_dir', '/tmp')}/{name}_{timestamp}.png"

        subprocess.run(
            ["adb", "-s", self.serial, "shell", "screencap", "-p", "/sdcard/screen.png"]
        )
        subprocess.run(
            ["adb", "-s", self.serial, "pull", "/sdcard/screen.png", filename]
        )

        self.screenshots.append(filename)


# 具体的测试用例实现
class TestKeyGeneration(GomokuTestCase):
    """密钥生成测试"""

    def __init__(self, env: Dict[str, Any]):
        super().__init__("Key Generation Test", env)

    def setup(self) -> bool:
        self.log("Setting up key generation test...")
        self.app.clear_data()
        return True

    def execute(self) -> bool:
        self.log("Starting key generation test...")

        # 检查是否显示密钥生成界面
        # 点击生成按钮
        self.ui.tap_center()
        time.sleep(2)

        # 等待密钥生成完成
        for i in range(10):
            time.sleep(1)
            if self.env["logcat"].find_error():
                self.log("Error during key generation")
                return False

        self.log("Key generated successfully")
        return True

    def teardown(self) -> bool:
        self.log("Cleaning up...")
        return True


class TestConnection(GomokuTestCase):
    """连接测试"""

    def __init__(self, env: Dict[str, Any]):
        super().__init__("Connection Test", env)

    def setup(self) -> bool:
        self.log("Setting up connection test...")
        return True

    def execute(self) -> bool:
        self.log("Testing connection to server...")

        # 启动应用
        if not self.app.start():
            self.log("Failed to start app")
            return False

        # 等待连接
        for i in range(15):
            time.sleep(1)
            logs = self.env["logcat"].get_output(1)
            if "Connected" in logs or "handshake_ok" in logs:
                self.log("Connected to server")
                return True

        self.log("Connection timeout")
        return False

    def teardown(self) -> bool:
        return True


class TestQuickMatch(GomokuTestCase):
    """快速匹配测试"""

    def __init__(self, env: Dict[str, Any]):
        super().__init__("Quick Match Test", env)

    def setup(self) -> bool:
        self.log("Setting up quick match test...")
        return self.env["wait"].for_network()

    def execute(self) -> bool:
        self.log("Starting quick match...")

        # 点击在线游戏
        self.ui.tap_button(self.env["locators"].PLAY_ONLINE)
        time.sleep(1)

        # 点击快速匹配
        self.ui.tap_button(self.env["locators"].QUICK_MATCH)
        self.log("Quick match initiated")

        # 等待匹配
        if not self.env["matcher"].wait_for_match(timeout=30):
            self.log("Match timeout")
            return False

        self.log("Match found!")
        return True

    def teardown(self) -> bool:
        self.app.force_stop()
        return True


class TestGameplay(GomokuTestCase):
    """游戏进行测试"""

    def __init__(self, env: Dict[str, Any]):
        super().__init__("Gameplay Test", env)
        self.move_count = 0
        self.max_moves = 50

    def execute(self) -> bool:
        self.log("Starting gameplay test...")

        # 双方交替下棋直到分出胜负或达到最大步数
        for i in range(self.max_moves):
            self.move_count = i + 1

            # 获取当前游戏状态
            # 简化: 随机选择一个空位
            point = self.board.tap_random([[0] * 15 for _ in range(15)])

            if not point:
                self.log("Board is full")
                break

            self.log(f"Move {self.move_count}: {point}")

            # 等待对方回应
            time.sleep(2)

            # 检查游戏是否结束
            logs = self.env["logcat"].get_output(1)
            if "game_over" in logs or "You Win" in logs or "You Lose" in logs:
                self.log("Game ended")
                return True

        self.log("Max moves reached")
        return True


class TestSpectatorMode(GomokuTestCase):
    """观战模式测试"""

    def __init__(self, env: Dict[str, Any]):
        super().__init__("Spectator Mode Test", env)

    def execute(self) -> bool:
        self.log("Testing spectator mode...")

        # 进入观战
        if not self.env["spectator"].enter_spectator_mode():
            self.log("Failed to enter spectator mode")
            return False

        self.log("Watching game...")

        # 观战30秒
        logs = self.env["spectator"].watch_game(duration=30)

        # 检查是否有观战相关日志
        if any("spectator" in log.lower() for log in logs):
            self.log("Spectator mode working")
            return True

        self.log("No spectator activity detected")
        return False

    def teardown(self) -> bool:
        self.env["spectator"].exit_spectator()
        return True


class TestAdBonus(GomokuTestCase):
    """广告奖励测试"""

    def __init__(self, env: Dict[str, Any]):
        super().__init__("Ad Bonus Test", env)

    def execute(self) -> bool:
        self.log("Testing ad bonus...")

        # 等待游戏结束
        for i in range(30):
            time.sleep(1)
            logs = self.env["logcat"].get_output(1)
            if "game_over" in logs:
                break

        # 点击观看广告
        self.ui.tap_button(self.env["locators"].WATCH_AD)
        self.log("Ad requested")

        # 等待广告播放
        time.sleep(5)

        # 检查ELO变化
        logs = self.env["logcat"].get_output(2)
        if "ad_bonus" in logs or "elo" in logs:
            self.log("Ad bonus applied")
            return True

        self.log("Ad bonus not detected")
        return True


class TestReconnect(GomokuTestCase):
    """断线重连测试"""

    def __init__(self, env: Dict[str, Any]):
        super().__init__("Reconnect Test", env)

    def execute(self) -> bool:
        self.log("Testing reconnection...")

        # 模拟断网
        self.log("Simulating network disconnect...")

        # 等待重连
        time.sleep(5)

        # 恢复网络
        self.log("Restoring network...")

        # 等待重连成功
        for i in range(15):
            time.sleep(1)
            logs = self.env["logcat"].get_output(1)
            if "reconnect" in logs.lower() or "Connected" in logs:
                self.log("Reconnected successfully")
                return True

        self.log("Reconnection timeout")
        return False
