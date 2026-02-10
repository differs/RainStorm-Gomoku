#!/usr/bin/env python3
"""
五子棋完整网络对战测试
与真实服务器进行完整的游戏流程
"""

import websocket
import json
import subprocess
import time
import threading
import os
from typing import Optional, Dict, List
from dataclasses import dataclass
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


class GomokuWebSocket:
    """游戏 WebSocket 客户端"""

    def __init__(self, server_url: str = "ws://192.168.1.188:8765/ws"):
        self.server_url = server_url
        self.ws: Optional[websocket.WebSocket] = None
        self.connected = False
        self.messages: List[Dict] = []
        self.player_id: Optional[str] = None
        self.game_id: Optional[str] = None
        self.your_color: Optional[str] = None
        self.opponent_id: Optional[str] = None

    def connect(self) -> bool:
        """连接到服务器"""
        try:
            logger.info(f"🔌 连接到服务器: {self.server_url}")
            self.ws = websocket.WebSocket()
            self.ws.connect(self.server_url)
            self.connected = True
            logger.info("✅ 连接成功!")
            return True
        except Exception as e:
            logger.error(f"❌ 连接失败: {e}")
            return False

    def close(self):
        """关闭连接"""
        if self.ws:
            self.ws.close()
        self.connected = False
        logger.info("🔌 连接已关闭")

    def send(self, msg_type: str, data: Dict = None) -> bool:
        """发送消息"""
        if not self.connected:
            logger.error("❌ 未连接")
            return False

        message = {"type": msg_type, **(data or {})}
        try:
            self.ws.send(json.dumps(message))
            logger.info(f"📤 发送 [{msg_type}]: {data or ''}")
            return True
        except Exception as e:
            logger.error(f"❌ 发送失败: {e}")
            return False

    def receive(self, timeout: float = 5.0) -> Optional[Dict]:
        """接收消息"""
        if not self.ws:
            return None

        import select

        readable, _, _ = select.select([self.ws.sock], [], [], timeout)
        if readable:
            try:
                message = self.ws.recv()
                if message:
                    return json.loads(message)
            except Exception as e:
                logger.error(f"❌ 接收失败: {e}")
        return None


class GomokuClient:
    """五子棋游戏客户端"""

    def __init__(self, server_url: str = "ws://192.168.1.188:8765/ws"):
        self.server_url = server_url
        self.ws = GomokuWebSocket(server_url)
        self.game_id: Optional[str] = None
        self.your_color: Optional[str] = None
        self.opponent_id: Optional[str] = None

    def handshake(self, player_key: str = None) -> bool:
        """握手"""
        import os

        key = player_key or os.urandom(32).hex()[:64]
        logger.info(f"🖐️ 握手...")
        return self.ws.send(
            "handshake",
            {"player_id": key, "player_key": key[:64] if len(key) > 64 else key},
        )

    def quick_match(self) -> bool:
        """快速匹配"""
        logger.info("🎮 发送快速匹配...")
        return self.ws.send("quick_match", {})

    def make_move(self, x: int, y: int) -> bool:
        """落子"""
        logger.info(f"♟️ 落子: ({x}, {y})")
        return self.ws.send("make_move", {"x": x, "y": y})

    def resign(self) -> bool:
        """认输"""
        logger.info("🏳️ 认输")
        return self.ws.send("resign", {})

    def cancel_match(self) -> bool:
        """取消匹配"""
        logger.info("❌ 取消匹配")
        return self.ws.send("cancel_match", {})


class NetworkGameTester:
    """网络对战测试器"""

    def __init__(self, server_url: str = "ws://192.168.1.188:8765/ws"):
        self.server_url = server_url
        self.client = GomokuClient(server_url)
        self.my_stones: set = set()
        self.opponent_stones: set = set()
        self.game_started = False

    def run_full_test(self, max_wait: int = 60) -> bool:
        """
        运行完整测试流程

        Returns:
            测试是否成功
        """
        logger.info("=" * 70)
        logger.info("五子棋完整网络对战测试")
        logger.info("=" * 70)

        # 1. 连接服务器
        logger.info("\n[步骤 1/5] 连接服务器...")
        if not self.client.ws.connect():
            logger.error("❌ 无法连接到服务器")
            return False
        logger.info("✅ 连接成功!")

        # 2. 握手
        logger.info("\n[步骤 2/5] 发送握手...")
        if not self.client.handshake():
            logger.error("❌ 握手失败")
            self.client.ws.close()
            return False

        # 等待握手响应
        response = self.client.ws.receive(timeout=5)
        if response and "player_id" in response:
            logger.info(f"✅ 握手成功! 玩家ID: {response['player_id'][:16]}...")
        else:
            logger.warning("⚠️ 未收到握手响应")

        # 3. 快速匹配
        logger.info("\n[步骤 3/5] 发送快速匹配...")
        if not self.client.quick_match():
            logger.error("❌ 发送匹配失败")
            self.client.ws.close()
            return False

        logger.info("⏳ 等待匹配 (最多 60 秒)...")

        # 4. 等待匹配
        matched = False
        for i in range(max_wait):
            response = self.client.ws.receive(timeout=1)
            if response:
                if response.get("type") == "game_started":
                    self.game_started = True
                    self.client.game_id = response.get("game_id")
                    self.client.your_color = response.get("your_color")
                    self.client.opponent_id = response.get("opponent_id")
                    matched = True
                    break

        if not matched:
            logger.error("❌ 匹配超时")
            self.client.cancel_match()
            self.client.ws.close()
            return False

        # 匹配成功
        logger.info("\n" + "=" * 70)
        logger.info("🎉 匹配成功! 游戏开始!")
        logger.info("=" * 70)
        logger.info(f"游戏ID: {self.client.game_id}")
        logger.info(f"我方颜色: {self.client.your_color}")
        logger.info(f"对手ID: {self.client.opponent_id}")

        # 5. 游戏循环
        logger.info("\n[步骤 4/5] 开始游戏...")
        if self.client.your_color == "black":
            logger.info("🔵 我方执黑，先手")
            self._my_turn()
        else:
            logger.info("⚪ 我方执白，后手")

        # 6. 对战循环
        moves = 0
        max_moves = 50

        for turn in range(max_moves):
            logger.info(f"\n--- 第 {turn + 1} 回合 ---")

            # 接收消息
            response = self.client.ws.receive(timeout=10)
            if response:
                if response.get("type") == "opponent_moved":
                    x, y = response.get("x", 0), response.get("y", 0)
                    logger.info(f"⚫ 对手落子: ({x}, {y})")
                    self.opponent_stones.add(Point(x, y))

                    # 我方落子
                    if self.client.your_color == "black" and (turn % 2 == 0):
                        pass  # 已处理
                    elif self.client.your_color == "white" and (turn % 2 == 1):
                        pass  # 已处理
                    else:
                        # 我方回合
                        if self._my_turn():
                            moves += 1
                        else:
                            break

                elif response.get("type") == "game_over":
                    outcome = response.get("outcome")
                    logger.info(f"\n🏆 游戏结束! 结果: {outcome}")
                    break

        # 7. 结束
        logger.info("\n[步骤 5/5] 清理...")
        self.client.resign()
        self.client.ws.close()

        logger.info("\n" + "=" * 70)
        logger.info("测试完成")
        logger.info("=" * 70)
        logger.info(f"游戏ID: {self.client.game_id}")
        logger.info(f"我方落子: {moves} 次")
        logger.info(f"我方颜色: {self.client.your_color}")
        logger.info("=" * 70)

        return True

    def _my_turn(self) -> bool:
        """我方回合落子"""
        # AI 简单策略：找第一个空位
        for y in range(15):
            for x in range(15):
                p = Point(x, y)
                if p not in self.my_stones and p not in self.opponent_stones:
                    self.my_stones.add(p)
                    return self.client.make_move(x, y)
        return False


def test_server_simple():
    """简单服务器连接测试"""
    logger.info("=" * 70)
    logger.info("服务器连接测试")
    logger.info("=" * 70)

    client = GomokuClient()

    # 连接
    if not client.ws.connect():
        logger.error("❌ 连接失败")
        return False

    # 握手
    client.handshake()
    response = client.ws.receive(timeout=5)
    if response:
        logger.info(f"✅ 收到响应: {response.get('type', 'unknown')}")
        if "player_id" in response:
            logger.info(f"   玩家ID: {response['player_id'][:16]}...")

    # 匹配
    client.quick_match()
    logger.info("⏳ 等待匹配 10 秒...")
    response = client.ws.receive(timeout=10)

    if response:
        if response.get("type") == "game_started":
            logger.info("✅ 匹配成功!")
            logger.info(f"   游戏ID: {response.get('game_id')}")
            logger.info(f"   颜色: {response.get('your_color')}")
            logger.info(f"   对手: {response.get('opponent_id')}")

            # 模拟落子
            logger.info("\n模拟落子...")
            client.make_move(7, 7)
            response = client.ws.receive(timeout=5)
            if response:
                logger.info(f"响应: {response.get('type', 'unknown')}")
        else:
            logger.info(f"消息: {response.get('type', 'unknown')}")
    else:
        logger.info("⏰ 超时，未收到匹配响应")

    client.ws.close()
    logger.info("\n测试完成")
    return True


def main():
    import argparse

    parser = argparse.ArgumentParser(description="五子棋网络对战测试")
    parser.add_argument(
        "-s", "--server", default="ws://192.168.1.188:8765/ws", help="游戏服务器地址"
    )
    parser.add_argument(
        "-m", "--mode", choices=["simple", "full"], default="simple", help="测试模式"
    )
    parser.add_argument(
        "-t", "--timeout", type=int, default=60, help="匹配等待超时(秒)"
    )
    args = parser.parse_args()

    if args.mode == "simple":
        test_server_simple()
    else:
        tester = NetworkGameTester(args.server)
        tester.run_full_test(args.timeout)


if __name__ == "__main__":
    main()
