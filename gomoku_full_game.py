#!/usr/bin/env python3
"""
五子棋 AI 完整多轮对战测试
自动完成整个游戏流程
"""

import cv2
import numpy as np
import subprocess
import time
import os
import sys
from dataclasses import dataclass
from typing import List, Tuple, Optional, Set, Dict
from datetime import datetime
import logging

logging.basicConfig(
    level=logging.INFO, format="%(asctime)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)


@dataclass
class Point:
    x: int
    y: int

    def __hash__(self):
        return hash((self.x, self.y))

    def __eq__(self, other):
        return self.x == other.x and self.y == other.y

    def __repr__(self):
        return f"({self.x},{self.y})"


class GameState:
    """完整游戏状态"""

    def __init__(self, size: int = 15):
        self.size = size
        self.black: Set[Point] = set()
        self.white: Set[Point] = set()
        self.last_move: Optional[Point] = None
        self.last_player: Optional[str] = None
        self.game_over = False
        self.winner: Optional[str] = None

    @property
    def player(self) -> str:
        return "black" if len(self.black) == len(self.white) else "white"

    def valid(self, p: Point) -> bool:
        return (
            p not in self.black
            and p not in self.white
            and 0 <= p.x < self.size
            and 0 <= p.y < self.size
        )

    def place(self, p: Point, player: str):
        if player == "black":
            self.black.add(p)
        else:
            self.white.add(p)
        self.last_move = p
        self.last_player = player

        # 检查胜负
        if self._check_win(p, player):
            self.game_over = True
            self.winner = player

    def _check_win(self, p: Point, player: str) -> bool:
        stones = self.black if player == "black" else self.white
        dirs = [(1, 0), (0, 1), (1, 1), (1, -1)]

        for dx, dy in dirs:
            count = 1
            # 正向
            for i in range(1, 5):
                if Point(p.x + dx * i, p.y + dy * i) in stones:
                    count += 1
                else:
                    break
            # 反向
            for i in range(1, 5):
                if Point(p.x - dx * i, p.y - dy * i) in stones:
                    count += 1
                else:
                    break
            if count >= 5:
                return True
        return False

    def count(self, player: str) -> int:
        return len(self.black) if player == "black" else len(self.white)

    def copy(self) -> "GameState":
        new = GameState(self.size)
        new.black = self.black.copy()
        new.white = self.white.copy()
        return new


class GomokuAI:
    """完整AI策略"""

    def __init__(self, size: int = 15):
        self.size = size
        self.dirs = [(1, 0), (0, 1), (1, 1), (1, -1)]
        self.scores = {5: 500000, 4: 50000, 3: 5000, 2: 500, 1: 50}

    def best_move(self, state: GameState, player: str) -> Optional[Point]:
        opp = "white" if player == "black" else "black"
        best, best_score = None, float("-inf")

        for y in range(self.size):
            for x in range(self.size):
                p = Point(x, y)
                if state.valid(p):
                    score = self._eval(state, p, player, opp)
                    if score > best_score:
                        best_score, best = score, p

        return best

    def _eval(self, state: GameState, p: Point, player: str, opp: str) -> float:
        score = 0

        # 进攻评分
        for dx, dy in self.dirs:
            line = self._line(state, p, dx, dy, player)
            score += self._score(line) * 1.1

            # 防守评分
            opp_line = self._line(state, p, dx, dy, opp)
            score += self._score(opp_line) * 1.0

        # 中心位置加分
        center_bonus = (self.size // 2 - abs(p.x - self.size // 2)) + (
            self.size // 2 - abs(p.y - self.size // 2)
        )
        score += center_bonus * 0.5

        return score

    def _line(
        self, state: GameState, p: Point, dx: int, dy: int, player: str
    ) -> List[bool]:
        stones = state.black if player == "black" else state.white
        line = [p in stones]

        for i in range(1, 5):
            np_ = Point(p.x + dx * i, p.y + dy * i)
            if 0 <= np_.x < self.size and 0 <= np_.y < self.size:
                line.append(np_ in stones)
            else:
                break

        for i in range(1, 5):
            np_ = Point(p.x - dx * i, p.y - dy * i)
            if 0 <= np_.x < self.size and 0 <= np_.y < self.size:
                line.append(np_ in stones)
            else:
                break
        return line

    def _score(self, line: List[bool]) -> int:
        c = sum(line)
        if c >= 5:
            return self.scores[5]
        if c == 4:
            return self.scores[4]
        if c == 3:
            return self.scores[3]
        if c == 2:
            return self.scores[2]
        return self.scores[1]


class BoardDetector:
    """改进的棋盘检测"""

    def __init__(self, size: int = 15):
        self.size = size
        self.region = None
        self.cell = None

    def detect(self, img: np.ndarray) -> Optional[Dict]:
        try:
            h, w = img.shape[:2]

            # 检测木纹背景
            gray = cv2.cvtColor(img, cv2.COLOR_BGR2GRAY)
            blurred = cv2.GaussianBlur(gray, (5, 5), 0)

            # 自适应阈值
            thresh = cv2.adaptiveThreshold(
                blurred, 255, cv2.ADAPTIVE_THRESH_GAUSSIAN_C, cv2.THRESH_BINARY, 11, 2
            )

            # 找到最大轮廓（棋盘区域）
            conts, _ = cv2.findContours(
                thresh, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE
            )

            board_cont = None
            max_area = 0
            for c in conts:
                area = cv2.contourArea(c)
                if area > max_area:
                    max_area = area
                    board_cont = c

            if board_cont is None:
                return None

            # 获取边界框
            x, y, bw, bh = cv2.boundingRect(board_cont)

            self.region = (x, y, bw, bh)
            self.cell = bw / self.size

            # 检测棋子
            hsv = cv2.cvtColor(img, cv2.COLOR_BGR2HSV)
            board_roi = hsv[y : y + bh, x : x + bw]

            # 黑色棋子
            black_mask = cv2.inRange(
                board_roi, np.array([0, 0, 0]), np.array([180, 80, 60])
            )

            # 白色棋子
            white_mask = cv2.inRange(
                board_roi, np.array([0, 0, 200]), np.array([180, 25, 255])
            )

            black = self._find_points(black_mask, x, y)
            white = self._find_points(white_mask, x, y)

            return {
                "black": black,
                "white": white,
                "region": self.region,
                "cell": self.cell,
            }
        except Exception as e:
            logger.error(f"检测错误: {e}")
            return None

    def _find_points(self, mask: np.ndarray, ox: int, oy: int) -> List[Point]:
        pts = []
        conts, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
        cell = self.cell if self.cell else 60

        for c in conts:
            area = cv2.contourArea(c)
            if area > cell * cell * 0.1:
                M = cv2.moments(c)
                if M["m00"]:
                    cx = int(M["m10"] / M["m00"]) + ox
                    cy = int(M["m01"] / M["m00"]) + oy
                    bx = int((cx - ox) / cell)
                    by = int((cy - oy) / cell)
                    if 0 <= bx < self.size and 0 <= by < self.size:
                        pts.append(Point(bx, by))
        return pts

    def to_screen(self, p: Point) -> Tuple[int, int]:
        if not self.region or not self.cell:
            raise ValueError("未检测到棋盘")
        x, y, _, _ = self.region
        return (int(x + (p.x + 0.5) * self.cell), int(y + (p.y + 0.5) * self.cell))


class Device:
    def __init__(self, did: Optional[str] = None):
        self.did = did
        self.cmd = ["adb"] + (["-s", did] if did else [])

    def run(self, args: List[str]) -> subprocess.CompletedProcess:
        return subprocess.run(self.cmd + args, capture_output=True, text=True)

    def screenshot(self) -> Optional[np.ndarray]:
        self.run(["shell", "screencap", "-p", "/sdcard/s.png"])
        self.run(["pull", "/sdcard/s.png", "/tmp/s.png"])
        if os.path.exists("/tmp/s.png"):
            img = cv2.imread("/tmp/s.png")
            os.remove("/tmp/s.png")
            return img
        return None

    def tap(self, x: int, y: int):
        self.run(["shell", "input", "tap", str(x), str(y)])
        logger.info(f"  落子: ({x}, {y})")

    def key(self, key: str):
        self.run(["shell", "input", "keyevent", key])

    def resolution(self) -> Tuple[int, int]:
        r = self.run(["shell", "wm", "size"]).stdout
        if "Physical" in r:
            w, h = map(int, r.split("Physical size: ")[1].split("x"))
            return w, h
        return 1080, 1920


class CompleteGameTester:
    """完整游戏测试"""

    def __init__(self, did: Optional[str] = None):
        self.dev = Device(did)
        self.detector = BoardDetector()
        self.ai = GomokuAI()
        self.state = GameState()
        self.my_color = "black"
        self.history = []
        self.detected_state: Optional[GameState] = None

    def run_complete_game(self, max_moves: int = 50) -> bool:
        """运行完整的一局游戏"""
        logger.info("=" * 70)
        logger.info("五子棋 AI 完整对战测试")
        logger.info("=" * 70)

        # 1. 检查设备
        logger.info("\n[步骤 1/6] 检查设备...")
        devices = self.dev.run(["devices"]).stdout
        logger.info(f"设备列表:\n{devices}")
        if "device" not in devices:
            logger.error("❌ 未检测到设备")
            return False

        w, h = self.dev.resolution()
        logger.info(f"分辨率: {w}x{h}")

        # 2. 同步初始状态
        logger.info("\n[步骤 2/6] 同步游戏状态...")
        img = self.dev.screenshot()
        if img is None:
            logger.error("❌ 截图失败")
            return False

        info = self.detector.detect(img)
        if info:
            self._sync_state(info)
            logger.info(
                f"当前状态: 黑={self.state.count('black')}, 白={self.state.count('white')}"
            )
            logger.info(f"当前回合: {self.state.player}")
        else:
            logger.info("空棋盘，开始新游戏")

        # 3. 游戏循环
        logger.info("\n[步骤 3/6] 开始游戏循环...")
        moves = 0
        my_moves = 0
        opp_moves = 0

        for turn in range(max_moves):
            logger.info(f"\n--- 第 {turn + 1} 回合 ---")
            logger.info(
                f"状态: 黑={self.state.count('black')}, 白={self.state.count('white')}"
            )

            if self.state.game_over:
                logger.info(f"\n🎉 游戏结束! 胜者: {self.state.winner}")
                break

            if self.state.player == self.my_color:
                # AI 落子
                move = self.ai.best_move(self.state, self.my_color)
                if move and self.state.valid(move):
                    sx, sy = self.detector.to_screen(move)
                    self.dev.tap(sx, sy)
                    self.state.place(move, self.my_color)
                    self.history.append(
                        {"turn": turn, "move": move, "player": self.my_color}
                    )
                    my_moves += 1
                    moves += 1
                    logger.info(f"AI ({self.my_color}) 落子: {move}")
                    time.sleep(0.3)
                else:
                    logger.warning("没有有效落子位置")
                    break
            else:
                # 等待对手落子
                logger.info(f"等待对手 ({self._opp_color()}) 落子...")
                time.sleep(1.5)

                # 检查对手是否落子
                new_img = self.dev.screenshot()
                if new_img is not None:
                    new_info = self.detector.detect(new_img)
                    if new_info:
                        old_count = self.state.count(self._opp_color())
                        self._sync_state(new_info)
                        new_count = self.state.count(self._opp_color())

                        if new_count > old_count:
                            opp_moves += 1
                            logger.info(f"对手 ({self._opp_color()}) 已落子")
                            logger.info(
                                f"状态: 黑={self.state.count('black')}, 白={self.state.count('white')}"
                            )

        # 4. 验证结果
        logger.info("\n[步骤 4/6] 验证游戏结果...")
        final_img = self.dev.screenshot()
        if final_img is not None:
            final_info = self.detector.detect(final_img)
            if final_info:
                self._sync_state(final_info)

        # 5. 统计
        logger.info("\n[步骤 5/6] 测试统计...")
        self._print_summary(moves, my_moves, opp_moves)

        # 6. 清理
        logger.info("\n[步骤 6/6] 清理完成")
        logger.info("\n" + "=" * 70)
        logger.info("测试完成!")
        logger.info("=" * 70)

        return True

    def _opp_color(self) -> str:
        return "white" if self.my_color == "black" else "black"

    def _sync_state(self, info: Dict):
        """同步检测到的状态"""
        self.state = GameState()
        for p in info.get("black", []):
            self.state.place(p, "black")
        for p in info.get("white", []):
            self.state.place(p, "white")

    def _print_summary(self, total: int, my: int, opp: int):
        logger.info("-" * 70)
        logger.info("游戏统计")
        logger.info("-" * 70)
        logger.info(f"总回合数: {total}")
        logger.info(f"AI ({self.my_color}) 落子: {my} 次")
        logger.info(f"对手 ({self._opp_color()}) 落子: {opp} 次")
        logger.info(
            f"最终状态: 黑={self.state.count('black')}, 白={self.state.count('white')}"
        )
        logger.info(
            f"游戏结果: {'AI 获胜!' if self.state.winner == self.my_color else ('对手获胜' if self.state.winner else '平局/进行中')}"
        )
        logger.info("-" * 70)

        # 落子历史
        if self.history:
            logger.info("\nAI 落子记录:")
            for h in self.history[-5:]:
                logger.info(f"  回合 {h['turn']}: {h['move']}")


def main():
    import argparse

    parser = argparse.ArgumentParser(description="五子棋 AI 完整对战测试")
    parser.add_argument("-d", "--device", default=None)
    parser.add_argument("-m", "--moves", type=int, default=50, help="最大回合数")
    args = parser.parse_args()

    tester = CompleteGameTester(args.device)
    tester.run_complete_game(args.moves)


if __name__ == "__main__":
    main()
