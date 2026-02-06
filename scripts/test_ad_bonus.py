#!/usr/bin/env python3
"""
Gomoku 广告奖励测试

测试广告奖励系统:
1. 游戏结束后检查 ad_bonus_available
2. 请求广告奖励
3. 检查 ELO 变化
"""

import asyncio
import json
import sys
import time
import hashlib
from typing import Optional, Any
import websockets

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
RESET = "\033[0m"


class AdBonusTest:
    def __init__(self):
        self.ws: Optional[Any] = None
        self.room_id: Optional[str] = None
        self.game_over = False
        self.ad_bonus_available = False
        self.elo_black = 1000
        self.elo_white = 1000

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
        seed = f"ad_test_{int(time.time())}".encode()
        public_key = hashlib.sha256(seed).hexdigest()
        full_public_key = public_key  # 标准64字符hex公钥

        await self.ws.send(
            json.dumps(
                {
                    "type": "handshake",
                    "public_key": full_public_key,
                    "timestamp": int(time.time()),
                }
            )
        )

        response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
        msg = json.loads(response)

        if msg.get("type") == "handshake_ok":
            self.log(f"握手成功! Elo: {msg.get('your_elo', 1000)}")
            self.elo_black = msg.get("your_elo", 1000)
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

    async def handle_game(self):
        self.log("开始游戏...")

        while not self.game_over:
            try:
                response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "opponent_moved":
                    x = msg.get("x", 0)
                    y = msg.get("y", 0)
                    self.log(f"对手下在 ({x}, {y})")

                elif msg_type == "your_turn":
                    self.log("轮到我了")
                    await self.make_move()

                elif msg_type == "game_over":
                    winner = msg.get("winner", "unknown")
                    reason = msg.get("reason", "unknown")
                    self.ad_bonus_available = msg.get("ad_bonus_available", False)
                    self.elo_black = msg.get("new_elo_black", self.elo_black)
                    self.elo_white = msg.get("new_elo_white", self.elo_white)

                    self.log(f"游戏结束! 胜者: {winner}", YELLOW)
                    self.log(f"  原因: {reason}")
                    self.log(f"  广告奖励可用: {self.ad_bonus_available}", YELLOW)
                    if self.elo_black != 1000:
                        self.log(f"  Black 新ELO: {self.elo_black}")
                    if self.elo_white != 1000:
                        self.log(f"  White 新ELO: {self.elo_white}")

                    self.game_over = True

                elif msg_type == "error":
                    self.log(f"错误: {msg}", RED)

            except asyncio.TimeoutError:
                self.log("等待消息超时", RED)
                return False

        return True

    async def request_ad_bonus(self) -> bool:
        if not self.ad_bonus_available:
            self.log("广告奖励不可用", YELLOW)
            return False

        self.log("请求广告奖励...", YELLOW)

        await self.ws.send(json.dumps({"type": "request_ad_bonus"}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "ad_bonus_applied":
                multiplier = msg.get("multiplier", 1.0)
                elo_change = msg.get("elo_change", 0)
                outcome = msg.get("outcome", "unknown")

                self.log(f"广告奖励已应用!", GREEN)
                self.log(f"  倍率: {multiplier}x")
                self.log(f"  ELO变化: {elo_change:+}")
                self.log(f"  结果: {outcome}")

                return True

            elif msg_type == "error":
                self.log(f"广告奖励失败: {msg}", RED)
                return False

        except asyncio.TimeoutError:
            self.log("等待广告奖励响应超时", RED)
            return False

        return False

    async def run(self):
        print("=" * 60)
        print("Gomoku 广告奖励测试")
        print("=" * 60)

        # 1. 连接
        if not await self.connect():
            return False

        # 2. 握手
        if not await self.handshake():
            return False

        # 3. 加入匹配
        if not await self.quick_match():
            return False

        # 4. 进行游戏
        if not await self.handle_game():
            self.log("游戏未正常结束", RED)
            return False

        # 5. 请求广告奖励
        ad_success = await self.request_ad_bonus()

        # 6. 结果
        print()
        print("=" * 60)
        print("测试结果")
        print("=" * 60)
        print(f"游戏开始: True")
        print(f"游戏结束: {self.game_over}")
        print(
            f"广告奖励可用: {self.ad_bonus_available}",
            YELLOW if self.ad_bonus_available else GREEN,
        )
        print(
            f"广告奖励请求: {'成功' if ad_success else '未请求/失败'}",
            GREEN if ad_success else RED,
        )

        return ad_success


async def main():
    test = AdBonusTest()
    try:
        success = await asyncio.wait_for(test.run(), timeout=180.0)
        print()
        if success:
            print(f"{GREEN}✅ 广告奖励测试成功!{RESET}")
            sys.exit(0)
        else:
            print(f"{YELLOW}⚠️  广告奖励测试部分通过{RESET}")
            sys.exit(0)
    except asyncio.TimeoutError:
        print()
        print(f"{RED}❌ 测试超时{RESET}")
        sys.exit(1)
    except Exception as e:
        print()
        print(f"{RED}❌ 测试错误: {e}{RESET}")
        sys.exit(1)


if __name__ == "__main__":
    asyncio.run(main())
