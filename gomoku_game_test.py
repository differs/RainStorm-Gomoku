#!/usr/bin/env python3
"""
五子棋 AI 多轮对战测试
支持完整的多轮游戏流程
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
    def __init__(self, size: int = 15):
        self.size = size
        self.black: Set[Point] = set()
        self.white: Set[Point] = set()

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

    def count(self, player: str) -> int:
        return len(self.black) if player == "black" else len(self.white)


class GomokuAI:
    def __init__(self, size: int = 15):
        self.size = size
        self.dirs = [(1, 0), (0, 1), (1, 1), (1, -1)]
        self.scores = {5: 100000, 4: 10000, 3: 1000, 2: 100, 1: 10}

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
        for dx, dy in self.dirs:
            line = self._line(state, p, dx, dy, player)
            score += self._score(line) * 1.1
            opp_line = self._line(state, p, dx, dy, opp)
            score += self._score(opp_line) * 0.9
        return score

    def _line(
        self, state: GameState, p: Point, dx: int, dy: int, player: str
    ) -> List[bool]:
        line = [self._has(state, p, player)]
        for i in range(1, 5):
            x, y = p.x + dx * i, p.y + dy * i
            if 0 <= x < self.size and 0 <= y < self.size:
                line.append(self._has(state, Point(x, y), player))
            else:
                break
        for i in range(1, 5):
            x, y = p.x - dx * i, p.y - dy * i
            if 0 <= x < self.size and 0 <= y < self.size:
                line.append(self._has(state, Point(x, y), player))
            else:
                break
        return line

    def _has(self, state: GameState, p: Point, player: str) -> bool:
        return p in (state.black if player == "black" else state.white)

    def _score(self, line: List[bool]) -> int:
        c = sum(line)
        return self.scores.get(c, 1)


class BoardDetector:
    def __init__(self, size: int = 15):
        self.size = size
        self.region = None
        self.cell = None

    def detect(self, img: np.ndarray) -> Optional[Dict]:
        try:
            h, w = img.shape[:2]
            self.region = self._find_region(h, w)
            if not self.region:
                return None

            x, y, s = self.region
            self.cell = s / self.size

            black, white = self._find_stones(img, (x, y, s))
            return {
                "region": self.region,
                "cell": self.cell,
                "black": black,
                "white": white,
            }
        except Exception as e:
            logger.error(f"Detect error: {e}")
            return None

    def _find_region(self, h: int, w: int):
        m = int(min(w, h) * 0.12)
        s = int(min(w, h) * 0.76)
        x = (w - s) // 2
        y = int(h * 0.08)
        return (x, y, s)

    def _find_stones(
        self, img: np.ndarray, region: Tuple
    ) -> Tuple[List[Point], List[Point]]:
        x, y, s = region
        cell = s / self.size
        hsv = cv2.cvtColor(img, cv2.COLOR_BGR2HSV)
        r = hsv[y : y + s, x : x + s]

        black_mask = cv2.inRange(r, np.array([0, 0, 0]), np.array([180, 100, 70]))
        white_mask = cv2.inRange(r, np.array([0, 0, 180]), np.array([180, 30, 255]))

        black = self._extract(black_mask, x, y, cell)
        white = self._extract(white_mask, x, y, cell)
        return black, white

    def _extract(self, mask: np.ndarray, ox: int, oy: int, cell: float) -> List[Point]:
        pts = []
        conts, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
        for c in conts:
            a = cv2.contourArea(c)
            if a > cell * cell * 0.08:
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
            raise ValueError("No region")
        x, y, _ = self.region
        return (int(x + (p.x + 0.5) * self.cell), int(y + (p.y + 0.5) * self.cell))


class Device:
    def __init__(self, did: Optional[str] = None):
        self.did = did
        self.cmd = ["adb"] + (["-s", did] if did else [])

    def run(self, args: List[str]) -> subprocess.CompletedProcess:
        return subprocess.run(self.cmd + args, capture_output=True, text=True)

    def shot(self) -> Optional[np.ndarray]:
        self.run(["shell", "screencap", "-p", "/sdcard/shot.png"])
        self.run(["pull", "/sdcard/shot.png", "/tmp/shot.png"])
        if os.path.exists("/tmp/shot.png"):
            img = cv2.imread("/tmp/shot.png")
            os.remove("/tmp/shot.png")
            return img
        return None

    def tap(self, x: int, y: int):
        self.run(["shell", "input", "tap", str(x), str(y)])
        logger.info(f"Tap ({x},{y})")

    def res(self) -> Tuple[int, int]:
        r = self.run(["shell", "wm", "size"]).stdout
        if "Physical" in r:
            w, h = map(int, r.split("Physical size: ")[1].split("x"))
            return w, h
        return 1080, 1920


class GameTester:
    def __init__(self, did: Optional[str] = None):
        self.dev = Device(did)
        self.detector = BoardDetector()
        self.ai = GomokuAI()
        self.state = GameState()
        self.my = "black"
        self.history = []

    def run_game(self, max_moves: int = 20) -> bool:
        logger.info("=" * 70)
        logger.info("五子棋 AI 完整对战测试")
        logger.info("=" * 70)

        # Check device
        d = self.dev.run(["devices"]).stdout
        logger.info(f"设备:\n{d}")
        if "device" not in d:
            logger.error("无设备")
            return False

        w, h = self.dev.res()
        logger.info(f"分辨率: {w}x{h}")

        # Detect board
        img = self.dev.shot()
        if img is None:
            logger.error("截图失败")
            return False

        info = self.detector.detect(img)
        if info:
            self._sync_state(info)
            logger.info(
                f"检测: 黑={self.state.count('black')}, 白={self.state.count('white')}"
            )
        else:
            logger.info("空棋盘")

        # Play moves
        logger.info("\n开始落子...")
        moves = 0
        for i in range(max_moves):
            if self.state.player == self.my:
                move = self.ai.best_move(self.state, self.my)
                if move:
                    sx, sy = self.detector.to_screen(move)
                    self.dev.tap(sx, sy)
                    self.state.place(move, self.my)
                    self.history.append(
                        {"move": move, "screen": (sx, sy), "player": self.my}
                    )
                    moves += 1
                    logger.info(f"  AI 落子 {moves}: {move}")

                    time.sleep(0.3)
            else:
                logger.info(
                    f"  等待对手... (当前: {self.state.count('black')}黑/{self.state.count('white')}白)"
                )
                time.sleep(0.5)

        # Summary
        logger.info("\n" + "=" * 70)
        logger.info("测试结果")
        logger.info("=" * 70)
        logger.info(f"AI 落子数: {moves}")
        logger.info(f"黑子: {self.state.count('black')}")
        logger.info(f"白子: {self.state.count('white')}")
        logger.info("=" * 70)

        return True

    def _sync_state(self, info: Dict):
        self.state = GameState()
        for p in info.get("black", []):
            self.state.place(p, "black")
        for p in info.get("white", []):
            self.state.place(p, "white")


def main():
    import argparse

    parser = argparse.ArgumentParser()
    parser.add_argument("-d", "--device", default=None)
    parser.add_argument("-m", "--moves", type=int, default=20, help="最大落子次数")
    args = parser.parse_args()

    tester = GameTester(args.device)
    tester.run_game(args.moves)


if __name__ == "__main__":
    main()
