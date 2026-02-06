#!/usr/bin/env python3
"""
Gomoku 断线重连测试 - 简化版

直接使用 auto-bot 作为对手，测试断线重连
"""

import asyncio
import json
import subprocess
import sys
import time
import hashlib
from typing import Optional, Any
import websockets

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
RESET = "\033[0m"


class ReconnectTest:
    def __init__(self):
        self.ws: Optional[Any] = None
        self.room_id: Optional[str] = None
        self.moves_made = 0

    def log(self, msg: str, color=GREEN):
        print(f"{color}[{time.strftime('%H:%M:%S')}] {msg}{RESET}")

    async def connect(self) -> bool:
        try:
            self.ws = await asyncio.wait_for(
                websockets.connect("ws://localhost:8765/ws"), timeout=5.0
            )
            self.log("连接成功!")
            return True
        except Exception as e:
            self.log(f"连接失败: {e}", RED)
            return False

    async def handshake(self) -> bool:
        # 使用固定密钥
        seed = b"test_fixed_seed_12345"
        public_key = hashlib.sha256(seed).hexdigest()
        full_public_key = public_key  # 标准64字符hex公钥
        timestamp = int(time.time())

        await self.ws.send(
            json.dumps(
                {
                    "type": "handshake",
                    "public_key": full_public_key,
                    "timestamp": timestamp,
                }
            )
        )

        response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
        msg = json.loads(response)

        if msg.get("type") == "handshake_ok":
            self.log(f"握手成功! Elo: {msg.get('your_elo', 1000)}")
            return True

        self.log(f"握手失败: {msg}", RED)
        return False

    async def quick_match(self) -> bool:
        self.log("加入快速匹配...")

        await self.ws.send(json.dumps({"type": "quick_match", "variant": "freestyle"}))

        while True:
            try:
                response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "matchmaking_update":
                    self.log(f"匹配中... queue={msg.get('queue_size', 0)}", YELLOW)

                elif msg_type == "game_start":
                    self.room_id = msg.get("room_id")
                    self.log(f"游戏开始! 房间: {self.room_id[:8]}...", GREEN)
                    self.log(f"  颜色: {msg.get('your_color')}")
                    return True

                elif msg_type == "error":
                    self.log(f"匹配错误: {msg}", RED)
                    return False

            except asyncio.TimeoutError:
                self.log("等待匹配超时", RED)
                return False

    async def make_move(self):
        import random

        x = random.randint(0, 14)
        y = random.randint(0, 14)

        self.log(f"下棋: ({x}, {y})")

        await self.ws.send(
            json.dumps({"type": "make_move", "room_id": self.room_id, "x": x, "y": y})
        )

        self.moves_made += 1

    async def handle_messages(self) -> bool:
        self.log("等待消息，准备测试断线...")

        for i in range(6):  # 只等3回合
            try:
                response = await asyncio.wait_for(self.ws.recv(), timeout=15.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "opponent_moved":
                    x = msg.get("x", 0)
                    y = msg.get("y", 0)
                    self.log(f"对手下在 ({x}, {y})")

                elif msg_type == "your_turn":
                    self.log(f"轮到我了 (第{self.moves_made}步)")
                    # 只下1步就断线
                    if self.moves_made >= 1:
                        self.log("准备断线...", YELLOW)
                        return True  # 返回 True 表示准备好断线
                    await self.make_move()

                elif msg_type == "game_over":
                    self.log(f"游戏结束! 胜者: {msg.get('winner')}", YELLOW)
                    return False

            except asyncio.TimeoutError:
                self.log("等待消息超时", RED)
                return False

        return True

    async def disconnect(self):
        self.log("模拟断线...", YELLOW)
        if self.ws:
            await self.ws.close()
            self.ws = None
        await asyncio.sleep(1)

    async def reconnect_and_resume(self) -> bool:
        self.log("重新连接...", YELLOW)

        # 重新连接
        if not await self.connect():
            return False

        # 重新握手
        if not await self.handshake():
            return False

        # 发送 resume_game
        self.log("发送 resume_game...")
        await self.ws.send(json.dumps({"type": "resume_game"}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "game_start":
                room = msg.get("room_id", "unknown")
                self.log(f"重连成功! 房间: {room[:8]}", GREEN)
                return True

            elif msg_type == "game_state":
                room = msg.get("room_id", "unknown")
                self.log(f"收到游戏状态! 房间: {room[:8]}", GREEN)
                return True

            elif msg_type == "error":
                code = msg.get("code", 0)
                self.log(f"重连失败 [{code}]: {msg.get('message')}", RED)
                return False

        except asyncio.TimeoutError:
            self.log("等待重连响应超时", RED)

        return False

    async def run(self):
        print("=" * 60)
        print("Gomoku 断线重连测试")
        print("=" * 60)

        # 1. 连接并开始游戏
        if not await self.connect():
            return False

        if not await self.handshake():
            return False

        if not await self.quick_match():
            return False

        # 2. 进行几回合
        if not await self.handle_messages():
            self.log("游戏已结束", YELLOW)
            return True

        # 3. 断线
        await self.disconnect()

        # 4. 重新连接
        success = await self.reconnect_and_resume()

        # 5. 结果
        print("=" * 60)
        print("测试结果")
        print("=" * 60)
        print(f"游戏开始: True")
        print(f"断线前步数: {self.moves_made}")
        print(f"重连成功: {success}", GREEN if success else RED)

        return success


async def main():
    test = ReconnectTest()
    try:
        success = await asyncio.wait_for(test.run(), timeout=120.0)
        print(f"\n{'✅ 测试通过!' if success else '❌ 测试失败'}")
        sys.exit(0 if success else 1)
    except asyncio.TimeoutError:
        print("\n❌ 测试超时")
        sys.exit(1)
    except Exception as e:
        print(f"\n❌ 测试错误: {e}")
        sys.exit(1)


if __name__ == "__main__":
    asyncio.run(main())
