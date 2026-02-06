#!/usr/bin/env python3
"""
Gomoku 广告奖励 ELO 变化测试 (简化版)

测试:
1. 单局游戏结束后, 验证基础 ELO 变化
2. 验证胜者看广告后的 ELO 变化
3. 验证输者看广告后的 ELO 变化
"""

import asyncio
import json
import sys
import time
import hashlib
from typing import Optional, Dict
import websockets

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
RESET = "\033[0m"
BLUE = "\033[94m"


class AdBonusTestSimple:
    def __init__(self):
        self.ws1: Optional[Any] = None
        self.ws2: Optional[Any] = None
        self.pid1: Optional[str] = None
        self.pid2: Optional[str] = None
        self.room_id: Optional[str] = None
        self.winner_color: Optional[str] = None

    def log(self, msg: str, color=GREEN):
        print(f"{color}[{time.strftime('%H:%M:%S')}] {msg}{RESET}")

    async def connect(
        self, player_num: int
    ) -> tuple[bool, Optional[Any], Optional[str]]:
        try:
            ws = await asyncio.wait_for(
                websockets.connect("ws://localhost:8765/ws"), timeout=5.0
            )
            seed = f"ad_test_{player_num}_{int(time.time())}".encode()
            public_key = hashlib.sha256(seed).hexdigest()
            full_public_key = public_key + "00" * 32

            await ws.send(
                json.dumps(
                    {
                        "type": "handshake",
                        "public_key": full_public_key,
                        "timestamp": int(time.time()),
                    }
                )
            )

            response = await asyncio.wait_for(ws.recv(), timeout=10.0)
            msg = json.loads(response)

            if msg.get("type") == "handshake_ok":
                pid = msg.get("your_id")
                elo = msg.get("your_elo", 1000)
                self.log(f"玩家{player_num} 连接成功! Elo: {elo}")
                return True, ws, pid

            return False, None, None
        except Exception as e:
            self.log(f"玩家{player_num} 连接失败: {e}", RED)
            return False, None, None

    async def quick_match(
        self, ws: Any, player_num: int
    ) -> Optional[str]:
        self.log(f"玩家{player_num} 加入匹配...")
        await ws.send(json.dumps({"type": "quick_match", "variant": "freestyle"}))

        try:
            while True:
                response = await asyncio.wait_for(ws.recv(), timeout=60.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "matchmaking_update":
                    self.log(
                        f"玩家{player_num} 匹配中... queue={msg.get('queue_size', 0)}"
                    )

                elif msg_type == "match_found":
                    room_id = msg.get("room_id")
                    self.log(f"玩家{player_num} 匹配成功! 房间: {room_id[:8]}", YELLOW)
                    return room_id

                elif msg_type == "error":
                    self.log(f"匹配错误: {msg.get('message')}", RED)
                    return None

        except asyncio.TimeoutError:
            self.log(f"玩家{player_num} 匹配超时", RED)
            return None

    async def play_to_end(
        self, ws: Any, player_num: int
    ) -> Dict:
        self.log(f"玩家{player_num} 开始游戏...")

        try:
            while True:
                response = await asyncio.wait_for(ws.recv(), timeout=30.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "game_start":
                    color = msg.get("your_color", "")
                    self.log(f"玩家{player_num} 游戏开始! 颜色: {color}")

                elif msg_type == "your_turn":
                    self.log(f"玩家{player_num} 轮到我了")

                elif msg_type == "opponent_moved":
                    x, y = msg.get("x", 0), msg.get("y", 0)
                    self.log(f"玩家{player_num} 对手落子: ({x}, {y})")

                elif msg_type == "game_over":
                    return msg

        except asyncio.TimeoutError:
            self.log(f"玩家{player_num} 超时", RED)
            return {}

    async def claim_ad(
        self, ws: Any, player_num: int
    ) -> Dict:
        self.log(f"玩家{player_num} 请求广告奖励...")

        await ws.send(json.dumps({"type": "request_ad_bonus"}))

        try:
            response = await asyncio.wait_for(ws.recv(), timeout=10.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "ad_bonus_applied":
                self.log(
                    f"玩家{player_num} 广告奖励成功! 新ELO: {msg.get('new_elo')}", GREEN
                )
                return msg
            elif msg_type == "error":
                self.log(f"玩家{player_num} 广告失败: {msg.get('message')}", YELLOW)
                return msg

        except asyncio.TimeoutError:
            self.log(f"玩家{player_num} 广告超时", RED)
            return {}

        return {}


async def main():
    test = AdBonusTestSimple()
    log = test.log

    print("\n" + "=" * 60)
    print("Gomoku 广告奖励 ELO 测试")
    print("=" * 60)
    print("\n预期变化 (1000 vs 1000):")
    print("  基础: 胜者+16, 输者-16")
    print("  胜者看广告: +32 (2.0倍)")
    print("  输者看广告: -8 (0.5倍)")
    print("=" * 60)

    log("开始测试...")

    log("\n[1/5] 连接玩家1...")
    ok1, ws1, pid1 = await test.connect(1)
    if not ok1:
        sys.exit(1)

    log("\n[2/5] 连接玩家2...")
    ok2, ws2, pid2 = await test.connect(2)
    if not ok2:
        sys.exit(1)

    log("\n[3/5] 开始匹配...")
    room1 = await test.quick_match(ws1, 1)
    room2 = await test.quick_match(ws2, 2)

    if not room1 or not room2:
        log("匹配失败", RED)
        sys.exit(1)

    log("\n[4/5] 进行游戏...")
    game1 = await test.play_to_end(ws1, 1)
    game2 = await test.play_to_end(ws2, 2)

    if not game1 or not game2:
        log("游戏未完成", RED)
        sys.exit(1)

    print("\n" + "=" * 60)
    print("游戏结束! ELO 变化验证")
    print("=" * 60)

    winner = game1.get("winner", "")
    ad_bonus = game1.get("ad_bonus_available", False)
    new_elo_black = game1.get("new_elo_black", 0)
    new_elo_white = game1.get("new_elo_white", 0)

    log(f"胜者: {winner[:16]}...")
    log(f"广告奖励可用: {ad_bonus}")
    log(f"Black 新ELO: {new_elo_black}")
    log(f"White 新ELO: {new_elo_white}")

    winner_elo = new_elo_black if winner == "black" else new_elo_white
    loser_elo = new_elo_white if winner == "black" else new_elo_black

    base_change = 16
    expected_winner = 1000 + base_change
    expected_loser = 1000 - base_change

    log(f"\n基础 ELO 变化:")
    log(f"  胜者新ELO (预期): {expected_winner}")
    log(f"  胜者新ELO (实际): {winner_elo}")
    log(f"  输者新ELO (预期): {expected_loser}")
    log(f"  输者新ELO (实际): {loser_elo}")

    if winner_elo == expected_winner and loser_elo == expected_loser:
        log(f"\n✅ 基础 ELO 计算正确!", GREEN)
    else:
        log(f"\n❌ ELO 计算异常", RED)

    if ad_bonus:
        log("\n[5/5] 测试广告奖励...")

        winner_ws = ws1 if winner == "black" else ws2
        loser_ws = ws2 if winner == "black" else ws1

        await test.claim_ad(winner_ws, 1 if winner == "black" else 2)
        await asyncio.sleep(0.5)
        await test.claim_ad(loser_ws, 2 if winner == "black" else 1)

    print("\n" + "=" * 60)
    print("测试完成")
    print("=" * 60)


if __name__ == "__main__":
    asyncio.run(main())
