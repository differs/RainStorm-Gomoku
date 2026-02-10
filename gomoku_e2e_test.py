#!/usr/bin/env python3
"""
五子棋 AI 完整端到端测试
运行完整对战流程：截图 -> 检测 -> AI计算 -> 落子 -> 验证
"""

import cv2
import numpy as np
import subprocess
import time
import os
import sys
from pathlib import Path
from dataclasses import dataclass
from typing import List, Tuple, Optional, Dict, Set
from datetime import datetime
import logging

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

    def __repr__(self):
        return f"({self.x}, {self.y})"


class GameState:
    """游戏状态"""

    def __init__(self, board_size: int = 15):
        self.board_size = board_size
        self.black_stones: Set[Point] = set()
        self.white_stones: Set[Point] = set()

    @property
    def current_player(self) -> str:
        return "black" if len(self.black_stones) == len(self.white_stones) else "white"

    def is_valid_move(self, point: Point) -> bool:
        return (
            point not in self.black_stones
            and point not in self.white_stones
            and 0 <= point.x < self.board_size
            and 0 <= point.y < self.board_size
        )

    def place_stone(self, point: Point, player: str):
        if player == "black":
            self.black_stones.add(point)
        else:
            self.white_stones.add(point)

    def count(self, player: str) -> int:
        return len(self.black_stones) if player == "black" else len(self.white_stones)

    def copy(self) -> "GameState":
        new_state = GameState(self.board_size)
        new_state.black_stones = self.black_stones.copy()
        new_state.white_stones = self.white_stones.copy()
        return new_state


class GomokuAI:
    """五子棋 AI"""

    def __init__(self, board_size: int = 15):
        self.board_size = board_size
        self.directions = [(1, 0), (0, 1), (1, 1), (1, -1)]
        self.scores = {5: 100000, 4: 10000, 3: 1000, 2: 100, 1: 10}

    def find_best_move(self, state: GameState, player: str) -> Optional[Point]:
        opponent = "white" if player == "black" else "black"
        best_score = float("-inf")
        best_move = None

        for y in range(self.board_size):
            for x in range(self.board_size):
                point = Point(x, y)
                if state.is_valid_move(point):
                    score = self._evaluate(state, point, player, opponent)
                    if score > best_score:
                        best_score = score
                        best_move = point

        return best_move

    def _evaluate(
        self, state: GameState, point: Point, player: str, opponent: str
    ) -> float:
        score = 0

        for dx, dy in self.directions:
            line = self._get_line(state, point, dx, dy, player)
            score += self._score_line(line) * 1.1

            opp_line = self._get_line(state, point, dx, dy, opponent)
            score += self._score_line(opp_line) * 0.9

        return score

    def _get_line(
        self, state: GameState, point: Point, dx: int, dy: int, player: str
    ) -> List[bool]:
        line = [self._has_stone(state, point, player)]
        for i in range(1, 5):
            x, y = point.x + dx * i, point.y + dy * i
            if 0 <= x < self.board_size and 0 <= y < self.board_size:
                line.append(self._has_stone(state, Point(x, y), player))
            else:
                break
        for i in range(1, 5):
            x, y = point.x - dx * i, point.y - dy * i
            if 0 <= x < self.board_size and 0 <= y < self.board_size:
                line.append(self._has_stone(state, Point(x, y), player))
            else:
                break
        return line

    def _has_stone(self, state: GameState, point: Point, player: str) -> bool:
        if player == "black":
            return point in state.black_stones
        return point in state.white_stones

    def _score_line(self, line: List[bool]) -> int:
        count = sum(line)
        if count >= 5:
            return self.scores[5]
        elif count == 4:
            return self.scores[4]
        elif count == 3:
            return self.scores[3]
        elif count == 2:
            return self.scores[2]
        return self.scores[1]


class BoardDetector:
    """棋盘检测器"""

    def __init__(self, board_size: int = 15):
        self.board_size = board_size
        self.board_region = None
        self.cell_size = None

    def detect(self, screenshot: np.ndarray) -> Optional[Dict]:
        try:
            h, w = screenshot.shape[:2]
            board_region = self._detect_board_region(h, w)
            if board_region is None:
                return None

            self.board_region = board_region
            x, y, size = board_region
            self.cell_size = size / self.board_size

            black_stones, white_stones = self._detect_stones(screenshot, board_region)

            return {
                "board_region": board_region,
                "cell_size": self.cell_size,
                "black_stones": black_stones,
                "white_stones": white_stones,
            }
        except Exception as e:
            logger.error(f"Detection error: {e}")
            return None

    def _detect_board_region(self, h: int, w: int) -> Optional[Tuple]:
        margin = int(min(w, h) * 0.12)
        board_size = int(min(w, h) * 0.76)
        x = (w - board_size) // 2
        y = (h - board_size) // 2 + int(h * 0.05)
        return (x, y, board_size)

    def _detect_stones(
        self, image: np.ndarray, board_region: Tuple
    ) -> Tuple[List[Point], List[Point]]:
        x, y, size = board_region
        cell = size / self.board_size

        hsv = cv2.cvtColor(image, cv2.COLOR_BGR2HSV)
        region = hsv[y : y + size, x : x + size]

        # 黑色棋子
        black_mask = cv2.inRange(region, np.array([0, 0, 0]), np.array([180, 100, 70]))

        # 白色棋子
        white_mask = cv2.inRange(
            region, np.array([0, 0, 180]), np.array([180, 30, 255])
        )

        black_stones = self._find_stones(black_mask, x, y, cell)
        white_stones = self._find_stones(white_mask, x, y, cell)

        return black_stones, white_stones

    def _find_stones(
        self, mask: np.ndarray, offset_x: int, offset_y: int, cell: float
    ) -> List[Point]:
        stones = []
        contours, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)

        for contour in contours:
            area = cv2.contourArea(contour)
            if area > cell * cell * 0.08:
                M = cv2.moments(contour)
                if M["m00"] != 0:
                    cx = int(M["m10"] / M["m00"]) + offset_x
                    cy = int(M["m01"] / M["m00"]) + offset_y

                    bx = int((cx - offset_x) / cell)
                    by = int((cy - offset_y) / cell)

                    if 0 <= bx < self.board_size and 0 <= by < self.board_size:
                        stones.append(Point(bx, by))

        return stones

    def board_to_screen(self, point: Point) -> Tuple[int, int]:
        if self.board_region is None or self.cell_size is None:
            raise ValueError("Board not detected")
        x, y, _ = self.board_region
        cx = int(x + (point.x + 0.5) * self.cell_size)
        cy = int(y + (point.y + 0.5) * self.cell_size)
        return cx, cy


class DeviceController:
    """设备控制器"""

    def __init__(self, device_id: str = None):
        self.device_id = device_id
        self.cmd = ["adb"]
        if device_id:
            self.cmd = ["adb", "-s", device_id]

    def run(self, args: List[str]) -> subprocess.CompletedProcess:
        return subprocess.run(self.cmd + args, capture_output=True, text=True)

    def screenshot(
        self, path: str = "/sdcard/screenshot.png", local: str = "/tmp/screenshot.png"
    ) -> Optional[np.ndarray]:
        self.run(["shell", "screencap", "-p", path])
        self.run(["pull", path, local])
        if os.path.exists(local):
            img = cv2.imread(local)
            os.remove(local)
            return img
        return None

    def tap(self, x: int, y: int):
        self.run(["shell", "input", "tap", str(x), str(y)])
        logger.info(f"Tapped ({x}, {y})")

    def keyevent(self, key: str):
        self.run(["shell", "input", "keyevent", key])

    def get_resolution(self) -> Tuple[int, int]:
        result = self.run(["shell", "wm", "size"])
        output = result.stdout
        if "Physical" in output:
            size = output.split("Physical size: ")[1]
            w, h = map(int, size.split("x"))
            return w, h
        return 1080, 1920


class GomokuE2ETester:
    """端到端测试器"""

    def __init__(self, device_id: str = None):
        self.device = DeviceController(device_id)
        self.detector = BoardDetector()
        self.ai = GomokuAI()
        self.game_state = GameState()
        self.my_color = "black"
        self.round = 0
        self.max_rounds = 10
        self.test_results = []

    def run(self) -> bool:
        logger.info("=" * 70)
        logger.info("五子棋 AI 端到端测试开始")
        logger.info("=" * 70)

        # 1. 检查设备
        logger.info("\n[1/6] 检查设备连接...")
        devices = self.device.run(["devices"]).stdout
        logger.info(f"设备列表:\n{devices}")
        if "device" not in devices:
            logger.error("未检测到设备")
            return False

        # 2. 获取分辨率
        w, h = self.device.get_resolution()
        logger.info(f"屏幕分辨率: {w}x{h}")

        # 3. 截图并检测
        logger.info("\n[2/6] 截图并检测棋盘...")
        screenshot = self.device.screenshot()
        if screenshot is None:
            logger.error("截图失败")
            return False

        board_info = self.detector.detect(screenshot)
        if board_info:
            self._update_state(board_info)
            logger.info(
                f"当前状态: 黑={self.game_state.count('black')}, 白={self.game_state.count('white')}"
            )
        else:
            logger.warning("未检测到棋盘，使用空棋盘")

        # 4. AI 回合
        logger.info("\n[3/6] AI 计算落子位置...")
        if self.game_state.current_player == self.my_color:
            move = self.ai.find_best_move(self.game_state, self.my_color)
            if move:
                logger.info(f"AI 决定在 {move} 落子")

                # 5. 落子
                logger.info("\n[4/6] 执行落子...")
                sx, sy = self.detector.board_to_screen(move)
                self.device.tap(sx, sy)
                self.game_state.place_stone(move, self.my_color)
                self.test_results.append(
                    {
                        "round": self.round + 1,
                        "move": str(move),
                        "screen": (sx, sy),
                        "player": self.my_color,
                    }
                )

                # 验证
                time.sleep(0.5)
                new_screenshot = self.device.screenshot()
                if new_screenshot:
                    new_info = self.detector.detect(new_screenshot)
                    if new_info:
                        verified = self._verify_move(move, new_info)
                        logger.info(f"落子验证: {'成功' if verified else '失败'}")
            else:
                logger.info("没有有效的落子位置")
        else:
            logger.info("等待对手落子...")

        # 6. 统计结果
        logger.info("\n[5/6] 测试统计...")
        self._print_stats()

        # 7. 清理
        logger.info("\n[6/6] 清理...")
        logger.info("测试完成!")

        logger.info("\n" + "=" * 70)
        logger.info("端到端测试总结")
        logger.info("=" * 70)

        return True

    def _update_state(self, board_info: Dict):
        self.game_state = GameState()
        for point in board_info.get("black_stones", []):
            self.game_state.place_stone(point, "black")
        for point in board_info.get("white_stones", []):
            self.game_state.place_stone(point, "white")

    def _verify_move(self, move: Point, board_info: Dict) -> bool:
        stones = board_info.get(
            "black_stones" if self.my_color == "black" else "white_stones", []
        )
        return move in stones

    def _print_stats(self):
        logger.info("-" * 50)
        logger.info(f"AI 颜色: {self.my_color}")
        logger.info(f"当前回合: {self.game_state.current_player}")
        logger.info(f"黑子数: {self.game_state.count('black')}")
        logger.info(f"白子数: {self.game_state.count('white')}")
        logger.info(f"落子次数: {len(self.test_results)}")
        logger.info("-" * 50)


def main():
    import argparse

    parser = argparse.ArgumentParser(description="五子棋 AI 端到端测试")
    parser.add_argument("-d", "--device", help="设备 ID", default=None)
    parser.add_argument("-v", "--verbose", action="store_true")
    args = parser.parse_args()

    if args.verbose:
        logging.getLogger().setLevel(logging.DEBUG)

    tester = GomokuE2ETester(args.device)
    success = tester.run()

    sys.exit(0 if success else 1)


if __name__ == "__main__":
    main()
