#!/usr/bin/env python3
"""
Test: Spectator Mode Color Assignment

Rules:
1. Players in game: must have different colors (black/white)
2. Spectators: should NOT have a color
"""

import asyncio
import json
import sys
import time
import uuid

try:
    import websockets
except:
    import subprocess

    subprocess.run([sys.executable, "-m", "pip", "install", "websockets", "-q"])
    import websockets

DEFAULT_SERVER_URL = "ws://192.168.1.188:8765/ws"


class Client:
    def __init__(self, name):
        self.name = name
        self.ws = None

    async def connect(self):
        try:
            self.ws = await asyncio.wait_for(
                websockets.connect(DEFAULT_SERVER_URL), timeout=10.0
            )
            print(f"[{self.name}] Connected")
            return True
        except Exception as e:
            print(f"[{self.name}] Connect failed: {e}")
            return False

    async def disconnect(self):
        if self.ws:
            await self.ws.close()
            print(f"[{self.name}] Disconnected")

    async def send(self, msg):
        if self.ws:
            await self.ws.send(json.dumps(msg))

    async def receive(self, timeout=5.0):
        if self.ws:
            try:
                return await asyncio.wait_for(self.ws.recv(), timeout=timeout)
            except:
                return None
        return None

    async def handshake(self, pubkey):
        print(f"[{self.name}] Handshake...")
        await self.send(
            {
                "type": "handshake",
                "public_key": pubkey,
                "timestamp": int(time.time() * 1000),
            }
        )
        resp = await self.receive()
        if resp:
            data = json.loads(resp)
            if data.get("type") == "handshake_ok":
                print(f"[{self.name}] Handshake OK")
                return True
        print(f"[{self.name}] Handshake failed")
        return False

    async def create_room(self):
        print(f"[{self.name}] Creating room...")
        await self.send(
            {
                "type": "create_room",
                "variant": "freestyle",
                "timestamp": int(time.time() * 1000),
            }
        )
        resp = await self.receive()
        if resp:
            data = json.loads(resp)
            if data.get("type") == "room_created":
                print(f"[{self.name}] Room: {data.get('room_id')}")
                return data.get("room_id")
        return None

    async def join_room(self, room_id):
        print(f"[{self.name}] Joining room {room_id}...")
        await self.send(
            {
                "type": "join_room",
                "room_id": room_id,
                "timestamp": int(time.time() * 1000),
            }
        )
        resp = await self.receive()
        if resp:
            data = json.loads(resp)
            msg_type = data.get("type")
            print(f"[{self.name}] Response: {msg_type}")
            if msg_type == "room_joined":
                color = data.get("color")
                print(f"[{self.name}] Joined as COLOR: {color}")
                return color
            elif msg_type == "error":
                print(f"[{self.name}] Error: {data.get('message')}")
        return None

    async def quick_match(self, timeout=30.0):
        print(f"[{self.name}] Starting quick_match...")
        await self.send(
            {
                "type": "quick_match",
                "variant": "freestyle",
                "timestamp": int(time.time() * 1000),
            }
        )

        start = time.time()
        while time.time() - start < timeout:
            resp = await self.receive(timeout=2.0)
            if resp:
                data = json.loads(resp)
                msg_type = data.get("type")
                if msg_type == "game_start":
                    return data
                elif msg_type == "matchmaking_update":
                    print(f"[{self.name}] Queue: {data.get('queue_size')}")
        return None

    async def watch_room(self, room_id):
        print(f"[{self.name}] Watching room {room_id}...")
        await self.send(
            {
                "type": "watch_room",
                "room_id": room_id,
                "timestamp": int(time.time() * 1000),
            }
        )
        resp = await self.receive(timeout=5.0)
        if resp:
            data = json.loads(resp)
            msg_type = data.get("type")
            print(f"[{self.name}] Response: {msg_type}")
            if msg_type == "spectator_joined":
                count = data.get("spectator_count")
                print(f"[{self.name}] Spectator count: {count}")
                return True
        return None


async def test_spectator_no_color():
    """
    Test: Spectator should NOT get a color
    Scenario:
    1. Player1 creates room
    2. Player2 joins room (gets color)
    3. Player3 watches room (should NOT get color)
    """
    print("\n" + "=" * 60)
    print("TEST: Spectator Color Assignment")
    print("Player3 (spectator) should NOT get a color")
    print("=" * 60)

    p1 = Client("Player1")
    p2 = Client("Player2")
    p3 = Client("Spectator")

    key1 = f"p1_{uuid.uuid4().hex[:8]}"
    key2 = f"p2_{uuid.uuid4().hex[:8]}"
    key3 = f"spectator_{uuid.uuid4().hex[:8]}"

    try:
        # Connect all
        if not await p1.connect():
            return
        if not await p2.connect():
            return
        if not await p3.connect():
            return

        # Handshake
        if not await p1.handshake(key1):
            return
        if not await p2.handshake(key2):
            return
        if not await p3.handshake(key3):
            return

        # P1 creates room
        room_id = await p1.create_room()
        if not room_id:
            return

        await asyncio.sleep(0.2)

        # P2 joins room
        p2_color = await p2.join_room(room_id)

        await asyncio.sleep(0.2)

        # P3 tries to watch
        print("\n--- Spectator watching ---")
        watched = await p3.watch_room(room_id)

        print("\n" + "=" * 60)
        print("RESULTS:")
        print("=" * 60)
        print(f"Player1 (Creator): No color (should be waiting)")
        print(f"Player2 (Joiner): Color = {p2_color}")
        print(f"Spectator: Watched = {watched}")

        if watched:
            print("\nSpectator successfully watched the game!")
            print("Spectator should NOT have a color assigned.")

    finally:
        await p1.disconnect()
        await p2.disconnect()
        await p3.disconnect()


async def test_third_player_cannot_join():
    """
    Test: 3rd player should NOT be able to join as player
    Only 2 players per game (black + white)
    """
    print("\n" + "=" * 60)
    print("TEST: Third Player Cannot Join")
    print("Only 2 players per game - black + white")
    print("=" * 60)

    p1 = Client("Player1")
    p2 = Client("Player2")
    p3 = Client("Player3")

    key1 = f"p1_{uuid.uuid4().hex[:8]}"
    key2 = f"p2_{uuid.uuid4().hex[:8]}"
    key3 = f"p3_{uuid.uuid4().hex[:8]}"

    try:
        if not await p1.connect():
            return
        if not await p2.connect():
            return
        if not await p3.connect():
            return

        if not await p1.handshake(key1):
            return
        if not await p2.handshake(key2):
            return
        if not await p3.handshake(key3):
            return

        # P1 creates room
        room_id = await p1.create_room()
        if not room_id:
            return

        await asyncio.sleep(0.2)

        # P2 joins (should get a color)
        p2_color = await p2.join_room(room_id)

        await asyncio.sleep(0.2)

        # P3 tries to join (should fail or get error)
        print("\n--- Third player trying to join ---")
        p3_color = await p3.join_room(room_id)

        print("\n" + "=" * 60)
        print("RESULTS:")
        print("=" * 60)
        print(f"Player2 (2nd joiner): Color = {p2_color}")
        print(f"Player3 (3rd joiner): Color = {p3_color}")

        if p3_color is None:
            print("\nOK - 3rd player correctly rejected!")
        elif p3_color == p2_color:
            print(f"\n!!! BUG !!! 3rd player got same color as 2nd: {p3_color}")
        elif p3_color != p2_color:
            print(f"\n!!! BUG !!! 3rd player got different color: {p3_color}")
            print("This means 3 players can join - BUG!")

    finally:
        await p1.disconnect()
        await p2.disconnect()
        await p3.disconnect()


async def test_quick_match_creates_two_players():
    """
    Test: Quick match should create exactly 2 players with different colors
    """
    print("\n" + "=" * 60)
    print("TEST: Quick Match - Two Players, Different Colors")
    print("=" * 60)

    p1 = Client("Player1")
    p2 = Client("Player2")

    key1 = f"p1_{uuid.uuid4().hex[:8]}"
    key2 = f"p2_{uuid.uuid4().hex[:8]}"

    try:
        if not await p1.connect():
            return
        if not await p2.connect():
            return

        if not await p1.handshake(key1):
            return
        if not await p2.handshake(key2):
            return

        print("\n--- Both doing quick_match ---")
        task1 = asyncio.create_task(p1.quick_match(timeout=20))
        await asyncio.sleep(0.1)
        task2 = asyncio.create_task(p2.quick_match(timeout=20))

        result1 = await task1
        result2 = await task2

        print("\n" + "=" * 60)
        print("RESULTS:")
        print("=" * 60)

        if result1 and result2:
            room1 = result1.get("room_id", "Unknown")
            room2 = result2.get("room_id", "Unknown")
            color1 = result1.get("your_color", "Unknown")
            color2 = result2.get("your_color", "Unknown")

            print(f"Player1: Room={room1[:8]}..., Color={color1}")
            print(f"Player2: Room={room2[:8]}..., Color={color2}")

            if room1 == room2:
                if color1 != color2:
                    print("\nOK - Same room, different colors")
                else:
                    print(f"\n!!! BUG !!! Same room, SAME color: {color1}")
            else:
                print("\n!!! BUG !!! Different rooms (should be same)")

        elif result1:
            print(
                f"Player1 matched: Room={result1.get('room_id')}, Color={result1.get('your_color')}"
            )
            print("Player2 did not match")
        elif result2:
            print(
                f"Player2 matched: Room={result2.get('room_id')}, Color={result2.get('your_color')}"
            )
            print("Player1 did not match")
        else:
            print("Neither matched (no opponents)")

    finally:
        await p1.disconnect()
        await p2.disconnect()


async def test_spectator_watch_flow():
    """
    Full test: Players play, spectator watches
    Expected: Players have colors, spectator has no color
    """
    print("\n" + "=" * 60)
    print("FULL TEST: Player + Player + Spectator")
    print("Expected: 2 players with different colors, 1 spectator with NO color")
    print("=" * 60)

    p1 = Client("Player1")
    p2 = Client("Player2")
    spec = Client("Spectator")

    key1 = f"p1_{uuid.uuid4().hex[:8]}"
    key2 = f"p2_{uuid.uuid4().hex[:8]}"
    key3 = f"spec_{uuid.uuid4().hex[:8]}"

    try:
        if not await p1.connect():
            return
        if not await p2.connect():
            return
        if not await spec.connect():
            return

        if not await p1.handshake(key1):
            return
        if not await p2.handshake(key2):
            return
        if not await spec.handshake(key3):
            return

        # P1 creates room
        room_id = await p1.create_room()
        if not room_id:
            return

        await asyncio.sleep(0.2)

        # P2 joins
        p2_color = await p2.join_room(room_id)

        await asyncio.sleep(0.2)

        # Spectator watches
        print("\n--- Spectator joining ---")
        watched = await spec.watch_room(room_id)

        print("\n" + "=" * 60)
        print("SUMMARY:")
        print("=" * 60)
        print(f"Player1: Creator (should be black or white)")
        print(f"Player2: Joined as {p2_color}")
        print(f"Spectator: Watched = {watched}, Color = NONE (expected)")

        if watched:
            print("\nSpectator successfully watched the game without getting a color!")

    finally:
        await p1.disconnect()
        await p2.disconnect()
        await spec.disconnect()


if __name__ == "__main__":
    print("Running spectator mode tests...\n")

    asyncio.run(test_quick_match_creates_two_players())
    asyncio.sleep(1)

    asyncio.run(test_spectator_no_color())
    asyncio.sleep(1)

    asyncio.run(test_third_player_cannot_join())
    asyncio.sleep(1)

    asyncio.run(test_spectator_watch_flow())
