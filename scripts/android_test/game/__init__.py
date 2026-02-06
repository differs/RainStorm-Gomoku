"""
Game Operations - 游戏操作模块

提供棋盘操作、匹配系统、观战模式等游戏功能
"""

from typing import Optional, Dict, List, Tuple, Any
from dataclasses import dataclass
from enum import Enum
import subprocess
import time
import logging

logger = logging.getLogger(__name__)


class GameVariant(Enum):
    """游戏变体"""

    FREESTYLE = "freestyle"
    RENJU = "renju"


class GameColor(Enum):
    """棋子颜色"""

    BLACK = 1
    WHITE = 2
    EMPTY = 0


@dataclass
class Point:
    """棋盘坐标"""

    x: int
    y: int

    def __repr__(self):
        return f"({self.x}, {self.y})"

    def __eq__(self, other):
        return self.x == other.x and self.y == other.y


@dataclass
class Move:
    """一步棋"""

    point: Point
    color: GameColor
    move_number: int
    timestamp: float

    def __repr__(self):
        color_str = "Black" if self.color == GameColor.BLACK else "White"
        return f"Move {self.move_number}: {color_str} @ {self.point}"


@dataclass
class GameState:
    """游戏状态"""

    board: List[List[int]]  # 15x15 棋盘
    current_turn: GameColor
    move_number: int
    last_move: Optional[Point]
    game_over: bool
    winner: Optional[GameColor]
    player_black: str
    player_white: str

    @property
    def is_game_over(self) -> bool:
        return self.game_over

    @property
    def is_black_turn(self) -> bool:
        return self.current_turn == GameColor.BLACK

    def get_winner_name(self) -> Optional[str]:
        if self.winner == GameColor.BLACK:
            return self.player_black
        elif self.winner == GameColor.WHITE:
            return self.player_white
        return None


class BoardHelper:
    """
    棋盘操作助手

    功能:
    - 计算点击坐标
    - 落子操作
    - 检查棋盘状态
    - 检测胜负
    """

    BOARD_SIZE = 15
    CELL_SIZE = 50  # 像素

    # 棋盘区域在屏幕上的位置 (百分比)
    BOARD_TOP = 0.15
    BOARD_BOTTOM = 0.85
    BOARD_LEFT = 0.1
    BOARD_RIGHT = 0.9

    def __init__(self, serial: str, screen_size: Tuple[int, int] = None):
        self.serial = serial
        self.width, self.height = screen_size or (1080, 1920)
        self._calculate_board_bounds()

    def _calculate_board_bounds(self):
        """计算棋盘区域"""
        self.board_x = int(self.width * self.BOARD_LEFT)
        self.board_y = int(self.height * self.BOARD_TOP)
        self.board_width = int(self.width * (self.BOARD_RIGHT - self.BOARD_LEFT))
        self.board_height = int(self.height * (self.BOARD_BOTTOM - self.BOARD_TOP))
        self.cell_width = self.board_width // (self.BOARD_SIZE - 1)
        self.cell_height = self.board_height // (self.BOARD_SIZE - 1)

    def point_to_coords(self, point: Point) -> Tuple[int, int]:
        """
        将棋盘坐标转换为屏幕坐标

        Args:
            point: 棋盘坐标 (0-14)

        Returns:
            屏幕坐标 (x, y)
        """
        x = self.board_x + point.x * self.cell_width
        y = self.board_y + point.y * self.cell_height
        return x, y

    def coords_to_point(self, x: int, y: int) -> Optional[Point]:
        """
        将屏幕坐标转换为棋盘坐标

        Args:
            x, y: 屏幕坐标

        Returns:
            棋盘坐标 或 None(如果在棋盘外)
        """
        # 检查是否在棋盘区域内
        if (
            x < self.board_x - self.cell_width // 2
            or x > self.board_x + self.board_width + self.cell_width // 2
            or y < self.board_y - self.cell_height // 2
            or y > self.board_y + self.board_height + self.cell_height // 2
        ):
            return None

        # 计算最近的交叉点
        grid_x = round((x - self.board_x) / self.cell_width)
        grid_y = round((y - self.board_y) / self.cell_height)

        # 确保在有效范围内
        grid_x = max(0, min(self.BOARD_SIZE - 1, grid_x))
        grid_y = max(0, min(self.BOARD_SIZE - 1, grid_y))

        return Point(grid_x, grid_y)

    def tap(self, point: Point) -> bool:
        """
        在棋盘位置点击

        Args:
            point: 棋盘坐标

        Returns:
            是否点击成功
        """
        x, y = self.point_to_coords(point)
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", str(x), str(y)]
        )
        return True

    def tap_center(self) -> bool:
        """点击棋盘中央"""
        center = Point(7, 7)
        return self.tap(center)

    def tap_corner(self, corner: str = "top_left") -> bool:
        """点击棋盘角落"""
        corners = {
            "top_left": Point(0, 0),
            "top_right": Point(14, 0),
            "bottom_left": Point(0, 14),
            "bottom_right": Point(14, 14),
        }
        point = corners.get(corner, corners["top_left"])
        return self.tap(point)

    def tap_random(self, board: List[List[int]]) -> Optional[Point]:
        """
        在空位随机点击

        Args:
            board: 当前棋盘状态

        Returns:
            点击的坐标 或 None(如果棋盘已满)
        """
        import random

        empty_points = []
        for y in range(self.BOARD_SIZE):
            for x in range(self.BOARD_SIZE):
                if board[y][x] == 0:
                    empty_points.append(Point(x, y))

        if not empty_points:
            return None

        point = random.choice(empty_points)
        self.tap(point)
        return point

    def tap_at_ratio(self, x_ratio: float, y_ratio: float) -> bool:
        """
        按比例点击棋盘

        Args:
            x_ratio: x比例 (0-1)
            y_ratio: y比例 (0-1)
        """
        x = int(self.board_x + x_ratio * self.board_width)
        y = int(self.board_y + y_ratio * self.board_height)
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", str(x), str(y)]
        )
        return True


class Matchmaker:
    """
    匹配系统测试

    功能:
    - 发起快速匹配
    - 检查匹配状态
    - 取消匹配
    """

    def __init__(self, serial: str):
        self.serial = serial

    def start_quick_match(self, variant: GameVariant = GameVariant.FREESTYLE) -> bool:
        """
        开始快速匹配

        Args:
            variant: 游戏变体

        Returns:
            是否发起成功
        """
        # 点击快速匹配按钮
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", "540", "400"]
        )
        return True

    def cancel_match(self) -> bool:
        """取消匹配"""
        # 点击取消按钮
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", "540", "800"]
        )
        return True

    def wait_for_match(self, timeout: float = 60) -> bool:
        """
        等待匹配成功

        Args:
            timeout: 超时时间

        Returns:
            是否匹配成功
        """
        start = time.time()
        while time.time() - start < timeout:
            # 检查是否进入游戏
            # 简化: 检查日志
            result = subprocess.run(
                ["adb", "-s", self.serial, "logcat", "-d"],
                capture_output=True,
                text=True,
            )

            if "Match Found" in result.stdout or "game_start" in result.stdout:
                return True

            time.sleep(1)
        return False

    def get_queue_status(self) -> Dict[str, Any]:
        """获取匹配队列状态"""
        # 从日志读取
        return {"status": "unknown", "queue_size": 0}


class SpectatorHelper:
    """
    观战模式测试

    功能:
    - 进入观战
    - 选择观战房间
    - 退出观战
    """

    def __init__(self, serial: str):
        self.serial = serial

    def enter_spectator_mode(self) -> bool:
        """进入观战模式"""
        # 点击观战按钮
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", "540", "600"]
        )
        return True

    def select_room(self, room_id: str) -> bool:
        """选择观战房间"""
        # 简化: 假设有房间列表
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "tap", "540", "500"]
        )
        return True

    def exit_spectator(self) -> bool:
        """退出观战"""
        subprocess.run(
            ["adb", "-s", self.serial, "shell", "input", "keyevent", "KEYCODE_BACK"]
        )
        return True

    def watch_game(self, duration: float = 30) -> List[str]:
        """
        观战一段时间

        Args:
            duration: 观战时长

        Returns:
            观战期间的日志
        """
        # 记录日志
        subprocess.run(["adb", "-s", self.serial, "logcat", "-d"], capture_output=True)

        time.sleep(duration)

        result = subprocess.run(
            ["adb", "-s", self.serial, "logcat", "-d"], capture_output=True, text=True
        )

        return result.stdout.split("\n")


class GameLogger:
    """
    游戏日志记录

    功能:
    - 记录游戏事件
    - 导出游戏日志
    - 分析游戏状态
    """

    def __init__(self, serial: str):
        self.serial = serial
        self.events: List[Dict[str, Any]] = []
        self.moves: List[Move] = []

    def log_event(self, event_type: str, details: Dict[str, Any]):
        """
        记录事件

        Args:
            event_type: 事件类型
            details: 事件详情
        """
        self.events.append(
            {"type": event_type, "details": details, "timestamp": time.time()}
        )

    def log_move(self, move: Move):
        """记录步数"""
        self.moves.append(move)
        self.log_event(
            "move",
            {
                "move_number": move.move_number,
                "color": move.color.value,
                "point": (move.point.x, move.point.y),
            },
        )

    def get_move_history(self) -> List[Move]:
        """获取步数历史"""
        return self.moves.copy()

    def get_events_by_type(self, event_type: str) -> List[Dict[str, Any]]:
        """按类型获取事件"""
        return [e for e in self.events if e["type"] == event_type]

    def export_log(self, filepath: str):
        """导出日志到文件"""
        import json

        log_data = {
            "events": self.events,
            "moves": [
                {
                    "move_number": m.move_number,
                    "color": m.color.value,
                    "point": (m.point.x, m.point.y),
                }
                for m in self.moves
            ],
        }

        with open(filepath, "w") as f:
            json.dump(log_data, f, indent=2)

    def parse_game_log(self, log_text: str) -> GameState:
        """
        解析游戏日志获取游戏状态

        Args:
            log_text: 日志文本

        Returns:
            GameState 对象
        """
        board = [[0] * 15 for _ in range(15)]
        moves = []

        lines = log_text.split("\n")
        for line in lines:
            if "SERVER MESSAGE" in line and "make_move" in line:
                # 解析落子消息
                pass
            elif "game_over" in line:
                # 解析游戏结束
                pass

        return GameState(
            board=board,
            current_turn=GameColor.BLACK,
            move_number=0,
            last_move=None,
            game_over=False,
            winner=None,
            player_black="",
            player_white="",
        )


class GameRecorder:
    """
    游戏回放录制

    功能:
    - 录制游戏过程
    - 截图保存
    - 生成测试报告
    """

    def __init__(self, serial: str, output_dir: str = "/tmp/gomoku_tests"):
        self.serial = serial
        self.output_dir = output_dir
        self.screenshots: List[str] = []
        self.actions: List[Dict[str, Any]] = []

        import os

        os.makedirs(output_dir, exist_ok=True)

    def take_screenshot(self, name: str = None) -> str:
        """
        截图

        Args:
            name: 文件名(不含扩展名)

        Returns:
            截图路径
        """
        import time

        if not name:
            name = f"screenshot_{int(time.time())}"

        filepath = f"{self.output_dir}/{name}.png"

        subprocess.run(
            [
                "adb",
                "-s",
                self.serial,
                "shell",
                "screencap",
                "-p",
                "/sdcard/tmp_screen.png",
            ]
        )
        subprocess.run(
            ["adb", "-s", self.serial, "pull", "/sdcard/tmp_screen.png", filepath]
        )

        self.screenshots.append(filepath)
        return filepath

    def record_action(self, action_type: str, details: Dict[str, Any]):
        """记录操作"""
        self.actions.append(
            {"type": action_type, "details": details, "timestamp": time.time()}
        )

    def generate_report(self, filepath: str = "/tmp/gomoku_test_report.html"):
        """
        生成HTML测试报告

        Args:
            filepath: 输出文件路径
        """
        html = f"""
<!DOCTYPE html>
<html>
<head>
    <title>Gomoku Test Report</title>
    <style>
        body {{ font-family: Arial, sans-serif; margin: 20px; }}
        .screenshot {{ max-width: 300px; margin: 10px; }}
        .action {{ padding: 10px; border: 1px solid #ccc; margin: 5px; }}
    </style>
</head>
<body>
    <h1>Gomoku Test Report</h1>
    <h2>Actions ({len(self.actions)})</h2>
    <div>
        {"".join(f'<div class="action">{a["type"]}: {a["details"]}</div>' for a in self.actions)}
    </div>
    <h2>Screenshots ({len(self.screenshots)})</h2>
    <div>
        {"".join(f'<img src="{s}" class="screenshot" />' for s in self.screenshots)}
    </div>
</body>
</html>
        """

        with open(filepath, "w") as f:
            f.write(html)
