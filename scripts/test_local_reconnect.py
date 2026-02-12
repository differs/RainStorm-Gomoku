#!/usr/bin/env python3
"""
测试本地服务器：创建游戏 -> 断线 -> 重连
"""

import asyncio
import json
import time
import hashlib
import random
import sys
import websockets
from typing import Optional

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
BLUE = "\033[94m"
RESET = "\033[0m"


class ReconnectTest:
    def __init__(self):
        self.ws: Optional[websockets.WebSocketClientProtocol] = None
        self.room_id: Optional[str] = None
        self.player_public_key: str = ""

    def log(self, msg: str, color=GREEN):
        print(f"{color}[{time.strftime('%H:%M:%S')}] {msg}{RESET}")

    async def connect(self) -> bool:
        try:
            self.ws = await asyncio.wait_for(
                websockets.connect("ws://localhost:8765/ws"), timeout=5.0
            )
            self.log("连接成功!", BLUE)
            return True
        except Exception as e:
            self.log(f"连接失败: {e}", RED)
            return False

    async def handshake(self) -> bool:
        seed = f"test_reconnect_{int(time.time())}".encode()
        public_key = hashlib.sha256(seed).hexdigest()[:64]
        self.player_public_key = public_key
        timestamp = int(time.time())

        self.log(f"发送 handshake...")

        await self.ws.send(
            json.dumps(
                {
                    "type": "handshake",
                    "public_key": public_key,
                    "timestamp": timestamp,
                }
            )
        )

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
            msg = json.loads(response)

            if msg.get("type") == "handshake_ok":
                self.log(f"握手成功! Elo: {msg.get('your_elo', 1000)}", GREEN)
                return True

            self.log(f"握手失败: {msg}", RED)
            return False

        except asyncio.TimeoutError:
            self.log("握手超时", RED)
            return False

    async def create_room(self) -> bool:
        self.log("创建房间...", BLUE)

        await self.ws.send(json.dumps({"type": "create_room", "variant": "freestyle"}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
            msg = json.loads(response)

            if msg.get("type") == "room_created":
                self.room_id = msg.get("room_id")
                self.log(f"房间创建成功: {self.room_id[:16]}...", GREEN)
                return True

            self.log(f"创建房间失败: {msg}", RED)
            return False

        except asyncio.TimeoutError:
            self.log("创建房间超时", RED)
            return False

    async def wait_for_opponent(self) -> bool:
        self.log("等待对手加入...", BLUE)

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=60.0)
            msg = json.loads(response)

            if msg.get("type") == "game_start":
                self.room_id = msg.get("room_id")
                self.log(f"游戏开始!", GREEN)
                self.log(f"  房间ID: {self.room_id[:16]}...")
                self.log(f"  我的颜色: {msg.get('your_color')}")
                return True

            self.log(f"收到消息: {msg.get('type')}", YELLOW)

        except asyncio.TimeoutError:
            self.log("等待对手超时", RED)
            return False

        return False

    async def make_move(self) -> bool:
        if not self.room_id:
            self.log("没有房间", RED)
            return False

        x = random.randint(0, 14)
        y = random.randint(0, 14)

        self.log(f"下棋: ({x}, {y})", YELLOW)

        await self.ws.send(
            json.dumps({"type": "make_move", "room_id": self.room_id, "x": x, "y": y})
        )

        return True

    async def disconnect(self):
        """模拟断线"""
        self.log("模拟断线...", YELLOW)
        if self.ws:
            await self.ws.close()
            self.ws = None
        self.log("连接已关闭")

    async def reconnect(self) -> bool:
        """重新建立连接"""
        self.log("重新连接...", BLUE)
        await asyncio.sleep(1)

        if not await self.connect():
            return False

        if not await self.handshake():
            return False

        self.log("重新握手成功!", GREEN)
        return True

    async def list_pending_games(self) -> Optional[dict]:
        self.log("发送 list_pending_games...", BLUE)

        await self.ws.send(json.dumps({"type": "list_pending_games"}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
            msg = json.loads(response)

            if msg.get("type") == "list_pending_games_response":
                games = msg.get("games", [])
                self.log(f"待恢复游戏数量: {len(games)}", GREEN if games else YELLOW)

                if games:
                    game = games[0]
                    self.log(f"\n🎮 待恢复游戏:", GREEN)
                    self.log(f"  game_id: {game.get('game_id')[:16]}...")
                    self.log(f"  move_number: {game.get('move_number')}")
                    self.log(f"  your_color: {game.get('your_color')}")
                    self.log(f"  opponent_id: {game.get('opponent_id')[:16]}...")
                    return game

            return None

        except asyncio.TimeoutError:
            self.log("list_pending_games 超时", RED)
            return None

    async def reconnect_to_game(self, game_id: str) -> bool:
        self.log(f"\n🚀 发送 reconnect... (game_id: {game_id[:16]}...)", BLUE)

        await self.ws.send(json.dumps({"type": "reconnect", "game_id": game_id}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=15.0)
            msg = json.loads(response)

            self.log(f"收到响应: {msg.get('type')}")

            if msg.get("type") == "reconnect_response":
                game_state = msg.get("game_state")

                if game_state:
                    self.log(f"\n✅ ✅ ✅ 游戏恢复成功!", GREEN)
                    self.log(f"   room_id: {game_state.get('room_id')[:16]}...")
                    self.log(f"   board_size: {len(game_state.get('board', []))}")
                    self.log(f"   your_color: {game_state.get('your_color')}")
                    self.log(f"   next_turn: {game_state.get('next_turn')}")
                    self.log(f"   move_number: {game_state.get('move_number')}")
                    return True
                else:
                    self.log(f"\n❌ 游戏状态为空 (游戏可能已结束)", RED)
                    return False

            elif msg.get("type") == "game_over":
                self.log(f"\n⚠️ 游戏已结束!", YELLOW)
                return False

            elif msg.get("type") == "error":
                self.log(f"\n❌ 错误: [{msg.get('code')}] {msg.get('message')}", RED)
                return False

            else:
                self.log(f"\n❓ 未知响应类型: {msg.get('type')}", RED)
                return False

        except asyncio.TimeoutError:
            self.log("\n❌ reconnect 等待响应超时!", RED)
            return False

    async def run(self):
        print("=" * 70)
        print("测试：创建游戏 -> 断线 -> 重连 -> 恢复")
        print("=" * 70)

        # 1. 连接并创建房间
        self.log("\n📍 阶段 1: 创建游戏")
        if not await self.connect():
            return False

        if not await self.handshake():
            return False

        if not await self.create_room():
            self.log("创建房间失败，请确保有对手", YELLOW)
            return False

        if not await self.wait_for_opponent():
            self.log("等待对手失败", RED)
            return False

        # 2. 下几步棋
        self.log("\n📍 阶段 2: 下棋")
        await self.make_move()
        self.log("下一步棋完成", GREEN)

        # 3. 模拟断线
        self.log("\n📍 阶段 3: 模拟断线")
        await self.disconnect()

        # 4. 重连并恢复
        self.log("\n📍 阶段 4: 重连并恢复游戏")

        if not await self.reconnect():
            return False

        game = await self.list_pending_games()

        if not game:
            self.log("没有待恢复的游戏", RED)
            return False

        game_id = game.get("game_id")
        success = await self.reconnect_to_game(game_id)

        # 结果
        print("\n" + "=" * 70)
        print("测试结果")
        print("=" * 70)
        print(f"游戏ID: {game_id[:16]}...")
        print(f"恢复成功: {'✅ 是' if success else '❌ 否'}")
        print("=" * 70)

        return success


async def main():
    test = ReconnectTest()
    try:
        success = await asyncio.wait_for(test.run(), timeout=180.0)

        if success:
            print("\n🎉 测试通过! 重连功能正常!")
        else:
            print("\n💥 测试失败! 需要排查问题")

        sys.exit(0 if success else 1)

    except asyncio.TimeoutError:
        print("\n❌ 测试超时 (180秒)")
        sys.exit(1)
    except Exception as e:
        print(f"\n❌ 测试错误: {e}")
        import traceback

        traceback.print_exc()
        sys.exit(1)


if __name__ == "__main__":
    asyncio.run(main())
