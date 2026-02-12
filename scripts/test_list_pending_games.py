#!/usr/bin/env python3
"""
测试 ListPendingGames 和 Reconnect
"""

import asyncio
import json
import time
import hashlib
from typing import Optional, Any
import websockets

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
RESET = "\033[0m"


class ListPendingTest:
    def __init__(self):
        self.ws: Optional[Any] = None

    def log(self, msg: str, color=GREEN):
        print(f"{color}[{time.strftime('%H:%M:%S')}] {msg}{RESET}")

    async def connect(self) -> bool:
        try:
            self.ws = await asyncio.wait_for(
                websockets.connect("ws://107.172.252.250:8765/ws"), timeout=5.0
            )
            self.log("连接成功!")
            return True
        except Exception as e:
            self.log(f"连接失败: {e}", RED)
            return False

    async def handshake(self) -> bool:
        seed = b"adc2aaabe41e65a25d93724fe54ff3800ad607de7372d8f7514508604fdc52bd"
        public_key = hashlib.sha256(seed).hexdigest()
        timestamp = int(time.time())

        await self.ws.send(
            json.dumps(
                {
                    "type": "handshake",
                    "public_key": public_key,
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

    async def list_pending_games(self):
        self.log("发送 list_pending_games...")

        await self.ws.send(json.dumps({"type": "list_pending_games"}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
            msg = json.loads(response)
            self.log(f"收到: {json.dumps(msg, indent=2)}")

            if msg.get("type") == "list_pending_games_response":
                games = msg.get("games", [])
                self.log(f"待恢复游戏数量: {len(games)}")

                for i, game in enumerate(games):
                    self.log(f"\n游戏 {i + 1}:")
                    self.log(f"  game_id: {game.get('game_id')}")
                    self.log(f"  move_number: {game.get('move_number')}")
                    self.log(f"  your_color: {game.get('your_color')}")
                    self.log(f"  opponent_id: {game.get('opponent_id')}")
                    self.log(f"  opponent_elo: {game.get('opponent_elo')}")
                    self.log(f"  remaining_seconds: {game.get('remaining_seconds')}")

                    return game  # 返回第一个游戏

            return None

        except asyncio.TimeoutError:
            self.log("等待响应超时", RED)
            return None

    async def reconnect(self, game_id: str):
        self.log(f"发送 reconnect, game_id: {game_id}")

        await self.ws.send(json.dumps({"type": "reconnect", "game_id": game_id}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
            msg = json.loads(response)
            self.log(f"收到: {json.dumps(msg, indent=2)}")

            if msg.get("type") == "reconnect_response":
                game_state = msg.get("game_state")
                if game_state:
                    self.log(f"\n✅ 游戏状态存在!")
                    self.log(f"  room_id: {game_state.get('room_id')}")
                    self.log(f"  board_size: {len(game_state.get('board', []))}")
                    self.log(f"  your_color: {game_state.get('your_color')}")
                    self.log(f"  opponent_id: {game_state.get('opponent_id')}")
                    self.log(f"  next_turn: {game_state.get('next_turn')}")
                    return True
                else:
                    self.log(f"\n❌ 游戏状态为空 (游戏可能已结束)")
                    return False

            elif msg.get("type") == "game_over":
                self.log(f"游戏已结束: {msg}")
                return False

            elif msg.get("type") == "error":
                self.log(f"错误: {msg}", RED)
                return False

            return False

        except asyncio.TimeoutError:
            self.log("等待响应超时", RED)
            return False

    async def run(self):
        print("=" * 60)
        print("测试 ListPendingGames 和 Reconnect")
        print("=" * 60)

        # 1. 连接
        if not await self.connect():
            return False

        # 2. 握手
        if not await self.handshake():
            return False

        # 3. 列出待恢复游戏
        game = await self.list_pending_games()

        if not game:
            self.log("没有待恢复的游戏", YELLOW)
            return True

        # 4. 尝试恢复游戏
        game_id = game.get("game_id")
        success = await self.reconnect(game_id)

        print("\n" + "=" * 60)
        print("测试结果")
        print("=" * 60)
        print(f"找到待恢复游戏: True")
        print(f"恢复成功: {success}", GREEN if success else RED)

        return success


async def main():
    test = ListPendingTest()
    try:
        success = await asyncio.wait_for(test.run(), timeout=60.0)
        print(f"\n{'✅ 测试完成!' if success else '❌ 测试失败'}")
    except asyncio.TimeoutError:
        print("\n❌ 测试超时")
    except Exception as e:
        print(f"\n❌ 测试错误: {e}")


if __name__ == "__main__":
    asyncio.run(main())
