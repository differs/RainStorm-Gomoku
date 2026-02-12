#!/usr/bin/env python3
"""
直接测试 Reconnect（使用已有的游戏 ID）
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


class DirectReconnectTest:
    def __init__(self):
        self.ws: Optional[Any] = None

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

                if games:
                    game = games[0]
                    self.log(f"\n🎮 待恢复游戏:")
                    self.log(f"  game_id: {game.get('game_id')}")
                    self.log(f"  move_number: {game.get('move_number')}")
                    self.log(f"  your_color: {game.get('your_color')}")
                    self.log(f"  opponent_id: {game.get('opponent_id')[:16]}...")
                    self.log(f"  opponent_elo: {game.get('opponent_elo')}")
                    self.log(f"  remaining_seconds: {game.get('remaining_seconds')}")
                    return game

            return None

        except asyncio.TimeoutError:
            self.log("等待响应超时", RED)
            return None

    async def reconnect(self, game_id: str):
        self.log(f"\n🚀 发送 reconnect...")
        self.log(f"   game_id: {game_id}")

        await self.ws.send(json.dumps({"type": "reconnect", "game_id": game_id}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=15.0)
            msg = json.loads(response)

            self.log(f"\n📨 收到响应:")
            self.log(f"   type: {msg.get('type')}")

            if msg.get("type") == "reconnect_response":
                game_state = msg.get("game_state")

                if game_state:
                    self.log(f"\n✅ 游戏状态存在!")
                    self.log(f"   room_id: {game_state.get('room_id')}")
                    self.log(f"   board_size: {len(game_state.get('board', []))}")
                    self.log(f"   your_color: {game_state.get('your_color')}")
                    self.log(f"   opponent_id: {game_state.get('opponent_id')[:16]}...")
                    self.log(f"   next_turn: {game_state.get('next_turn')}")
                    self.log(f"   move_number: {game_state.get('move_number')}")
                    return True
                else:
                    self.log(f"\n❌ 游戏状态为空 (游戏可能已结束)")
                    return False

            elif msg.get("type") == "game_over":
                self.log(f"\n⚠️ 游戏已结束!")
                self.log(f"   winner: {msg.get('winner')}")
                self.log(f"   reason: {msg.get('reason')}")
                return False

            elif msg.get("type") == "error":
                self.log(f"\n❌ 错误: [{msg.get('code')}] {msg.get('message')}")
                return False

            else:
                self.log(f"\n❓ 未知响应类型: {msg}")
                return False

        except asyncio.TimeoutError:
            self.log("等待响应超时 ❌")
            return False

    async def run(self, game_id: str = None):
        print("=" * 60)
        print("测试 Reconnect (使用你的账号)")
        print("=" * 60)

        # 1. 连接并握手
        if not await self.connect():
            return False

        if not await self.handshake():
            return False

        # 2. 如果没有提供 game_id，先列出待恢复游戏
        if not game_id:
            self.log("\n📋 列出待恢复游戏...")
            game = await self.list_pending_games()
            if game:
                game_id = game.get("game_id")

        if not game_id:
            self.log("\n❌ 没有待恢复的游戏")
            return True

        # 3. 测试 reconnect
        success = await self.reconnect(game_id)

        print("\n" + "=" * 60)
        print("测试结果")
        print("=" * 60)
        print(f"游戏ID: {game_id}")
        print(f"恢复成功: {'✅ 是' if success else '❌ 否'}")

        return success


async def main():
    import sys

    game_id = sys.argv[1] if len(sys.argv) > 1 else None

    test = DirectReconnectTest()
    try:
        success = await asyncio.wait_for(test.run(game_id), timeout=60.0)
        sys.exit(0 if success else 1)
    except asyncio.TimeoutError:
        print("\n❌ 测试超时")
        sys.exit(1)
    except Exception as e:
        print(f"\n❌ 测试错误: {e}")
        import traceback

        traceback.print_exc()
        sys.exit(1)


if __name__ == "__main__":
    asyncio.run(main())
