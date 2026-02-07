#!/usr/bin/env python3
"""
Test Script: Same Color Matching Bug

Tests if two players with the same color can be matched into the same game.
This tests for a potential bug where both players might get "black" or "white" in the same game.

Usage:
    python3 test_same_color_match.py [ws://server:port/ws]
"""

import asyncio
import json
import logging
import sys
import time
import uuid
from typing import Optional

# Try to import websockets
try:
    import websockets
except ImportError:
    import subprocess

    subprocess.run([sys.executable, "-m", "pip", "install", "websockets", "-q"])
    import websockets

# Configure logging
logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(message)s",
    datefmt="%H:%M:%S",
)
logger = logging.getLogger("SameColorTest")

DEFAULT_SERVER_URL = "ws://192.168.1.188:8765/ws"


class GomokuClient:
    def __init__(self, name: str, server_url: str):
        self.name = name
        self.server_url = server_url
        self.ws = None
        self.player_id: Optional[str] = None
        self.elo = 0
        self.messages = []

    async def connect(self) -> bool:
        try:
            self.ws = await asyncio.wait_for(
                websockets.connect(self.server_url), timeout=10.0
            )
            logger.info(f"[{self.name}] Connected")
            return True
        except Exception as e:
            logger.error(f"[{self.name}] Connect failed: {e}")
            return False

    async def disconnect(self):
        if self.ws:
            await self.ws.close()
            self.ws = None
            logger.info(f"[{self.name}] Disconnected")

    async def send(self, message: dict):
        if self.ws:
            await self.ws.send(json.dumps(message))

    async def receive(self, timeout: float = 5.0):
        try:
            return await asyncio.wait_for(self.ws.recv(), timeout=timeout)
        except asyncio.TimeoutError:
            return None

    async def handshake(self, public_key: str) -> bool:
        logger.info(f"[{self.name}] Sending handshake...")
        await self.send(
            {
                "type": "handshake",
                "public_key": public_key,
                "timestamp": int(time.time() * 1000),
            }
        )
        response = await self.receive()
        if response:
            data = json.loads(response)
            if data.get("type") == "handshake_ok":
                self.player_id = data.get("your_id")
                self.elo = data.get("your_elo", 1000)
                logger.info(
                    f"[{self.name}] Handshake OK! ID: {self.player_id[:30]}..., ELO: {self.elo}"
                )
                self.messages.append(("handshake_ok", data))
                return True
        logger.error(f"[{self.name}] Handshake failed")
        return False

    async def quick_match(self, variant: str = "freestyle", timeout: float = 30.0):
        logger.info(f"[{self.name}] Starting quick match...")
        await self.send(
            {
                "type": "quick_match",
                "variant": variant,
                "timestamp": int(time.time() * 1000),
            }
        )

        start_time = time.time()
        while time.time() - start_time < timeout:
            response = await self.receive(timeout=2.0)
            if response:
                data = json.loads(response)
                msg_type = data.get("type")
                self.messages.append((msg_type, data))
                logger.info(f"[{self.name}] Received: {msg_type}")

                if msg_type == "game_start":
                    return data
                elif msg_type == "matchmaking_update":
                    status = data.get("status")
                    queue = data.get("queue_size")
                    logger.info(f"[{self.name}] Matchmaking: {status}, Queue: {queue}")
            else:
                await asyncio.sleep(0.1)

        logger.warning(f"[{self.name}] Matchmaking timed out")
        return None

    async def create_room(self, variant: str = "freestyle") -> Optional[str]:
        logger.info(f"[{self.name}] Creating room...")
        await self.send(
            {
                "type": "create_room",
                "variant": variant,
                "timestamp": int(time.time() * 1000),
            }
        )
        response = await self.receive()
        if response:
            data = json.loads(response)
            if data.get("type") == "room_created":
                room_id = data.get("room_id")
                logger.info(f"[{self.name}] Room created: {room_id}")
                return room_id
        return None

    async def join_room(self, room_id: str) -> bool:
        logger.info(f"[{self.name}] Joining room {room_id}...")
        await self.send(
            {
                "type": "join_room",
                "room_id": room_id,
                "timestamp": int(time.time() * 1000),
            }
        )
        response = await self.receive()
        if response:
            data = json.loads(response)
            if data.get("type") == "room_joined":
                color = data.get("color")
                logger.info(f"[{self.name}] Joined as {color}")
                self.messages.append(("room_joined", data))
                return True
        return False


async def test_same_color_quick_match():
    """
    Test: Two players with SAME public key try to quick_match
    Expected: They should NOT be able to match together (server should prevent this)
    Bug scenario: Both get game_start with the SAME color (both black or both white)
    """
    logger.info("=" * 60)
    logger.info("TEST: Same Color Quick Match Bug")
    logger.info("Two players with SAME public key try to quick_match")
    logger.info("=" * 60)

    # Use the same public key for both players (simulating same user/bug)
    same_public_key = f"test_same_user_{uuid.uuid4().hex[:32]}"

    client1 = GomokuClient("Client1", DEFAULT_SERVER_URL)
    client2 = GomokuClient("Client2", DEFAULT_SERVER_URL)

    try:
        # Connect both
        if not await client1.connect():
            logger.error("Client1 failed to connect")
            return False
        if not await client2.connect():
            logger.error("Client2 failed to connect")
            return False

        # Handshake with SAME public key
        if not await client1.handshake(same_public_key):
            return False
        if not await client2.handshake(same_public_key):
            return False

        # Both start quick match at the same time
        logger.info("\n--- Both clients starting quick match simultaneously ---")

        # Start both matches concurrently
        match1_task = asyncio.create_task(client1.quick_match(timeout=20.0))
        await asyncio.sleep(0.1)  # Small delay
        match2_task = asyncio.create_task(client2.quick_match(timeout=20.0))

        # Wait for both to complete
        result1 = await match1_task
        result2 = await match2_task

        logger.info("\n" + "=" * 60)
        logger.info("RESULTS:")
        logger.info("=" * 60)

        if result1 and result2:
            room1 = result1.get("room_id", "Unknown")
            room2 = result2.get("room_id", "Unknown")
            color1 = result1.get("your_color", "Unknown")
            color2 = result2.get("your_color", "Unknown")

            logger.info(f"[Client1] Room: {room1}, Color: {color1}")
            logger.info(f"[Client2] Room: {room2}, Color: {color2}")

            # Check for same color bug
            if room1 == room2:
                logger.error(f"\n!!! BUG DETECTED !!!")
                logger.error(f"Same public key matched into SAME room: {room1}")
                if color1 == color2:
                    logger.error(f"SAME COLOR BUG: Both players got color '{color1}'!")
                    logger.error(
                        "This is a CRITICAL BUG - both players can't play as the same color!"
                    )
                    return True  # Bug found
                else:
                    logger.warning(
                        f"Same room but different colors (correct): {color1} vs {color2}"
                    )
            else:
                logger.info(f"\nPlayers matched into different rooms (correct)")
                logger.info(f"Room1: {room1}")
                logger.info(f"Room2: {room2}")

            if color1 == color2 == "black":
                logger.error("\n!!! BUG DETECTED !!!")
                logger.error("Both players got BLACK color!")
                return True
            elif color1 == color2 == "white":
                logger.error("\n!!! BUG DETECTED !!!")
                logger.error("Both players got WHITE color!")
                return True

        elif result1:
            logger.info(f"[Client1] Matched: {result1}")
            logger.info("[Client2] Did not match (expected if no opponent)")
        elif result2:
            logger.info(f"[Client2] Matched: {result2}")
            logger.info("[Client1] Did not match (expected if no opponent)")
        else:
            logger.info("Neither client matched (expected if no other players)")

        return False  # No bug found in this test

    finally:
        await client1.disconnect()
        await client2.disconnect()


async def test_same_color_room_join():
    """
    Test: Two players create/join rooms with same color assignment
    Bug scenario: Both get assigned "black" or both get "white" in room
    """
    logger.info("\n" + "=" * 60)
    logger.info("TEST: Same Color Room Join Bug")
    logger.info("Two players try to join same room with same color")
    logger.info("=" * 60)

    client1 = GomokuClient("Creator", DEFAULT_SERVER_URL)
    client2 = GomokuClient("Joiner", DEFAULT_SERVER_URL)

    try:
        if not await client1.connect():
            return False
        if not await client2.connect():
            return False

        public_key1 = f"creator_{uuid.uuid4().hex[:16]}"
        public_key2 = f"joiner_{uuid.uuid4().hex[:16]}"

        if not await client1.handshake(public_key1):
            return False
        if not await client2.handshake(public_key2):
            return False

        # Client1 creates a room
        room_id = await client1.create_room()
        if not room_id:
            logger.error("Failed to create room")
            return False

        # Client2 joins the room
        if not await client2.join_room(room_id):
            logger.error("Failed to join room")
            return False

        # Now let's try a 3rd player joining the same room
        client3 = GomokuClient("Joiner3", DEFAULT_SERVER_URL)
        await client3.connect()

        public_key3 = f"joiner3_{uuid.uuid4().hex[:16]}"
        await client3.handshake(public_key3)

        # Try to join same room - should this be allowed?
        logger.info("\n--- Testing if 3rd player can join same room ---")
        await client3.send(
            {
                "type": "join_room",
                "room_id": room_id,
                "timestamp": int(time.time() * 1000),
            }
        )

        response = await asyncio.wait_for(client3.receive(), timeout=3.0)
        if response:
            data = json.loads(response)
            logger.info(f"[Joiner3] Response: {data.get('type')}")
            if data.get("type") == "room_joined":
                logger.warning(
                    f"[Joiner3] Joined room {room_id} - This might be a bug if >2 players in same room!"
                )

        await client3.disconnect()

        # Check results
        creator_color = None
        joiner_color = None

        for msg_type, data in client1.messages:
            if msg_type == "room_joined":
                creator_color = data.get("color")

        for msg_type, data in client2.messages:
            if msg_type == "room_joined":
                joiner_color = data.get("color")

        logger.info(f"\n[Creator] Color: {creator_color}")
        logger.info(f"[Joiner] Color: {joiner_color}")

        if creator_color == joiner_color:
            logger.error("\n!!! BUG DETECTED !!!")
            logger.error(f"Both players got the SAME color: {creator_color}")
            return True

        return False

    finally:
        await client1.disconnect()
        await client2.disconnect()


async def test_rapid_room_creation_bug():
    """
    Test: Rapid room creation/joining might cause color assignment bug
    Bug scenario: Race condition causes both players to get "black"
    """
    logger.info("\n" + "=" * 60)
    logger.info("TEST: Rapid Room Creation Race Condition")
    logger.info("Create room -> Immediately try to join as opponent")
    logger.info("=" * 60)

    client = GomokuClient("RapidTest", DEFAULT_SERVER_URL)

    try:
        if not await client.connect():
            return False

        public_key = f"rapid_{uuid.uuid4().hex[:16]}"
        if not await client.handshake(public_key):
            return False

        # Create room and immediately try to join it
        room_id = await client.create_room()
        if not room_id:
            return False

        # Immediately try to join own room
        await asyncio.sleep(0.05)  # Tiny delay
        await client.send(
            {
                "type": "join_room",
                "room_id": room_id,
                "timestamp": int(time.time() * 1000),
            }
        )

        response = await asyncio.wait_for(client.receive(timeout=3.0), timeout=5.0)
        if response:
            data = json.loads(response)
            msg_type = data.get("type")
            logger.info(f"Response: {msg_type}")
            if msg_type == "room_joined":
                color = data.get("color")
                logger.info(f"Player joined own room as: {color}")
                # Now we have a room with one player who is both black and white
                # This is a bug

        return False

    finally:
        await client.disconnect()


async def run_all_tests():
    """Run all same-color bug tests"""
    logger.info("\n" + "=" * 60)
    logger.info("SAME COLOR MATCHING BUG TESTS")
    logger.info("Testing for color assignment bugs in matching")
    logger.info("=" * 60 + "\n")

    bugs_found = []

    # Test 1: Same color quick match
    bug = await test_same_color_quick_match()
    if bug:
        bugs_found.append("Same public key quick_match -> Same room, same color")
    await asyncio.sleep(1)

    # Test 2: Same color room join
    bug = await test_same_color_room_join()
    if bug:
        bugs_found.append("Room join -> Same color assignment")
    await asyncio.sleep(1)

    # Test 3: Rapid room creation
    await test_rapid_room_creation_bug()
    await asyncio.sleep(1)

    # Summary
    logger.info("\n" + "=" * 60)
    logger.info("TEST SUMMARY")
    logger.info("=" * 60)

    if bugs_found:
        logger.error(f"\n!!! {len(bugs_found)} BUGS FOUND !!!")
        for i, bug in enumerate(bugs_found, 1):
            logger.error(f"  {i}. {bug}")
    else:
        logger.info("\nNo obvious same-color bugs detected in basic tests.")
        logger.info(
            "Note: This doesn't guarantee absence of bugs - manual testing recommended."
        )

    return bugs_found


if __name__ == "__main__":
    server_url = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_SERVER_URL
    logger.info(f"Server: {server_url}\n")

    try:
        bugs = asyncio.run(run_all_tests())
        sys.exit(1 if bugs else 0)
    except KeyboardInterrupt:
        logger.info("Tests interrupted")
        sys.exit(1)
    except Exception as e:
        logger.error(f"Tests failed: {e}", exc_info=True)
        sys.exit(1)
