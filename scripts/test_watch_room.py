#!/usr/bin/env python3
"""
Gomoku 观战模式测试

测试观战系统:
1. 创建两个连接: 一个玩家, 一个观战者
2. 玩家加入快速匹配
3. 观战者观看正在进行的游戏
4. 接收游戏状态更新
5. 验证观战者功能
"""

import asyncio
import json
import sys
import time
import hashlib
import subprocess
from typing import Optional, Any
import websockets

GREEN = "\033[92m"
YELLOW = "\033[93m"
RED = "\033[91m"
RESET = "\033[0m"


class WatchRoomTest:
    def __init__(self):
        self.player_ws: Optional[Any] = None
        self.spectator_ws: Optional[Any] = None
        self.player_id: Optional[str] = None
        self.spectator_id: Optional[str] = None
        self.room_id: Optional[str] = None
        self.game_updates = 0
        self.spectator_joined = False
        self.game_state_received = False
        self.watched_game_over = False
        self.player_connected = False

    def log(self, msg: str, color=GREEN):
        print(f"{color}[{time.strftime('%H:%M:%S')}] {msg}{RESET}")

    async def connect_player(self) -> bool:
        try:
            self.player_ws = await asyncio.wait_for(
                websockets.connect("ws://localhost:8765/ws"), timeout=5.0
            )
            self.log("玩家连接成功!")
            return True
        except Exception as e:
            self.log(f"玩家连接失败: {e}", RED)
            return False

    async def connect_spectator(self) -> bool:
        try:
            self.spectator_ws = await asyncio.wait_for(
                websockets.connect("ws://localhost:8765/ws"), timeout=5.0
            )
            self.log("观战者连接成功!")
            return True
        except Exception as e:
            self.log(f"观战者连接失败: {e}", RED)
            return False

    async def handshake(self, ws: Any, is_player: bool) -> bool:
        seed = f"{'player' if is_player else 'spectator'}_{int(time.time())}_{hashlib.md5(str(time.time()).encode()).hexdigest()[:8]}".encode()
        public_key = hashlib.sha256(seed).hexdigest()
        full_public_key = public_key  # 标准64字符hex公钥（与bot一致）

        await ws.send(
            json.dumps(
                {
                    "type": "handshake",
                    "public_key": full_public_key,
                    "timestamp": int(time.time()),
                }
            )
        )

        try:
            response = await asyncio.wait_for(ws.recv(), timeout=10.0)
            msg = json.loads(response)

            if msg.get("type") == "handshake_ok":
                player_id = msg.get("your_id")
                if is_player:
                    self.player_id = player_id
                    self.log(f"玩家握手成功! ID: {player_id[:16]}...")
                else:
                    self.spectator_id = player_id
                    self.log(f"观战者握手成功! ID: {player_id[:16]}...")
                return True

            self.log(f"握手失败: {msg}", RED)
            return False
        except asyncio.TimeoutError:
            self.log("握手超时", RED)
            return False

    async def player_quick_match(self) -> bool:
        self.log("玩家加入快速匹配...")

        await self.player_ws.send(
            json.dumps({"type": "quick_match", "variant": "freestyle"})
        )

        try:
            while True:
                response = await asyncio.wait_for(self.player_ws.recv(), timeout=30.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "matchmaking_update":
                    status = msg.get("status", "")
                    queue = msg.get("queue_size", 0)
                    self.log(f"匹配中... {status} queue={queue}")

                elif msg_type == "match_found":
                    self.room_id = msg.get("room_id")
                    self.log(f"匹配成功! 房间: {self.room_id[:8]}...", YELLOW)
                    return True

                elif msg_type == "error":
                    self.log(f"匹配错误: {msg.get('message')}", RED)
                    return False

        except asyncio.TimeoutError:
            self.log("等待匹配超时", RED)
            return False

    async def watch_room(self) -> bool:
        if not self.room_id:
            self.log("没有房间可观看", RED)
            return False

        self.log(f"观战者尝试观看房间: {self.room_id[:8]}...")

        await self.spectator_ws.send(
            json.dumps({"type": "watch_room", "room_id": self.room_id})
        )
        return True

    async def monitor_updates(self, timeout: int = 60) -> bool:
        self.log(f"观战者开始监控游戏... (超时 {timeout}秒)")

        start_time = time.time()
        success = True

        while time.time() - start_time < timeout:
            try:
                response = await asyncio.wait_for(self.spectator_ws.recv(), timeout=2.0)
                msg = json.loads(response)
                msg_type = msg.get("type")

                if msg_type == "game_state":
                    if not self.game_state_received:
                        self.game_state_received = True
                        move_number = msg.get("move_number", 0)
                        game_over = msg.get("game_over", False)
                        self.log(
                            f"收到游戏状态! 回合: {move_number}, 游戏结束: {game_over}"
                        )
                    else:
                        self.log("收到游戏状态更新")

                elif msg_type == "spectator_game_start":
                    if not self.game_state_received:
                        self.game_state_received = True
                        move_number = msg.get("move_number", 0)
                        game_over = msg.get("game_over", False)
                        self.log(
                            f"收到观战游戏状态! 回合: {move_number}, 游戏结束: {game_over}"
                        )
                    else:
                        self.log("收到观战游戏状态更新")

                elif msg_type == "opponent_moved":
                    self.game_updates += 1
                    x, y = msg.get("x", 0), msg.get("y", 0)
                    self.log(f"收到落子通知 #{self.game_updates}: ({x}, {y})")

                elif msg_type == "spectator_joined":
                    spectator_id = msg.get("spectator_id", "unknown")[:16]
                    count = msg.get("spectator_count", 0)
                    self.log(f"观战者加入: {spectator_id}... (共{count}人)", YELLOW)

                elif msg_type == "game_over":
                    self.watched_game_over = True
                    winner = msg.get("winner", "unknown")
                    reason = msg.get("reason", "unknown")
                    self.log(f"观战的游戏结束! 胜者: {winner}, 原因: {reason}", YELLOW)
                    return True

            except asyncio.TimeoutError:
                continue
            except Exception as e:
                self.log(f"监控错误: {e}", RED)
                success = False
                break

        if not success:
            self.log("监控提前结束", RED)

        return self.watched_game_over or self.game_updates > 0

    async def run(self) -> bool:
        if len(sys.argv) >= 2:
            room_id = sys.argv[1]
            if not await self.connect_spectator():
                return False
            if not await self.handshake(self.spectator_ws, is_player=False):
                return False
            if not await self.watch_room_room_id(room_id):
                return False
            await self.monitor_updates(timeout=30)
            return True

        if not await self.connect_spectator():
            return False
        if not await self.handshake(self.spectator_ws, is_player=False):
            return False

        self.log("等待活跃游戏...")
        await asyncio.sleep(5)

        room_id = self.find_active_room_from_logs()
        if room_id:
            self.log(f"找到活跃房间: {room_id[:8]}...")
            if not await self.watch_room_room_id(room_id):
                return False
        else:
            self.log("未找到活跃房间，尝试创建游戏...", YELLOW)
            if not await self.connect_player():
                return False
            if not await self.handshake(self.player_ws, is_player=True):
                return False
            if not await self.player_quick_match():
                return False
            self.log("等待游戏开始...")
            await asyncio.sleep(5)
            if not await self.watch_room():
                return False

        await self.monitor_updates(timeout=60)

        return True

    def find_active_room_from_logs(self) -> Optional[str]:
        try:
            result = subprocess.run(
                ["grep", "-rh", "Game started", "/tmp/bot*.log", "-A1"],
                capture_output=True,
                text=True,
                timeout=5,
            )
            for line in result.stdout.split("\n"):
                if "Room:" in line:
                    parts = line.split("Room:")
                    if len(parts) > 1:
                        room_id = parts[1].split(",")[0].strip()
                        if len(room_id) == 36:
                            return room_id
        except Exception:
            pass
        return None

    async def watch_room_room_id(self, room_id: str) -> bool:
        self.log(f"尝试观看房间: {room_id[:8]}...")
        self.room_id = room_id
        await self.spectator_ws.send(
            json.dumps({"type": "watch_room", "room_id": room_id})
        )
        return True


async def main():
    test = WatchRoomTest()
    success = await test.run()

    print("\n" + "=" * 60)
    print("测试结果")
    print("=" * 60)
    print(
        f"游戏状态接收: {GREEN}✓{RESET}"
        if test.game_state_received
        else f"游戏状态接收: {RED}✗{RESET}"
    )
    print(
        f"收到游戏更新: {GREEN}✓{RESET}"
        if test.game_updates > 0
        else f"收到游戏更新: {RED}✗{RESET} ({test.game_updates}次)"
    )
    print(
        f"观战游戏结束: {GREEN}✓{RESET}"
        if test.watched_game_over
        else f"观战游戏结束: {RED}✗{RESET}"
    )

    overall = test.game_state_received
    print(f"\n总体结果: {'✅ 通过' if overall else '❌ 失败'}")

    return 0 if overall else 1


if __name__ == "__main__":
    exit_code = asyncio.run(main())
    sys.exit(exit_code)
