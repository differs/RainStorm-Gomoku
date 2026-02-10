#!/usr/bin/env python3
"""
五子棋网络匹配测试
测试与游戏服务器的连接和匹配功能
"""

import websocket
import json
import subprocess
import time
import threading
from typing import Optional, Dict, List
from dataclasses import dataclass
from datetime import datetime
import logging
import sys

logging.basicConfig(
    level=logging.INFO, format="%(asctime)s - %(levelname)s - %(message)s"
)
logger = logging.getLogger(__name__)


@dataclass
class GameMessage:
    """游戏消息"""

    type: str
    data: Dict


class GomokuServerTest:
    """游戏服务器测试"""

    def __init__(self, server_url: str = "ws://192.168.1.188:8765/ws"):
        self.server_url = server_url
        self.ws: Optional[websocket.WebSocket] = None
        self.connected = False
        self.messages: List[Dict] = []
        self.player_id: Optional[str] = None
        self.game_id: Optional[str] = None

    def connect(self) -> bool:
        """连接到服务器"""
        logger.info(f"连接到服务器: {self.server_url}")

        try:
            self.ws = websocket.WebSocket()
            self.ws.connect(self.server_url)
            self.connected = True
            logger.info("✅ 连接成功!")

            # 启动消息监听
            self._start_listener()

            return True
        except Exception as e:
            logger.error(f"❌ 连接失败: {e}")
            self.connected = False
            return False

    def _start_listener(self):
        """启动消息监听线程"""

        def listen():
            try:
                while self.connected:
                    message = self.ws.recv()
                    if message:
                        data = json.loads(message)
                        self.messages.append(data)
                        self._handle_message(data)
            except Exception as e:
                if self.connected:
                    logger.debug(f"监听: {e}")

        thread = threading.Thread(target=listen, daemon=True)
        thread.start()

    def _handle_message(self, data: Dict):
        """处理接收到的消息"""
        msg_type = data.get("type", "")

        if "player_id" in data:
            self.player_id = data["player_id"]
            logger.info(f"📝 收到玩家ID: {self.player_id}")

        elif msg_type == "game_started":
            self.game_id = data.get("game_id")
            logger.info(f"🎮 游戏开始! ID: {self.game_id}")
            logger.info(f"   执子: {data.get('your_color', 'unknown')}")
            logger.info(f"   对手: {data.get('opponent_id', 'unknown')}")

        elif msg_type == "opponent_moved":
            x, y = data.get("x", 0), data.get("y", 0)
            logger.info(f"♟️  对手落子: ({x}, {y})")

        elif msg_type == "game_over":
            outcome = data.get("outcome", "unknown")
            logger.info(f"🏆 游戏结束! 结果: {outcome}")

        else:
            logger.info(f"📨 消息: {msg_type}")

    def send_message(self, msg_type: str, data: Dict = None):
        """发送消息到服务器"""
        if not self.connected or not self.ws:
            logger.error("未连接到服务器")
            return False

        message = {"type": msg_type, **(data or {})}
        try:
            self.ws.send(json.dumps(message))
            logger.info(f"📤 发送: {msg_type}")
            return True
        except Exception as e:
            logger.error(f"发送失败: {e}")
            return False

    def handshake(self, public_key: str) -> bool:
        """握手"""
        return self.send_message(
            "handshake",
            {
                "player_id": public_key,
                "player_key": public_key[:64] if len(public_key) > 64 else public_key,
            },
        )

    def quick_match(self) -> bool:
        """快速匹配"""
        return self.send_message("quick_match", {})

    def make_move(self, x: int, y: int) -> bool:
        """落子"""
        return self.send_message("make_move", {"x": x, "y": y})

    def resign(self) -> bool:
        """认输"""
        return self.send_message("resign", {})

    def cancel_match(self) -> bool:
        """取消匹配"""
        return self.send_message("cancel_match", {})

    def disconnect(self):
        """断开连接"""
        self.connected = False
        if self.ws:
            self.ws.close()
        logger.info("已断开连接")


class DeviceController:
    """设备控制器 - 用于在设备上触发匹配"""

    def __init__(self, device_id: str = None):
        self.device_id = device_id
        self.cmd = ["adb"]
        if device_id:
            self.cmd = ["adb", "-s", device_id]

    def run(self, args: List[str]) -> subprocess.CompletedProcess:
        return subprocess.run(self.cmd + args, capture_output=True, text=True)

    def tap(self, x: int, y: int):
        """点击"""
        self.run(["shell", "input", "tap", str(x), str(y)])

    def get_resolution(self) -> (int, int):
        """获取分辨率"""
        result = self.run(["shell", "wm", "size"])
        if "Physical" in result.stdout:
            w, h = map(int, result.stdout.split("Physical size: ")[1].split("x"))
            return w, h
        return 1080, 1920


def test_server_connection():
    """测试服务器连接"""
    logger.info("=" * 70)
    logger.info("五子棋网络匹配测试")
    logger.info("=" * 70)

    server = GomokuServerTest()

    # 1. 测试服务器连接
    logger.info("\n[1/4] 测试服务器连接...")
    if not server.connect():
        logger.error("❌ 无法连接到服务器")
        return False

    # 2. 生成测试密钥 (简化版)
    import os

    test_key = os.urandom(32).hex()[:64]
    logger.info(f"测试密钥: {test_key[:16]}...")

    # 3. 握手
    logger.info("\n[2/4] 发送握手...")
    if not server.handshake(test_key):
        logger.error("❌ 握手失败")
        server.disconnect()
        return False
    logger.info("✅ 握手成功!")

    # 4. 发送快速匹配
    logger.info("\n[3/4] 发送快速匹配...")
    if not server.quick_match():
        logger.error("❌ 发送匹配失败")
        server.disconnect()
        return False
    logger.info("✅ 匹配请求已发送!")

    # 5. 等待匹配结果
    logger.info("\n[4/4] 等待匹配结果...")
    logger.info("等待 10 秒...")
    time.sleep(10)

    # 检查是否收到游戏开始消息
    game_started = any(msg.get("type") == "game_started" for msg in server.messages)
    if game_started:
        logger.info("✅ 收到游戏开始消息!")
    else:
        logger.warning("⚠️ 未收到游戏开始消息 (可能还在排队)")

    # 6. 断开连接
    server.disconnect()

    # 总结
    logger.info("\n" + "=" * 70)
    logger.info("测试结果")
    logger.info("=" * 70)
    logger.info(f"连接测试: {'✅ 通过' if server.connected else '❌ 失败'}")
    logger.info(f"握手测试: {'✅ 通过' if server.player_id else '❌ 失败'}")
    logger.info(f"匹配测试: {'✅ 发送成功' if server.quick_match() else '❌ 发送失败'}")
    logger.info(f"收到消息数: {len(server.messages)}")
    logger.info("=" * 70)

    return True


def test_full_matchmaking_flow():
    """完整匹配流程测试"""
    logger.info("=" * 70)
    logger.info("完整匹配流程测试")
    logger.info("=" * 70)

    server = GomokuServerTest()

    # 连接
    if not server.connect():
        logger.error("连接失败")
        return False

    # 握手
    import os

    test_key = os.urandom(32).hex()[:64]
    server.handshake(test_key)
    time.sleep(0.5)

    # 匹配
    logger.info("\n开始匹配...")
    server.quick_match()

    # 等待并检查消息
    logger.info("等待匹配结果...")
    for i in range(20):  # 等待 20 秒
        time.sleep(1)

        # 检查是否有游戏开始消息
        for msg in server.messages:
            if msg.get("type") == "game_started":
                logger.info("\n🎉 匹配成功! 游戏开始!")
                logger.info(f"游戏ID: {msg.get('game_id')}")
                logger.info(f"执子: {msg.get('your_color')}")
                logger.info(f"对手: {msg.get('opponent_id')}")

                # 模拟落子
                logger.info("\n模拟AI落子...")
                server.make_move(7, 7)
                time.sleep(1)

                # 检查是否收到对手消息
                opponent_moves = [
                    m for m in server.messages if m.get("type") == "opponent_moved"
                ]
                if opponent_moves:
                    logger.info(f"✅ 收到对手落子: {len(opponent_moves)} 次")
                else:
                    logger.info("⏳ 等待对手落子...")

                server.disconnect()
                return True

        logger.info(f"等待中... ({i + 1}/20)")

    logger.info("⏰ 超时，未能匹配到对手")
    server.disconnect()
    return False


def main():
    import argparse

    parser = argparse.ArgumentParser(description="五子棋网络匹配测试")
    parser.add_argument(
        "-s", "--server", default="ws://192.168.1.188:8765/ws", help="游戏服务器地址"
    )
    parser.add_argument(
        "-m", "--mode", choices=["connect", "full"], default="connect", help="测试模式"
    )
    args = parser.parse_args()

    # 设置服务器地址
    import gomoku_matchmaking_test

    gomoku_matchmaking_test.GomokuServerTest.server_url = args.server

    if args.mode == "connect":
        test_server_connection()
    else:
        test_full_matchmaking_flow()


if __name__ == "__main__":
    main()
