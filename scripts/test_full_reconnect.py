#!/usr/bin/env python3
"""
完整测试：创建游戏 -> 下棋 -> 断线 -> 重连 -> 恢复
"""

import asyncio
import json
import time
import hashlib
import random
import sys
import websockets
from typing import Optional, Any

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
BLUE = "\033[94m"
RESET = "\033[0m"


class FullReconnectTest:
    def __init__(self):
        self.ws: Optional[Any] = None
        self.player_public_key: str = ""
        self.room_id: Optional[str] = None
        self.my_color: str = ""

    def log(self, msg: str, color=GREEN):
        print(f"{color}[{time.strftime('%H:%M:%S')}] {msg}{RESET}")

    async def connect_ws(self) -> bool:
        try:
            self.ws = await asyncio.wait_for(
                websockets.connect("ws://127.0.0.1:8765/ws"), timeout=5.0
            )
            self.log("WebSocket 连接成功!", BLUE)
            return True
        except Exception as e:
            self.log(f"WebSocket 连接失败: {e}", RED)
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
                self.log(f"握手成功! Elo: {msg.get('your_elo')}", GREEN)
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

    async def quick_match(self) -> bool:
        self.log("加入快速匹配...", BLUE)

        await self.ws.send(json.dumps({"type": "quick_match", "variant": "freestyle"}))

        try:
            while True:
                response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "matchmaking_update":
                    self.log(f"匹配中... queue={msg.get('queue_size', 0)}", YELLOW)

                elif msg_type == "game_start":
                    self.room_id = msg.get("room_id")
                    self.my_color = msg.get("your_color")
                    board_len = len(msg.get("board", []))
                    self.log(f"游戏开始!", GREEN)
                    self.log(f"  房间ID: {self.room_id[:16]}...")
                    self.log(f"  我的颜色: {self.my_color}")
                    self.log(f"  棋盘大小: {board_len}")
                    return True

                elif msg_type == "error":
                    self.log(f"匹配错误: {msg}", RED)
                    return False

        except asyncio.TimeoutError:
            self.log("等待匹配超时", RED)
            return False

        return False

    async def wait_for_match(self) -> bool:
        self.log("等待匹配...", BLUE)

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
            msg = json.loads(response)

            if msg.get("type") == "game_start":
                self.room_id = msg.get("room_id")
                self.my_color = msg.get("your_color")
                board_len = len(msg.get("board", []))
                self.log(f"游戏开始!", GREEN)
                self.log(f"  房间ID: {self.room_id[:16]}...")
                self.log(f"  我的颜色: {self.my_color}")
                self.log(f"  棋盘大小: {board_len}")
                return True

            self.log(f"收到消息: {msg.get('type')}", YELLOW)

        except asyncio.TimeoutError:
            self.log("等待匹配超时", RED)
            return False

        return False

    async def make_move(self) -> bool:
        x = random.randint(0, 14)
        y = random.randint(0, 14)

        self.log(f"下棋: ({x}, {y})", YELLOW)

        await self.ws.send(
            json.dumps({"type": "make_move", "room_id": self.room_id, "x": x, "y": y})
        )

        return True

    async def wait_for_my_turn(self) -> bool:
        self.log("等待我的回合...", BLUE)

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "your_turn":
                move_num = msg.get("move_number")
                self.log(f"轮到我了! 步数: {move_num}", GREEN)
                return True

            elif msg_type == "opponent_moved":
                x = msg.get("x")
                y = msg.get("y")
                self.log(f"对手下在 ({x}, {y})", YELLOW)

            elif msg_type == "game_over":
                self.log(f"游戏结束! 胜者: {msg.get('winner')}", YELLOW)
                return False

            else:
                self.log(f"收到: {msg_type}", YELLOW)

        except asyncio.TimeoutError:
            self.log("等待回合超时", RED)
            return False

        return False

    async def disconnect_simulated(self):
        """模拟断线：关闭连接"""
        self.log("模拟断线...", YELLOW)
        if self.ws:
            await self.ws.close()
            self.ws = None
        self.log("连接已关闭")

    async def reconnect_ws(self) -> bool:
        """重新建立 WebSocket 连接"""
        self.log("重新建立 WebSocket 连接...", BLUE)
        await asyncio.sleep(1)

        if not await self.connect_ws():
            return False

        if not await self.handshake():
            return False

        self.log("WebSocket 重连成功!", GREEN)
        return True

    async def list_pending_games(self) -> Optional[dict]:
        """列出待恢复游戏"""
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
                    self.log(f"\n🎮 待恢复游戏详情:", GREEN)
                    self.log(f"  game_id: {game.get('game_id')[:16]}...")
                    self.log(f"  move_number: {game.get('move_number')}")
                    self.log(f"  your_color: {game.get('your_color')}")
                    self.log(f"  opponent_id: {game.get('opponent_id')[:16]}...")
                    self.log(f"  opponent_elo: {game.get('opponent_elo')}")
                    self.log(f"  remaining_seconds: {game.get('remaining_seconds')}")
                    return game

                return None

            self.log(f"收到未知响应: {msg.get('type')}", RED)
            return None

        except asyncio.TimeoutError:
            self.log("list_pending_games 超时", RED)
            return None

    async def reconnect_to_game(self, game_id: str) -> bool:
        """恢复游戏"""
        self.log(f"\n🚀 发送 reconnect...", BLUE)
        self.log(f"   game_id: {game_id[:16]}...")

        await self.ws.send(json.dumps({"type": "reconnect", "game_id": game_id}))

        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=15.0)
            msg = json.loads(response)

            self.log(f"\n📨 收到响应:")
            self.log(f"   type: {msg.get('type')}")

            if msg.get("type") == "reconnect_response":
                game_state = msg.get("game_state")

                if game_state:
                    self.log(f"\n✅ ✅ ✅ 游戏恢复成功!", GREEN)
                    self.log(f"   room_id: {game_state.get('room_id')[:16]}...")
                    self.log(f"   board_size: {len(game_state.get('board', []))}")
                    self.log(f"   your_color: {game_state.get('your_color')}")
                    self.log(f"   opponent_id: {game_state.get('opponent_id')[:16]}...")
                    self.log(f"   next_turn: {game_state.get('next_turn')}")
                    self.log(f"   move_number: {game_state.get('move_number')}")
                    return True
                else:
                    self.log(f"\n❌ 游戏状态为空 (游戏可能已结束)", RED)
                    return False

            elif msg.get("type") == "game_over":
                self.log(f"\n⚠️ 游戏已结束!", YELLOW)
                self.log(f"   winner: {msg.get('winner')}")
                return False

            elif msg.get("type") == "error":
                self.log(f"\n❌ 错误: [{msg.get('code')}] {msg.get('message')}", RED)
                return False

            else:
                self.log(f"\n❓ 未知响应类型: {msg.get('type')}", RED)
                self.log(f"   完整响应: {json.dumps(msg, indent=2)}", RED)
                return False

        except asyncio.TimeoutError:
            self.log("\n❌ reconnect 等待响应超时!", RED)
            self.log("   可能的原因:")
            self.log("   1. 服务端没有收到请求")
            self.log("   2. 服务端处理时出错")
            self.log("   3. WebSocket 消息丢失")
            return False

    async def run(self):
        print("=" * 70)
        print("完整测试：创建游戏 -> 下棋 -> 断线 -> 重连 -> 恢复")
        print("=" * 70)

        # 阶段 1: 连接并快速匹配
        self.log("\n📍 阶段 1: 快速匹配")
        self.log("-" * 40)

        if not await self.connect_ws():
            return False

        if not await self.handshake():
            return False

        if not await self.quick_match():
            self.log("快速匹配失败", YELLOW)
            return False

        self.log(f"游戏开始! 房间: {self.room_id[:16]}...", GREEN)

        # 阶段 2: 等待 bot 下几手棋（让游戏继续）
        self.log("\n📍 阶段 2: 等待游戏进行")
        self.log("-" * 40)

        # 等待最多 30 秒，让 bot 下棋
        try:
            response = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
            msg = json.loads(response)
            msg_type = msg.get("type")

            if msg_type == "opponent_moved":
                self.log(
                    f"Bot 下在 ({msg.get('x')}, {msg.get('y')}), 步数: {msg.get('move_number')}",
                    GREEN,
                )

            elif msg_type == "your_turn":
                self.log(f"轮到我了, 步数: {msg.get('move_number')}", YELLOW)
                # 不下棋，直接断开

            elif msg_type == "game_over":
                self.log(f"游戏结束! 胜者: {msg.get('winner')}", YELLOW)
                return False

        except asyncio.TimeoutError:
            self.log("等待超时", YELLOW)

        self.log("游戏进行中，准备断线...")

        # 阶段 3: 模拟断线
        self.log("\n📍 阶段 3: 模拟断线")
        self.log("-" * 40)

        await self.disconnect_simulated()

        # 阶段 4: 重连并恢复
        self.log("\n📍 阶段 4: 重连并恢复游戏")
        self.log("-" * 40)

        if not await self.reconnect_ws():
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
        print(f"步数: {game.get('move_number')}")
        print(f"恢复成功: {'✅ 是' if success else '❌ 否'}")
        print("=" * 70)

        return success


async def main():
    test = FullReconnectTest()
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
