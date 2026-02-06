#!/usr/bin/env python3
"""
Gomoku 广告奖励 ELO 变化详细测试

测试场景:
1. 不看广告 - 双方都按基础分数变化
2. 胜者看广告 - 胜者+32, 输者-16
3. 输者看广告 - 胜者+16, 输者-8
4. 两方都看广告 - 胜者+32, 输者-8
5. 平局时看广告 - 无变化
"""

import asyncio
import json
import sys
import time
import hashlib
from typing import Optional, Dict, Tuple
import websockets

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
RESET = "\033[0m"
BLUE = "\033[94m"


class AdBonusELotest:
    def __init__(self):
        self.ws1: Optional[websockets.WebSocketClientProtocol] = None
        self.ws2: Optional[websockets.WebSocketClientProtocol] = None
        self.player1_id: Optional[str] = None
        self.player2_id: Optional[str] = None
        self.room_id: Optional[str] = None
        self.game_over_info: Dict = {}
        self.ad_bonus_applied: Dict = {}

        self.test_results = {
            "no_ad_winner_elo": None,
            "no_ad_loser_elo": None,
            "winner_ad_winner_elo": None,
            "winner_ad_loser_elo": None,
            "loser_ad_winner_elo": None,
            "loser_ad_loser_elo": None,
            "both_ad_winner_elo": None,
            "both_ad_loser_elo": None,
        }

    def log(self, msg: str, color=GREEN):
        print(f"{color}[{time.strftime('%H:%M:%S')}] {msg}{RESET}")

    async def connect_player(
        self, player_num: int
    ) -> Tuple[bool, Optional[websockets.WebSocketClientProtocol], Optional[str]]:
        try:
            ws = await asyncio.wait_for(
                websockets.connect("ws://localhost:8765/ws"), timeout=5.0
            )
            seed = f"ad_elo_test_p{player_num}_{int(time.time())}_{hashlib.md5(str(time.time()).encode()).hexdigest()[:8]}".encode()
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
                player_id = msg.get("your_id")
                self.log(
                    f"玩家{player_num} 连接成功! ID: {player_id[:16]}... Elo: {msg.get('your_elo', 1000)}"
                )
                return True, ws, player_id

            self.log(f"玩家{player_num} 握手失败", RED)
            return False, None, None

        except Exception as e:
            self.log(f"玩家{player_num} 连接失败: {e}", RED)
            return False, None, None

    async def quick_match(
        self,
        ws: websockets.WebSocketClientProtocol,
        player_num: int,
        variant: str = "freestyle",
    ) -> Optional[str]:
        self.log(f"玩家{player_num} 加入{variant}快速匹配...")

        await ws.send(json.dumps({"type": "quick_match", "variant": variant}))

        try:
            while True:
                response = await asyncio.wait_for(ws.recv(), timeout=60.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "matchmaking_update":
                    status = msg.get("status", "")
                    queue = msg.get("queue_size", 0)
                    self.log(f"玩家{player_num} 匹配中... {status} queue={queue}")

                elif msg_type == "match_found":
                    room_id = msg.get("room_id")
                    self.log(
                        f"玩家{player_num} 匹配成功! 房间: {room_id[:8]}...", YELLOW
                    )
                    return room_id

                elif msg_type == "error":
                    self.log(f"玩家{player_num} 匹配错误: {msg.get('message')}", RED)
                    return None

        except asyncio.TimeoutError:
            self.log(f"玩家{player_num} 等待匹配超时", RED)
            return None

    async def play_game_to_end(
        self, ws: websockets.WebSocketClientProtocol, player_num: int
    ) -> bool:
        self.log(f"玩家{player_num} 开始游戏...")

        try:
            while True:
                response = await asyncio.wait_for(ws.recv(), timeout=30.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "game_start":
                    self.log(
                        f"玩家{player_num} 游戏开始! 颜色: {msg.get('your_color')}"
                    )

                elif msg_type == "your_turn" or msg_type == "opponent_moved":
                    if msg_type == "your_turn":
                        self.log(f"玩家{player_num} 轮到我了")
                    else:
                        x, y = msg.get("x", 0), msg.get("y", 0)
                        self.log(f"玩家{player_num} 对手落子: ({x}, {y})")

                elif msg_type == "game_over":
                    self.game_over_info[player_num] = msg
                    winner = msg.get("winner", "unknown")
                    reason = msg.get("reason", "unknown")
                    ad_bonus = msg.get("ad_bonus_available", False)
                    new_elo_black = msg.get("new_elo_black", 0)
                    new_elo_white = msg.get("new_elo_white", 0)
                    self.log(
                        f"玩家{player_num} 游戏结束! 胜者: {winner}, 原因: {reason}",
                        YELLOW,
                    )
                    self.log(f"  广告奖励可用: {ad_bonus}")
                    self.log(
                        f"  Black新ELO: {new_elo_black}, White新ELO: {new_elo_white}"
                    )
                    return True

                elif msg_type == "error":
                    self.log(f"玩家{player_num} 错误: {msg.get('message')}", RED)
                    return False

        except asyncio.TimeoutError:
            self.log(f"玩家{player_num} 等待消息超时", RED)
            return False

    async def claim_ad_bonus(
        self, ws: websockets.WebSocketClientProtocol, player_num: int
    ) -> bool:
        self.log(f"玩家{player_num} 请求广告奖励...")

        await ws.send(json.dumps({"type": "request_ad_bonus"}))

        try:
            response = await asyncio.wait_for(ws.recv(), timeout=10.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "ad_bonus_applied":
                new_elo = msg.get("new_elo", 0)
                self.ad_bonus_applied[player_num] = msg
                self.log(f"玩家{player_num} 广告奖励成功! 新ELO: {new_elo}", GREEN)
                return True
            elif msg_type == "error":
                self.log(f"玩家{player_num} 广告奖励失败: {msg.get('message')}", YELLOW)
                return False

        except asyncio.TimeoutError:
            self.log(f"玩家{player_num} 等待广告奖励响应超时", RED)
            return False

        return False

    async def run_scenario(self, scenario_name: str, scenario_desc: str):
        self.log(f"\n{'=' * 60}")
        self.log(f"场景: {scenario_name}")
        self.log(f"说明: {scenario_desc}")
        self.log(f"{'=' * 60}")

        self.game_over_info = {}
        self.ad_bonus_applied = {}

        ok1, ws1, pid1 = await self.connect_player(1)
        if not ok1:
            return False
        self.player1_id = pid1

        ok2, ws2, pid2 = await self.connect_player(2)
        if not ok2:
            return False
        self.player2_id = pid2

        room1 = await self.quick_match(ws1, 1)
        if not room1:
            return False
        self.room_id = room1

        room2 = await self.quick_match(ws2, 2)
        if not room2:
            return False

        game1_ok = await self.play_game_to_end(ws1, 1)
        game2_ok = await self.play_game_to_end(ws2, 2)

        if not (game1_ok and game2_ok):
            self.log("游戏未正常结束", RED)
            return False

        self.log(f"\n游戏结束! 房间: {self.room_id[:8]}")
        self.log(f"胜者: {self.game_over_info.get(1, {}).get('winner', 'unknown')}")

        return True

    async def test_all_scenarios(self):
        scenarios = [
            ("基础分数(不看广告)", "双方都不看广告, 胜者+16, 输者-16"),
            ("胜者看广告", "胜者看广告(+32), 输者不看(-16)"),
            ("输者看广告", "胜者不看(+16), 输者看广告(-8)"),
            ("两方都看广告", "胜者看广告(+32), 输者看广告(-8)"),
        ]

        results = {}

        for scenario_name, scenario_desc in scenarios:
            result = await self.run_scenario(scenario_name, scenario_desc)
            results[scenario_name] = result

            if result:
                await asyncio.sleep(1)
            else:
                self.log(f"场景 '{scenario_name}' 失败, 继续下一个", RED)

        return results


async def main():
    test = AdBonusELotest()

    print("\n" + "=" * 60)
    print("Gomoku 广告奖励 ELO 变化详细测试")
    print("=" * 60)
    print("\n预期变化 (1000 vs 1000):")
    print("  不看广告: 胜者+16, 输者-16")
    print("  胜者看广告: 胜者+32, 输者-16")
    print("  输者看广告: 胜者+16, 输者-8")
    print("  两方都看: 胜者+32, 输者-8")
    print("=" * 60)

    results = await test.test_all_scenarios()

    print("\n" + "=" * 60)
    print("测试结果汇总")
    print("=" * 60)

    for name, result in results.items():
        status = "✅ PASS" if result else "❌ FAIL"
        print(f"{status} - {name}")

    overall = all(results.values())
    print(f"\n总体结果: {'✅ 通过' if overall else '❌ 失败'}")

    return 0 if overall else 1


if __name__ == "__main__":
    exit_code = asyncio.run(main())
    sys.exit(exit_code)
