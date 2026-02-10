#!/usr/bin/env python3
"""
五子棋 AI 对战测试 - YOLOv8 视觉自动化
完整流程：截图 -> 检测 -> 计算 -> 落子
"""

import cv2
import numpy as np
import subprocess
import time
import json
import os
from pathlib import Path
from dataclasses import dataclass
from typing import List, Tuple, Optional, Dict
from datetime import datetime
import logging

# 配置日志
logging.basicConfig(
    level=logging.INFO, format="%(asctime)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)


@dataclass
class Point:
    """棋盘坐标点"""

    x: int
    y: int

    def __hash__(self):
        return hash((self.x, self.y))

    def __eq__(self, other):
        return self.x == other.x and self.y == other.y


@dataclass
class GameState:
    """游戏状态"""

    board_size: int = 15
    black_stones: set = None  # type: ignore
    white_stones: set = None  # type: ignore

    def __post_init__(self):
        if self.black_stones is None:
            self.black_stones = set()
        if self.white_stones is None:
            self.white_stones = set()

    @property
    def current_player(self) -> str:
        """当前回合"""
        if len(self.black_stones) == len(self.white_stones):
            return "black"
        return "white"

    def is_valid_move(self, point: Point) -> bool:
        """检查是否有效落子"""
        return (
            point not in self.black_stones
            and point not in self.white_stones
            and 0 <= point.x < self.board_size
            and 0 <= point.y < self.board_size
        )

    def place_stone(self, point: Point, player: str):
        """落子"""
        if player == "black":
            self.black_stones.add(point)
        else:
            self.white_stones.add(point)

    def count_stones(self, player: str) -> int:
        """统计棋子数"""
        if player == "black":
            return len(self.black_stones)
        return len(self.white_stones)

    def copy(self) -> "GameState":
        """复制状态"""
        new_state = GameState(
            board_size=self.board_size,
            black_stones=self.black_stones.copy(),
            white_stones=self.white_stones.copy(),
        )
        return new_state


class GomokuAI:
    """五子棋 AI"""

    def __init__(self, board_size: int = 15):
        self.board_size = board_size
        self.directions = [(1, 0), (0, 1), (1, 1), (1, -1)]

    def find_best_move(self, state: GameState, player: str) -> Optional[Point]:
        """寻找最佳落子位置"""
        opponent = "white" if player == "black" else "black"
        best_score = float("-inf")
        best_move = None

        # 评估所有空位
        for y in range(self.board_size):
            for x in range(self.board_size):
                point = Point(x, y)
                if state.is_valid_move(point):
                    score = self._evaluate_position(state, point, player, opponent)
                    if score > best_score:
                        best_score = score
                        best_move = point

        return best_move

    def _evaluate_position(
        self, state: GameState, point: Point, player: str, opponent: str
    ) -> float:
        """评估位置分数"""
        score = 0

        # 检查四个方向
        for dx, dy in self.directions:
            line = self._get_line(state, point, dx, dy, player)
            score += self._score_line(line, player)

            # 防守：检查对手连子
            opp_line = self._get_line(state, point, dx, dy, opponent)
            score += self._score_line(opp_line, opponent) * 0.9

        return score

    def _get_line(
        self, state: GameState, point: Point, dx: int, dy: int, player: str
    ) -> List[bool]:
        """获取某方向的连子情况"""
        line = [self._has_stone(state, point, player)]

        # 向前检查
        for i in range(1, 5):
            x, y = point.x + dx * i, point.y + dy * i
            if 0 <= x < self.board_size and 0 <= y < self.board_size:
                line.append(self._has_stone(state, Point(x, y), player))
            else:
                break

        # 向后检查
        for i in range(1, 5):
            x, y = point.x - dx * i, point.y - dy * i
            if 0 <= x < self.board_size and 0 <= y < self.board_size:
                line.append(self._has_stone(state, Point(x, y), player))
            else:
                break

        return line

    def _has_stone(self, state: GameState, point: Point, player: str) -> bool:
        """检查位置是否有某玩家的棋子"""
        if player == "black":
            return point in state.black_stones
        return point in state.white_stones

    def _score_line(self, line: List[bool], player: str) -> float:
        """评估连线分数"""
        count = sum(line)

        if count >= 5:
            return 100000  # 连五
        elif count == 4:
            return 10000  # 活四
        elif count == 3:
            return 1000  # 活三
        elif count == 2:
            return 100  # 活二
        else:
            return 10


class BoardDetector:
    """棋盘检测器 (使用模板匹配)"""

    def __init__(self, board_size: int = 15):
        self.board_size = board_size
        self.board_region = None
        self.cell_size = None

    def detect(self, screenshot: np.ndarray) -> Optional[Dict]:
        """
        检测棋盘区域和棋子

        Returns:
            {
                'board_region': (x, y, width, height),
                'cell_size': float,
                'black_stones': List[Point],
                'white_stones': List[Point]
            }
        """
        try:
            height, width = screenshot.shape[:2]

            # 检测木纹背景区域
            board_region = self._detect_board_region(screenshot)
            if board_region is None:
                logger.warning("Could not detect board region")
                return None

            self.board_region = board_region
            x, y, w, h = board_region
            self.cell_size = w / self.board_size

            # 检测棋子
            black_stones, white_stones = self._detect_stones(screenshot, board_region)

            logger.info(
                f"Detected: black={len(black_stones)}, white={len(white_stones)}"
            )

            return {
                "board_region": board_region,
                "cell_size": self.cell_size,
                "black_stones": black_stones,
                "white_stones": white_stones,
            }
        except Exception as e:
            logger.error(f"Detection error: {e}")
            return None

    def _detect_board_region(self, image: np.ndarray) -> Optional[Tuple]:
        """检测棋盘区域 (简化为屏幕中央)"""
        height, width = image.shape[:2]

        # 假设棋盘在屏幕中央区域
        margin = int(min(width, height) * 0.1)
        board_size = int(min(width, height) * 0.8)

        x = (width - board_size) // 2
        y = (height - board_size) // 2

        return (x, y, board_size, board_size)

    def _detect_stones(
        self, image: np.ndarray, board_region: Tuple
    ) -> Tuple[List[Point], List[Point]]:
        """检测棋子位置"""
        x, y, w, h = board_region
        cell_size = w / self.board_size

        # 转换图像到 HSV 颜色空间
        hsv = cv2.cvtColor(image, cv2.COLOR_BGR2HSV)

        # 黑色棋子范围
        black_lower = np.array([0, 0, 0])
        black_upper = np.array([180, 255, 80])
        black_mask = cv2.inRange(hsv[y : y + h, x : x + w], black_lower, black_upper)

        # 白色棋子范围
        white_lower = np.array([0, 0, 200])
        white_upper = np.array([180, 30, 255])
        white_mask = cv2.inRange(hsv[y : y + h, x : x + w], white_lower, white_upper)

        black_stones = self._find_stones_from_mask(black_mask, x, y, cell_size)
        white_stones = self._find_stones_from_mask(white_mask, x, y, cell_size)

        return black_stones, white_stones

    def _find_stones_from_mask(
        self, mask: np.ndarray, offset_x: int, offset_y: int, cell_size: float
    ) -> List[Point]:
        """从掩码中找到棋子中心点并转换到棋盘坐标"""
        stones = []

        # 查找轮廓
        contours, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)

        for contour in contours:
            area = cv2.contourArea(contour)
            if area > cell_size * cell_size * 0.1:  # 过滤小噪点
                M = cv2.moments(contour)
                if M["m00"] != 0:
                    cx = int(M["m10"] / M["m00"]) + offset_x
                    cy = int(M["m01"] / M["m00"]) + offset_y

                    # 转换为棋盘坐标
                    board_x = int((cx - offset_x) / cell_size)
                    board_y = int((cy - offset_y) / cell_size)

                    if (
                        0 <= board_x < self.board_size
                        and 0 <= board_y < self.board_size
                    ):
                        stones.append(Point(board_x, board_y))

        return stones

    def screen_to_board(self, screen_x: int, screen_y: int) -> Point:
        """屏幕坐标转棋盘坐标"""
        if self.board_region is None or self.cell_size is None:
            raise ValueError("Board not detected")

        x, y, _, _ = self.board_region
        board_x = int((screen_x - x) / self.cell_size)
        board_y = int((screen_y - y) / self.cell_size)

        return Point(
            max(0, min(self.board_size - 1, board_x)),
            max(0, min(self.board_size - 1, board_y)),
        )

    def board_to_screen(self, point: Point) -> Tuple[int, int]:
        """棋盘坐标转屏幕坐标"""
        if self.board_region is None or self.cell_size is None:
            raise ValueError("Board not detected")

        x, y, _, _ = self.board_region
        center_x = int(x + (point.x + 0.5) * self.cell_size)
        center_y = int(y + (point.y + 0.5) * self.cell_size)

        return center_x, center_y


class DeviceController:
    """设备控制器"""

    def __init__(self, device_id: Optional[str] = None):
        self.device_id = device_id
        self.cmd = ["adb"]
        if device_id:
            self.cmd.extend(["-s", device_id])

    def _run(self, args: List[str]) -> subprocess.CompletedProcess:
        """运行命令"""
        cmd = self.cmd + args
        logger.debug(f"Running: {' '.join(cmd)}")
        return subprocess.run(cmd, capture_output=True, text=True)

    def screenshot(
        self,
        path: str = "/sdcard/screenshot.png",
        local_path: str = "/tmp/screenshot.png",
    ) -> Optional[np.ndarray]:
        """截图"""
        # 截图保存到设备
        self._run(["shell", "screencap", "-p", path])

        # 拉取到本地
        self._run(["pull", path, local_path])

        # 读取图片
        if os.path.exists(local_path):
            image = cv2.imread(local_path)
            os.remove(local_path)
            return image
        else:
            logger.warning(f"Failed to pull screenshot from {path}")
            return None

    def tap(self, x: int, y: int):
        """点击"""
        self._run(["shell", "input", "tap", str(x), str(y)])
        logger.info(f"Tapped at ({x}, {y})")

    def swipe(self, x1: int, y1: int, x2: int, y2: int, duration: int = 100):
        """滑动"""
        self._run(
            [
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

    def keyevent(self, key: str):
        """按键"""
        self._run(["shell", "input", "keyevent", key])

    def get_resolution(self) -> Tuple[int, int]:
        """获取屏幕分辨率"""
        result = self._run(["shell", "wm", "size"])
        output = result.stdout.strip()
        if "Physical" in output:
            size = output.split("Physical size: ")[1]
            width, height = map(int, size.split("x"))
            return width, height
        return 1080, 1920  # 默认值


class GomokuGameTester:
    """五子棋游戏测试器"""

    def __init__(self, device_id: Optional[str] = None):
        self.device = DeviceController(device_id)
        self.detector = BoardDetector()
        self.ai = GomokuAI()
        self.game_state = GameState()
        self.my_color = "black"  # AI 执黑

    def run_full_test(self) -> bool:
        """
        运行完整测试流程

        Returns:
            是否成功完成
        """
        logger.info("=" * 60)
        logger.info("五子棋 AI 对战测试开始")
        logger.info("=" * 60)

        try:
            # 1. 获取屏幕分辨率
            width, height = self.device.get_resolution()
            logger.info(f"Screen resolution: {width}x{height}")

            # 2. 测试截图功能
            logger.info("\n[1/6] 测试截图功能...")
            screenshot = self.device.screenshot()
            if screenshot is None:
                raise RuntimeError("Failed to capture screenshot")
            logger.info(f"Screenshot captured: {screenshot.shape}")

            # 3. 检测棋盘
            logger.info("\n[2/6] 检测棋盘...")
            board_info = self.detector.detect(screenshot)
            if board_info is None:
                logger.warning("Could not detect board, using defaults")
            else:
                # 更新游戏状态
                self._update_game_state(board_info)
                logger.info(
                    f"Current state: black={self.game_state.count_stones('black')}, "
                    f"white={self.game_state.count_stones('white')}"
                )

            # 4. AI 计算并落子
            logger.info("\n[3/6] AI 计算落子位置...")
            if self.game_state.current_player == self.my_color:
                best_move = self.ai.find_best_move(self.game_state, self.my_color)
                if best_move:
                    logger.info(
                        f"AI decided to place at ({best_move.x}, {best_move.y})"
                    )

                    # 转换为屏幕坐标
                    screen_x, screen_y = self.detector.board_to_screen(best_move)

                    # 落子
                    logger.info(f"\n[4/6] 在 ({screen_x}, {screen_y}) 落子...")
                    self.device.tap(screen_x, screen_y)

                    # 更新状态
                    self.game_state.place_stone(best_move, self.my_color)

                    # 验证
                    time.sleep(0.5)
                    new_screenshot = self.device.screenshot()
                    if new_screenshot is not None:
                        new_board_info = self.detector.detect(new_screenshot)
                        if new_board_info:
                            verified = self._verify_move(best_move, new_board_info)
                            logger.info(f"Move verified: {verified}")
                else:
                    logger.info("No valid move found")
            else:
                logger.info("Waiting for opponent...")

            # 5. 统计测试结果
            logger.info("\n[5/6] 测试统计...")
            stats = self._get_test_stats()
            for key, value in stats.items():
                logger.info(f"  {key}: {value}")

            # 6. 清理
            logger.info("\n[6/6] 清理...")
            self._cleanup()

            logger.info("\n" + "=" * 60)
            logger.info("测试完成！")
            logger.info("=" * 60)

            return True

        except Exception as e:
            logger.error(f"Test failed: {e}")
            return False

    def _update_game_state(self, board_info: Dict):
        """从检测结果更新游戏状态"""
        self.game_state = GameState()
        for point in board_info.get("black_stones", []):
            self.game_state.place_stone(point, "black")
        for point in board_info.get("white_stones", []):
            self.game_state.place_stone(point, "white")

    def _verify_move(self, move: Point, board_info: Dict) -> bool:
        """验证落子是否成功"""
        black_stones = board_info.get("black_stones", [])
        white_stones = board_info.get("white_stones", [])

        if self.my_color == "black":
            return move in black_stones
        return move in white_stones

    def _get_test_stats(self) -> Dict:
        """获取测试统计"""
        return {
            "Total stones placed": len(self.game_state.black_stones)
            + len(self.game_state.white_stones),
            "Black stones": len(self.game_state.black_stones),
            "White stones": len(self.game_state.white_stones),
            "AI color": self.my_color,
            "Current turn": self.game_state.current_player,
        }

    def _cleanup(self):
        """清理临时文件"""
        temp_files = ["screenshot.png"]
        for f in temp_files:
            if os.path.exists(f):
                os.remove(f)


def main():
    """主函数"""
    import argparse

    parser = argparse.ArgumentParser(description="五子棋 AI 对战测试")
    parser.add_argument("-d", "--device", help="设备 ID", default=None)
    parser.add_argument("-v", "--verbose", action="store_true", help="详细输出")
    args = parser.parse_args()

    if args.verbose:
        logging.getLogger().setLevel(logging.DEBUG)

    # 创建设备控制器
    device = DeviceController(args.device)

    # 检查设备连接
    result = device._run(["devices"])
    logger.info(f"Devices:\n{result.stdout}")

    # 运行测试
    tester = GomokuGameTester(args.device)
    success = tester.run_full_test()

    exit(0 if success else 1)


if __name__ == "__main__":
    main()
