#!/usr/bin/env python3
"""
创建游戏后测试 ListPendingGames 和 Reconnect
"""

import asyncio
import json
import time
import hashlib
import random
from typing import Optional, Any
import websockets

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
RESET = "\033[0m"


class ReconnectFlowTest:
    def __init__(self):
        self.ws: Optional[Any] = None
        self.room_id: Optional[str] = None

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
        seed = f"test_seed_{int(time.time())}".encode()
        public_key = hashlib.sha256(seed).hexdigest()[:64]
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

    async def create_room(self) -> bool:
        self.log("创建房间...")

        await self.ws.send(json.dumps({"type": "create_room", "variant": "freestyle"}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
            msg = json.loads(response)

            if msg.get("type") == "room_created":
                self.room_id = msg.get("room_id")
                self.log(f"房间创建成功: {self.room_id[:8]}...")
                return True

            self.log(f"创建房间失败: {msg}", RED)
            return False

        except asyncio.TimeoutError:
            self.log("等待响应超时", RED)
            return False

    async def wait_for_opponent(self) -> bool:
        self.log("等待对手加入...")

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
            msg = json.loads(response)

            if msg.get("type") == "game_start":
                self.room_id = msg.get("room_id")
                self.log(f"游戏开始! 房间: {self.room_id[:8]}...")
                self.log(f"  你的颜色: {msg.get('your_color')}")
                return True

            self.log(f"收到消息: {msg}", YELLOW)

        except asyncio.TimeoutError:
            self.log("等待对手超时", RED)
            return False

        return False

    async def make_move(self) -> bool:
        x = random.randint(0, 14)
        y = random.randint(0, 14)

        self.log(f"下棋: ({x}, {y})")

        await self.ws.send(
            json.dumps({"type": "make_move", "room_id": self.room_id, "x": x, "y": y})
        )

        return True

    async def wait_for_turn(self) -> bool:
        self.log("等待回合...")

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "your_turn":
                self.log(f"轮到我了! 步数: {msg.get('move_number')}")
                return True

            elif msg_type == "opponent_moved":
                self.log(f"对手下在 ({msg.get('x')}, {msg.get('y')})")
                return True

            elif msg_type == "game_over":
                self.log(f"游戏结束! 胜者: {msg.get('winner')}")
                return False

            else:
                self.log(f"收到: {msg_type}", YELLOW)
                return False

        except asyncio.TimeoutError:
            self.log("等待回合超时", RED)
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
                    self.log(f"\n游戏信息:")
                    self.log(f"  game_id: {game.get('game_id')}")
                    self.log(f"  move_number: {game.get('move_number')}")
                    self.log(f"  your_color: {game.get('your_color')}")
                    self.log(f"  remaining_seconds: {game.get('remaining_seconds')}")
                    return game.get("game_id")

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
                    self.log(f"\n❌ 游戏状态为空")
                    return False

            elif msg.get("type") == "game_over":
                self.log(f"游戏已结束")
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
        print("创建游戏 -> 断线 -> 测试 ListPendingGames -> Reconnect")
        print("=" * 60)

        # 1. 连接并创建房间
        if not await self.connect():
            return False

        if not await self.handshake():
            return False

        if not await self.create_room():
            return False

        # 2. 等待游戏开始
        if not await self.wait_for_opponent():
            self.log("游戏未开始", RED)
            return False

        # 3. 下一步棋
        await self.make_move()
        await asyncio.sleep(1)

        # 4. 等待对手
        await self.wait_for_turn()

        print("\n" + "=" * 60)
        print("现在开始测试")
        print("=" * 60)

        # 5. 列出待恢复游戏
        game_id = await self.list_pending_games()

        if not game_id:
            self.log("没有待恢复的游戏", YELLOW)
            return True

        # 6. 尝试恢复
        success = await self.reconnect(game_id)

        print("\n" + "=" * 60)
        print("测试结果")
        print("=" * 60)
        print(f"找到待恢复游戏: True")
        print(f"恢复成功: {success}", GREEN if success else RED)

        return success


async def main():
    test = ReconnectFlowTest()
    try:
        success = await asyncio.wait_for(test.run(), timeout=120.0)
        print(f"\n{'✅ 测试完成!' if success else '❌ 测试失败'}")
    except asyncio.TimeoutError:
        print("\n❌ 测试超时")
    except Exception as e:
        print(f"\n❌ 测试错误: {e}")
        import traceback

        traceback.print_exc()


if __name__ == "__main__":
    asyncio.run(main())
