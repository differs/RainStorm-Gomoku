#!/usr/bin/env python3
"""
五子棋游戏测试 - YOLOv8 视觉分析器
使用 YOLOv8 检测棋盘、棋子并验证游戏状态
"""

import cv2
import numpy as np
from pathlib import Path
from dataclasses import dataclass
from typing import List, Optional, Tuple
import argparse
import logging
import sys
from datetime import datetime

# 配置日志
logging.basicConfig(
    level=logging.INFO, format="%(asctime)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)


@dataclass
class DetectedStone:
    """检测到的棋子"""

    x: int
    y: int
    confidence: float
    stone_type: str  # 'black' or 'white'


@dataclass
class BoardAnalysis:
    """棋盘分析结果"""

    board_detected: bool
    black_count: int
    white_count: int
    total_stones: int
    current_turn: str
    confidence: float
    grid_lines_detected: bool
    error: Optional[str] = None


class GomokuBoardAnalyzer:
    """五子棋棋盘分析器"""

    def __init__(self, model_path: str = None):
        """
        初始化分析器

        Args:
            model_path: YOLOv8 模型路径，如果为 None 则使用 OpenCV 基础分析
        """
        self.model = None
        self.class_names = {0: "black_stone", 1: "white_stone", 2: "board"}

        if model_path and Path(model_path).exists():
            try:
                from ultralytics import YOLO

                self.model = YOLO(model_path)
                logger.info(f"YOLOv8 model loaded from {model_path}")
            except ImportError:
                logger.warning("Ultralytics not installed, using OpenCV fallback")
        else:
            logger.info("Using OpenCV-based analysis")

    def analyze(self, image_path: str, save_debug: bool = False) -> BoardAnalysis:
        """
        分析棋盘截图

        Args:
            image_path: 截图路径
            save_debug: 是否保存调试图像

        Returns:
            BoardAnalysis: 分析结果
        """
        try:
            image = cv2.imread(image_path)
            if image is None:
                return BoardAnalysis(
                    board_detected=False,
                    black_count=0,
                    white_count=0,
                    total_stones=0,
                    current_turn="unknown",
                    confidence=0.0,
                    grid_lines_detected=False,
                    error=f"Failed to load image: {image_path}",
                )

            # 如果有 YOLOv8 模型，使用模型检测
            if self.model:
                return self._analyze_with_yolo(image, save_debug)
            else:
                # 使用 OpenCV 分析
                return self._analyze_with_opencv(image, save_debug)

        except Exception as e:
            logger.error(f"Analysis failed: {e}")
            return BoardAnalysis(
                board_detected=False,
                black_count=0,
                white_count=0,
                total_stones=0,
                current_turn="unknown",
                confidence=0.0,
                grid_lines_detected=False,
                error=str(e),
            )

    def _analyze_with_yolo(self, image, save_debug: bool) -> BoardAnalysis:
        """使用 YOLOv8 分析"""
        results = self.model(image, conf=0.5, iou=0.45)

        black_stones = []
        white_stones = []
        board_detected = False

        for result in results:
            for box in result.boxes:
                cls = int(box.cls)
                conf = float(box.conf)
                xyxy = box.xyxy[0].cpu().numpy()

                center_x = int((xyxy[0] + xyxy[2]) / 2)
                center_y = int((xyxy[1] + xyxy[3]) / 2)

                if cls == 0:  # black_stone
                    black_stones.append(
                        DetectedStone(center_x, center_y, conf, "black")
                    )
                elif cls == 1:  # white_stone
                    white_stones.append(
                        DetectedStone(center_x, center_y, conf, "white")
                    )
                elif cls == 2:  # board
                    board_detected = True

        total = len(black_stones) + len(white_stones)
        current_turn = self._calculate_turn(len(black_stones), len(white_stones))

        # 保存调试图像
        if save_debug:
            debug_image = self._draw_results(
                image, black_stones, white_stones, board_detected
            )
            cv2.imwrite("debug_analysis.jpg", debug_image)

        return BoardAnalysis(
            board_detected=board_detected,
            black_count=len(black_stones),
            white_count=len(white_stones),
            total_stones=total,
            current_turn=current_turn,
            confidence=max(len(black_stones), len(white_stones)) / 225
            if total > 0
            else 0.0,
            grid_lines_detected=False,  # YOLO 不检测网格线
        )

    def _analyze_with_opencv(self, image, save_debug: bool) -> BoardAnalysis:
        """使用 OpenCV 分析"""
        # 预处理
        gray = cv2.cvtColor(image, cv2.COLOR_BGR2GRAY)
        gray = cv2.GaussianBlur(gray, (5, 5), 0)

        # 检测网格线
        edges = cv2.Canny(gray, 50, 150)
        lines = cv2.HoughLinesP(
            edges, 1, np.pi / 180, threshold=100, minLineLength=50, maxGap=20
        )

        grid_detected = lines is not None and len(lines) > 50

        # 检测棋子
        circles = cv2.HoughCircles(
            gray,
            cv2.HOUGH_GRADIENT,
            dp=1.2,
            minDist=40,
            param1=50,
            param2=30,
            minRadius=20,
            maxRadius=50,
        )

        black_stones = []
        white_stones = []

        if circles is not None:
            circles = np.round(circles[0, :]).astype("int")

            for x, y, r in circles:
                # 获取棋子区域的平均颜色
                mask = np.zeros(gray.shape, np.uint8)
                cv2.circle(mask, (x, y), r, 255, -1)
                mean_val = cv2.mean(gray, mask=mask)

                # 颜色判断
                stone_type = "white" if mean_val[0] > 128 else "black"

                stone = DetectedStone(x, y, 0.9, stone_type)
                if stone_type == "black":
                    black_stones.append(stone)
                else:
                    white_stones.append(stone)

        total = len(black_stones) + len(white_stones)
        current_turn = self._calculate_turn(len(black_stones), len(white_stones))

        # 保存调试图像
        if save_debug:
            debug_image = self._draw_results(
                image, black_stones, white_stones, grid_detected
            )
            cv2.imwrite("debug_analysis.jpg", debug_image)

        return BoardAnalysis(
            board_detected=True,  # 假设棋盘区域
            black_count=len(black_stones),
            white_count=len(white_stones),
            total_stones=total,
            current_turn=current_turn,
            confidence=self._calculate_confidence(black_stones, white_stones),
            grid_lines_detected=grid_detected,
        )

    def _calculate_turn(self, black_count: int, white_count: int) -> str:
        """计算当前回合"""
        if black_count == white_count:
            return "black"
        elif black_count > white_count:
            return "white"
        else:
            return "black"

    def _calculate_confidence(self, black_stones: List, white_stones: List) -> float:
        """计算置信度"""
        total = len(black_stones) + len(white_stones)
        if total == 0:
            return 0.5
        elif total <= 5:
            return 0.7
        elif total <= 20:
            return 0.8
        elif total <= 50:
            return 0.9
        else:
            return 0.95

    def _draw_results(
        self, image, black_stones: List, white_stones: List, board_detected: bool
    ):
        """绘制检测结果"""
        result = image.copy()

        # 绘制黑子
        for stone in black_stones:
            cv2.circle(result, (stone.x, stone.y), 25, (0, 0, 0), 2)
            cv2.putText(
                result,
                "B",
                (stone.x - 10, stone.y + 5),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.5,
                (0, 0, 0),
                2,
            )

        # 绘制白子
        for stone in white_stones:
            cv2.circle(result, (stone.x, stone.y), 25, (255, 255, 255), 2)
            cv2.putText(
                result,
                "W",
                (stone.x - 10, stone.y + 5),
                cv2.FONT_HERSHEY_SIMPLEX,
                0.5,
                (255, 255, 255),
                2,
            )

        # 绘制统计信息
        info = f"Black: {len(black_stones)}, White: {len(white_stones)}"
        cv2.putText(result, info, (10, 30), cv2.FONT_HERSHEY_SIMPLEX, 1, (0, 255, 0), 2)

        return result


def compare_results(expected: BoardAnalysis, actual: BoardAnalysis) -> Tuple[bool, str]:
    """
    比较预期和实际的棋盘状态

    Args:
        expected: 预期状态
        actual: 实际检测状态

    Returns:
        (是否通过, 消息)
    """
    # 检查棋子数量差异
    black_diff = abs(expected.black_count - actual.black_count)
    white_diff = abs(expected.white_count - actual.white_count)

    if black_diff > 1:
        return (
            False,
            f"Black stone count mismatch: expected {expected.black_count}, got {actual.black_count}",
        )

    if white_diff > 1:
        return (
            False,
            f"White stone count mismatch: expected {expected.white_count}, got {actual.white_count}",
        )

    # 检查总数差异
    total_diff = abs(expected.total_stones - actual.total_stones)
    if total_diff > 1:
        return (
            False,
            f"Total stone count mismatch: expected {expected.total_stones}, got {actual.total_stones}",
        )

    return True, "Stone counts match within tolerance"


def main():
    """主函数"""
    parser = argparse.ArgumentParser(description="Gomoku Board Analyzer")
    parser.add_argument("image", help="Path to screenshot")
    parser.add_argument("--model", "-m", help="Path to YOLOv8 model", default=None)
    parser.add_argument(
        "--expected-black",
        "-eb",
        type=int,
        default=None,
        help="Expected black stone count",
    )
    parser.add_argument(
        "--expected-white",
        "-ew",
        type=int,
        default=None,
        help="Expected white stone count",
    )
    parser.add_argument(
        "--save-debug", "-d", action="store_true", help="Save debug image"
    )
    parser.add_argument("--verbose", "-v", action="store_true", help="Verbose output")

    args = parser.parse_args()

    if args.verbose:
        logging.getLogger().setLevel(logging.DEBUG)

    # 分析
    analyzer = GomokuBoardAnalyzer(args.model)
    result = analyzer.analyze(args.image, args.save_debug)

    # 输出结果
    print("\n" + "=" * 50)
    print("GOMOKU BOARD ANALYSIS RESULT")
    print("=" * 50)
    print(f"Board Detected:    {result.board_detected}")
    print(f"Grid Lines:        {result.grid_lines_detected}")
    print(f"Black Stones:      {result.black_count}")
    print(f"White Stones:      {result.white_count}")
    print(f"Total Stones:      {result.total_stones}")
    print(f"Current Turn:      {result.current_turn}")
    print(f"Confidence:        {result.confidence:.2%}")
    if result.error:
        print(f"Error:             {result.error}")
    print("=" * 50 + "\n")

    # 验证
    if args.expected_black is not None and args.expected_white is not None:
        expected = BoardAnalysis(
            board_detected=True,
            black_count=args.expected_black,
            white_count=args.expected_white,
            total_stones=args.expected_black + args.expected_white,
            current_turn="black"
            if args.expected_black <= args.expected_white
            else "white",
            confidence=1.0,
            grid_lines_detected=True,
        )

        passed, message = compare_results(expected, result)
        print(f"Verification: {'PASSED' if passed else 'FAILED'}")
        print(f"Message: {message}\n")

        if not passed:
            sys.exit(1)

    return 0


if __name__ == "__main__":
    sys.exit(main())
