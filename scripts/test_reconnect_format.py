#!/usr/bin/env python3
"""
测试服务端的 reconnect_response 格式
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


class ReconnectFormatTest:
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

    async def test_reconnect_format(self):
        """测试一个已知存在但已结束的游戏，看服务端返回什么格式"""

        # 测试几个可能的情况
        test_game_ids = [
            "98fdc096-1f0a-4d7e-b47d-7b478f14d154",  # 用户之前测试的
        ]

        for game_id in test_game_ids:
            self.log(f"\n测试 game_id: {game_id}")

            await self.ws.send(json.dumps({"type": "reconnect", "game_id": game_id}))

            try:
                response = await asyncio.wait_for(self.ws.recv(), timeout=10.0)
                msg = json.loads(response)

                self.log(f"收到响应:")
                print(json.dumps(msg, indent=2, ensure_ascii=False))

                if msg.get("type") == "reconnect_response":
                    game_state = msg.get("game_state")
                    if game_state is None:
                        self.log("game_state 为 null - 游戏已结束", YELLOW)
                    else:
                        self.log(f"game_state 存在 - 游戏进行中", GREEN)
                        self.log(f"  board_size: {len(game_state.get('board', []))}")

                return msg

            except asyncio.TimeoutError:
                self.log("超时", RED)

        return None

    async def run(self):
        print("=" * 60)
        print("测试 Reconnect Response 格式")
        print("=" * 60)

        if not await self.connect():
            return False

        if not await self.handshake():
            return False

        msg = await self.test_reconnect_format()

        print("\n" + "=" * 60)
        print("测试完成")
        print("=" * 60)

        return msg is not None


async def main():
    test = ReconnectFormatTest()
    try:
        success = await asyncio.wait_for(test.run(), timeout=60.0)
        print(f"\n{'✅ 测试完成!' if success else '❌ 测试失败'}")
    except asyncio.TimeoutError:
        print("\n❌ 测试超时")
    except Exception as e:
        print(f"\n❌ 测试错误: {e}")
        import traceback

        traceback.print_exc()


if __name__ == "__main__":
    asyncio.run(main())
