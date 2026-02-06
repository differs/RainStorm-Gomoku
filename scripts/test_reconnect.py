#!/usr/bin/env python3
"""
Gomoku 断线重连测试脚本

功能:
1. 使用固定密钥连接到服务器
2. 加入快速匹配开始游戏
3. 进行几个回合后模拟断线
4. 重新连接并发送 resume_game
5. 验证是否能恢复到之前的游戏状态
"""

import asyncio
import json
import sys
import time
import argparse
import hashlib
from typing import Optional
from dataclasses import dataclass
from enum import Enum
import websockets

# ANSI 颜色
GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
BLUE = "\033[94m"
RESET = "\033[0m"
BOLD = "\033[1m"


class GameState(Enum):
    DISCONNECTED = "disconnected"
    CONNECTING = "connecting"
    HANDSHAKING = "handshaking"
    MATCHMAKING = "matchmaking"
    IN_GAME = "in_game"
    GAME_OVER = "game_over"


@dataclass
class Player:
    """模拟玩家信息"""

    player_id: str
    public_key: str
    private_key: str


class GomokuClient:
    """Gomoku WebSocket 客户端"""

    def __init__(self, server_url: str, verbose: bool = False):
        self.server_url = server_url
        self.verbose = verbose
        self.ws: Optional[websockets.WebSocketClientProtocol] = None
        self.state = GameState.DISCONNECTED
        self.player: Optional[Player] = None
        self.room_id: Optional[str] = None
        self.my_color: Optional[str] = None
        self.game_started = False
        self.moves_made = 0
        self.reconnected = False
        self.reconnect_room_id: Optional[str] = None

    def log(self, msg: str, color: str = GREEN):
        """带颜色的日志输出"""
        ts = time.strftime("%H:%M:%S")
        print(f"{color}[{ts}] {msg}{RESET}")
        sys.stdout.flush()

    def generate_fixed_keys(self) -> Player:
        """生成固定密钥对"""
        seed = b"test_reconnect_seed_12345"
        public_key = hashlib.sha256(seed).hexdigest()[:64]
        public_key_full = public_key + "00" * 32  # 填充到64字节
        player_id = public_key_full[:64]

        return Player(
            player_id=player_id, public_key=public_key_full, private_key=seed.hex()
        )

    async def connect(self) -> bool:
        """连接到服务器"""
        self.state = GameState.CONNECTING
        self.log("正在连接到服务器...")

        try:
            self.ws = await asyncio.wait_for(
                websockets.connect(f"{self.server_url}/ws"), timeout=5.0
            )
            self.log("连接成功!", GREEN)
            return True
        except Exception as e:
            self.log(f"连接失败: {e}", RED)
            return False

    async def send(self, msg: dict):
        """发送消息"""
        if self.ws:
            await self.ws.send(json.dumps(msg))
            if self.verbose:
                self.log(f"发送: {json.dumps(msg)}", BLUE)

    async def receive(self) -> Optional[dict]:
        """接收消息"""
        if self.ws:
            try:
                data = await asyncio.wait_for(self.ws.recv(), timeout=30.0)
                msg = json.loads(data)
                if self.verbose:
                    self.log(f"接收: {msg}", YELLOW)
                return msg
            except asyncio.TimeoutError:
                return None
        return None

    async def handshake(self) -> bool:
        """握手认证"""
        self.state = GameState.HANDSHAKING
        self.log("正在进行握手...")

        self.player = self.generate_fixed_keys()
        self.log(f"玩家ID: {self.player.player_id[:16]}...")

        timestamp = int(time.time())

        await self.send(
            {
                "type": "handshake",
                "public_key": self.player.public_key,
                "timestamp": timestamp,
            }
        )

        response = await self.receive()
        if response and response.get("type") == "handshake_ok":
            self.log(f"握手成功! Elo: {response.get('your_elo', 1000)}", GREEN)
            return True

        self.log("握手失败", RED)
        return False

    async def quick_match(self) -> bool:
        """加入快速匹配"""
        self.state = GameState.MATCHMAKING
        self.log("加入快速匹配...")

        await self.send({"type": "quick_match", "variant": "freestyle"})

        while True:
            response = await self.receive()
            if not response:
                self.log("等待匹配超时", RED)
                return False

            msg_type = response.get("type")

            if msg_type == "matchmaking_update":
                status = response.get("status", "unknown")
                queue_size = response.get("queue_size", 0)
                self.log(f"匹配中... status={status}, queue={queue_size}", YELLOW)

            elif msg_type == "game_start":
                self.room_id = response.get("room_id")
                self.my_color = response.get("your_color")
                opponent = response.get("opponent_id", "unknown")
                next_turn = response.get("next_turn")

                self.log(f"游戏开始! 房间: {self.room_id[:8]}...", GREEN)
                self.log(f"  颜色: {self.my_color}")
                self.log(f"  对手: {opponent[:16]}...")
                self.log(f"  先手: {next_turn}")

                self.state = GameState.IN_GAME
                self.game_started = True
                return True

            elif msg_type == "error":
                self.log(f"匹配错误: {response}", RED)
                return False

        return False

    async def make_random_move(self) -> bool:
        """随机下一步棋"""
        if not self.room_id:
            return False

        import random

        x = random.randint(0, 14)
        y = random.randint(0, 14)

        self.log(f"下棋: ({x}, {y})")

        await self.send({"type": "make_move", "room_id": self.room_id, "x": x, "y": y})

        self.moves_made += 1
        return True

    async def handle_game_message(self, response: dict) -> bool:
        """处理游戏消息，返回是否继续游戏"""
        msg_type = response.get("type")

        if msg_type == "your_turn":
            move_num = response.get("move_number", 0)
            self.log(f"轮到我了! 回合 #{move_num}", BLUE)

            await asyncio.sleep(0.3)
            await self.make_random_move()
            return True

        elif msg_type == "opponent_moved":
            move_num = response.get("move_number", 0)
            x = response.get("x", 0)
            y = response.get("y", 0)
            winner = response.get("winner")

            self.log(f"对手下在 ({x}, {y}), 回合 #{move_num}")

            if winner:
                self.log(f"游戏结束! 胜者: {winner}", YELLOW)
                self.state = GameState.GAME_OVER
                return False

            return True

        elif msg_type == "game_over":
            winner = response.get("winner", "unknown")
            reason = response.get("reason", "unknown")
            self.log(f"游戏结束! 胜者: {winner}, 原因: {reason}", YELLOW)
            self.state = GameState.GAME_OVER
            return False

        elif msg_type == "error":
            code = response.get("code", 0)
            msg = response.get("message", "")
            self.log(f"错误 [{code}]: {msg}", RED)
            if code in [403, 400]:
                return False

        return True

    async def disconnect(self):
        """模拟断线"""
        self.log("模拟断线...", YELLOW)
        if self.ws:
            await self.ws.close()
            self.ws = None
        self.state = GameState.DISCONNECTED
        await asyncio.sleep(1)

    async def reconnect(self) -> bool:
        """重新连接"""
        self.log("重新连接...", YELLOW)
        self.reconnected = True

        # 重新连接
        success = await self.connect()
        if not success:
            return False

        # 重新握手
        success = await self.handshake()
        if not success:
            return False

        # 发送重连请求
        self.log("发送 resume_game 请求...")
        await self.send({"type": "resume_game"})

        # 等待响应
        response = await self.receive()
        if response:
            msg_type = response.get("type")

            if msg_type == "game_start":
                self.room_id = response.get("room_id")
                self.my_color = response.get("your_color")
                opponent = response.get("opponent_id", "unknown")
                next_turn = response.get("next_turn")

                self.reconnect_room_id = self.room_id
                self.log(f"重连成功! 房间: {self.room_id[:8]}...", GREEN)
                self.log(f"  颜色: {self.my_color}")
                self.log(f"  对手: {opponent[:16]}...")
                self.log(f"  先手: {next_turn}")

                self.state = GameState.IN_GAME
                return True

            elif msg_type == "game_state":
                room_id = response.get("room_id", "unknown")
                move_number = response.get("move_number", 0)
                self.reconnect_room_id = room_id
                self.log(f"收到游戏状态! 房间: {room_id[:8]}...", GREEN)
                self.log(f"  回合数: {move_number}")
                self.state = GameState.IN_GAME
                return True

            elif msg_type == "error":
                code = response.get("code", 0)
                msg = response.get("message", "")
                self.log(f"重连失败 [{code}]: {msg}", RED)
                if code == 404:
                    self.log("游戏可能已经结束", YELLOW)
                    return False

        self.log("未收到重连响应", RED)
        return False

    async def run_test(self, moves_before_disconnect: int = 3):
        """运行断线重连测试"""
        self.log("=" * 60)
        self.log("Gomoku 断线重连测试")
        self.log("=" * 60)
        self.log(f"断线前步数: {moves_before_disconnect}")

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
        self.log(f"进行游戏，准备在 {moves_before_disconnect} 步后断线...")
        disconnect_moves = moves_before_disconnect
        game_active = True

        while game_active and self.moves_made < disconnect_moves:
            response = await self.receive()
            if not response:
                self.log("等待消息超时", RED)
                return False

            game_active = await self.handle_game_message(response)

        if not game_active:
            self.log("游戏已结束，无法测试断线重连", RED)
            return False

        self.log(f"已下 {self.moves_made} 步，准备断线...", YELLOW)

        # 5. 模拟断线
        await self.disconnect()

        # 6. 等待几秒
        self.log("等待 3 秒...")
        await asyncio.sleep(3)

        # 7. 重新连接
        self.log("尝试重新连接...")
        if not await self.reconnect():
            self.log("重连失败!", RED)
            return False

        # 8. 继续游戏
        self.log("继续游戏...")
        while game_active:
            response = await self.receive()
            if not response:
                self.log("等待消息超时", RED)
                break

            game_active = await self.handle_game_message(response)

        # 9. 测试结果
        self.log("=" * 60)
        self.log("测试结果")
        self.log("=" * 60)
        self.log(f"游戏开始: {self.game_started}", GREEN if self.game_started else RED)
        self.log(f"重连成功: {self.reconnected}", GREEN if self.reconnected else RED)
        self.log(f"总下棋数: {self.moves_made}")
        self.log(
            f"重连后房间: {self.reconnect_room_id[:8] if self.reconnect_room_id else 'N/A'}"
        )

        return self.reconnected and self.game_started


async def main():
    parser = argparse.ArgumentParser(description="Gomoku 断线重连测试")
    parser.add_argument(
        "--server", "-s", default="ws://localhost:8765", help="服务器地址"
    )
    parser.add_argument("--moves", "-m", type=int, default=3, help="断线前下几步")
    parser.add_argument("--verbose", "-v", action="store_true", help="详细输出")

    args = parser.parse_args()

    client = GomokuClient(args.server, verbose=args.verbose)

    try:
        success = await asyncio.wait_for(
            client.run_test(moves_before_disconnect=args.moves), timeout=120.0
        )

        if success:
            print(f"\n{BOLD}{GREEN}✅ 测试通过!{RESET}")
            sys.exit(0)
        else:
            print(f"\n{BOLD}{RED}❌ 测试失败{RESET}")
            sys.exit(1)

    except asyncio.TimeoutError:
        print(f"\n{BOLD}{RED}❌ 测试超时{RESET}")
        sys.exit(1)
    except KeyboardInterrupt:
        print("\n测试被中断")
        sys.exit(1)
    except Exception as e:
        print(f"\n{BOLD}{RED}测试错误: {e}{RESET}")
        import traceback

        traceback.print_exc()
        sys.exit(1)


if __name__ == "__main__":
    asyncio.run(main())
