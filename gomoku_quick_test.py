#!/usr/bin/env python3
"""
五子棋 AI 连续落子测试
快速测试 AI 能否连续落子
"""

import cv2
import numpy as np
import subprocess
import time
import os
from dataclasses import dataclass
from typing import List, Tuple, Optional, Set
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


class SimpleAI:
    """简化AI - 只找空位"""

    def __init__(self, size: int = 15):
        self.size = size

    def move(self, placed: Set[Point]) -> Optional[Point]:
        """找一个空位落子"""
        for y in range(self.size):
            for x in range(self.size):
                p = Point(x, y)
                if p not in placed:
                    return p
        return None


class Device:
    def __init__(self, did: Optional[str] = None):
        self.cmd = ["adb"] + (["-s", did] if did else [])

    def run(self, args: List[str]):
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
        logger.info(f"  TAP: ({x}, {y})")


class StoneDetector:
    """棋子检测器"""

    def __init__(self, size: int = 15):
        self.size = size
        self.region = None
        self.cell = None

    def detect(self, img: np.ndarray) -> Set[Point]:
        """检测所有棋子位置"""
        try:
            h, w = img.shape[:2]

            # 简化：假设棋盘在中央
            margin = int(min(w, h) * 0.1)
            board_size = int(min(w, h) * 0.8)
            x = (w - board_size) // 2
            y = int(h * 0.05)

            self.region = (x, y, board_size)
            self.cell = board_size / self.size

            # 转换 HSV
            hsv = cv2.cvtColor(img, cv2.COLOR_BGR2HSV)
            roi = hsv[y : y + board_size, x : x + board_size]

            # 检测非背景像素（棋子）
            gray = cv2.cvtColor(roi, cv2.COLOR_BGR2GRAY)
            _, mask = cv2.threshold(gray, 100, 255, cv2.THRESH_BINARY_INV)

            conts, _ = cv2.findContours(
                mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE
            )

            stones = set()
            for c in conts:
                area = cv2.contourArea(c)
                if area > self.cell * self.cell * 0.05:
                    M = cv2.moments(c)
                    if M["m00"]:
                        cx = int(M["m10"] / M["m00"])
                        cy = int(M["m01"] / M["m00"])

                        bx = int(cx / self.cell)
                        by = int(cy / self.cell)

                        if 0 <= bx < self.size and 0 <= by < self.size:
                            stones.add(Point(bx, by))

            return stones
        except Exception as e:
            logger.error(f"Error: {e}")
            return set()

    def to_screen(self, p: Point) -> Tuple[int, int]:
        if not self.region or not self.cell:
            raise ValueError("No board")
        x, y, _ = self.region
        return (int(x + (p.x + 0.5) * self.cell), int(y + (p.y + 0.5) * self.cell))


def main():
    import argparse

    parser = argparse.ArgumentParser(description="连续落子测试")
    parser.add_argument("-d", "--device", default=None)
    parser.add_argument("-n", "--moves", type=int, default=5, help="落子次数")
    args = parser.parse_args()

    logger.info("=" * 60)
    logger.info("五子棋 AI 连续落子测试")
    logger.info("=" * 60)

    dev = Device(args.device)
    detector = StoneDetector()
    ai = SimpleAI()

    # 检查设备
    result = dev.run(["devices"])
    logger.info(f"设备:\n{result.stdout}")

    # 初始截图
    logger.info("\n检测初始状态...")
    img = dev.screenshot()
    if img is None:
        logger.error("截图失败")
        return

    placed = detector.detect(img)
    logger.info(f"检测到 {len(placed)} 颗棋子")

    # 连续落子
    logger.info(f"\n开始连续落子 ({args.moves} 次)...")
    success = 0

    for i in range(args.moves):
        # AI 计算落子位置
        move = ai.move(placed)
        if move is None:
            logger.info("没有空位了")
            break

        # 落子
        sx, sy = detector.to_screen(move)
        dev.tap(sx, sy)

        # 更新状态
        placed.add(move)
        success += 1
        logger.info(f"  落子 {i + 1}: {move}")

        # 短暂延迟
        time.sleep(0.5)

        # 可选：重新检测验证
        if (i + 1) % 2 == 0:
            new_img = dev.screenshot()
            if new_img is not None:
                detected = detector.detect(new_img)
                logger.info(f"  验证: 检测到 {len(detected)} 颗棋子")

    # 总结
    logger.info("\n" + "=" * 60)
    logger.info("测试结果")
    logger.info("=" * 60)
    logger.info(f"成功落子: {success} 次")
    logger.info(f"最终棋子数: {len(placed)}")
    logger.info("=" * 60)


if __name__ == "__main__":
    main()
