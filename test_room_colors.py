#!/usr/bin/env python3
"""
Focused test: Room color assignment bug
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
        self.connected = False

    async def connect(self):
        try:
            self.ws = await asyncio.wait_for(
                websockets.connect(DEFAULT_SERVER_URL), timeout=10.0
            )
            self.connected = True
            print(f"[{self.name}] Connected")
            return True
        except Exception as e:
            print(f"[{self.name}] Connect failed: {e}")
            return False

    async def disconnect(self):
        if self.ws:
            await self.ws.close()
            self.ws = None
            self.connected = False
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
        print(f"[{self.name}] Sending handshake...")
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
                print(f"[{self.name}] Handshake OK, ID: {data.get('your_id')[:30]}...")
                return True
        print(f"[{self.name}] Handshake failed")
        return False

    async def create_room(self, variant="freestyle"):
        print(f"[{self.name}] Creating room...")
        await self.send(
            {
                "type": "create_room",
                "variant": variant,
                "timestamp": int(time.time() * 1000),
            }
        )
        resp = await self.receive()
        if resp:
            data = json.loads(resp)
            if data.get("type") == "room_created":
                print(f"[{self.name}] Room created: {data.get('room_id')}")
                return data.get("room_id")
        print(f"[{self.name}] Failed to create room")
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
            if data.get("type") == "room_joined":
                color = data.get("color")
                print(f"[{self.name}] Joined as {color}")
                return color
        print(f"[{self.name}] Failed to join")
        return None

    async def quick_match(self, timeout=30.0):
        """Send quick_match and wait for game_start"""
        print(f"[{self.name}] Starting quick match...")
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
                    print(f"[{self.name}] Matchmaking: {data.get('status')}")
            await asyncio.sleep(0.1)
        return None


async def test_room_colors():
    """Test room color assignment - TWO joiners same room"""
    print("\n" + "=" * 60)
    print("TEST: Two Joiners Same Room - Color Assignment")
    print("=" * 60)

    creator = Client("Creator")
    joiner1 = Client("Joiner1")
    joiner2 = Client("Joiner2")

    creator_key = f"creator_{uuid.uuid4().hex[:16]}"
    joiner1_key = f"joiner1_{uuid.uuid4().hex[:16]}"
    joiner2_key = f"joiner2_{uuid.uuid4().hex[:16]}"

    try:
        # Connect all
        if not await creator.connect():
            return
        if not await joiner1.connect():
            return
        if not await joiner2.connect():
            return

        # Handshake all
        if not await creator.handshake(creator_key):
            return
        if not await joiner1.handshake(joiner1_key):
            return
        if not await joiner2.handshake(joiner2_key):
            return

        # Creator creates room
        room_id = await creator.create_room()
        if not room_id:
            return

        # Wait a moment
        await asyncio.sleep(0.2)

        # Both joiners try to join the SAME room at the same time
        print("\n--- Both joiners trying to join same room simultaneously ---")
        task1 = asyncio.create_task(joiner1.join_room(room_id))
        await asyncio.sleep(0.1)
        task2 = asyncio.create_task(joiner2.join_room(room_id))

        color1 = await task1
        color2 = await task2

        print("\n" + "=" * 60)
        print("RESULTS:")
        print("=" * 60)
        print(f"Joiner1 color: {color1}")
        print(f"Joiner2 color: {color2}")

        if color1 and color2:
            if color1 == color2:
                print(f"\n!!! BUG !!! Both joiners got the SAME color: {color1}")
            else:
                print(f"\nOK - Different colors: {color1} vs {color2}")

    finally:
        await creator.disconnect()
        await joiner1.disconnect()
        await joiner2.disconnect()


async def test_quick_match_colors():
    """Test quick match color assignment"""
    print("\n" + "=" * 60)
    print("TEST: Quick Match - Same Room, Different Colors")
    print("=" * 60)

    client1 = Client("P1")
    client2 = Client("P2")

    key1 = f"p1_{uuid.uuid4().hex[:16]}"
    key2 = f"p2_{uuid.uuid4().hex[:16]}"

    try:
        if not await client1.connect():
            return
        if not await client2.connect():
            return

        if not await client1.handshake(key1):
            return
        if not await client2.handshake(key2):
            return

        # Both do quick match
        print("\n--- Both players doing quick_match ---")
        task1 = asyncio.create_task(client1.quick_match(timeout=20))
        await asyncio.sleep(0.1)
        task2 = asyncio.create_task(client2.quick_match(timeout=20))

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

            print(f"P1 Room: {room1}, Color: {color1}")
            print(f"P2 Room: {room2}, Color: {color2}")

            if room1 == room2:
                if color1 == color2:
                    print(f"\n!!! BUG !!! Same room AND same color!")
                else:
                    print(f"\nOK - Same room, different colors: {color1} vs {color2}")
            else:
                print(f"\nDifferent rooms: {room1[:8]}... vs {room2[:8]}...")
        elif result1:
            print(
                f"P1 matched: Room={result1.get('room_id')}, Color={result1.get('your_color')}"
            )
            print("P2 did not match (no opponent)")
        elif result2:
            print(
                f"P2 matched: Room={result2.get('room_id')}, Color={result2.get('your_color')}"
            )
            print("P1 did not match (no opponent)")
        else:
            print("Neither player matched (no opponents)")

    finally:
        await client1.disconnect()
        await client2.disconnect()


async def test_same_user_double_match():
    """Test: Same public key double match"""
    print("\n" + "=" * 60)
    print("TEST: Same User Double Match")
    print("Two clients with SAME public key doing quick_match")
    print("=" * 60)

    client1 = Client("SameUser1")
    client2 = Client("SameUser2")

    same_key = f"same_user_{uuid.uuid4().hex[:16]}"

    try:
        if not await client1.connect():
            return
        if not await client2.connect():
            return

        if not await client1.handshake(same_key):
            return
        if not await client2.handshake(same_key):
            return

        print("\n--- Both with SAME key doing quick_match ---")
        task1 = asyncio.create_task(client1.quick_match(timeout=15))
        await asyncio.sleep(0.1)
        task2 = asyncio.create_task(client2.quick_match(timeout=15))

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

            print(f"SameUser1 Room: {room1}, Color: {color1}")
            print(f"SameUser2 Room: {room2}, Color: {color2}")

            if room1 == room2 and color1 == color2:
                print(
                    f"\n!!! BUG !!! Same user matched with same user - same room, same color!"
                )
        elif result1:
            print(
                f"SameUser1 matched (SameUser2 rejected): Room={result1.get('room_id')}, Color={result1.get('your_color')}"
            )
            print("This is CORRECT - server rejected duplicate match")
        elif result2:
            print(
                f"SameUser2 matched (SameUser1 rejected): Room={result2.get('room_id')}, Color={result2.get('your_color')}"
            )
            print("This is CORRECT - server rejected duplicate match")
        else:
            print("Neither matched (server correctly prevented it)")

    finally:
        await client1.disconnect()
        await client2.disconnect()


if __name__ == "__main__":
    asyncio.run(test_room_colors())
    asyncio.run(test_quick_match_colors())
    asyncio.run(test_same_user_double_match())
