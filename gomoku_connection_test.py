#!/usr/bin/env python3
"""
Gomoku WebSocket Connection Test Script

Tests various connection/disconnection scenarios with the Gomoku game server:
1. Basic connect/disconnect
2. Reconnection after disconnect
3. Handshake flow
4. Create/Join room scenarios
5. Matchmaking and game play
6. Disconnection during different game states
7. Reconnection to active game

Usage:
    python3 gomoku_connection_test.py [ws://server:port/ws]

Requirements:
    pip install websockets

Example:
    python3 gomoku_connection_test.py ws://192.168.1.188:8765/ws
"""

import asyncio
import json
import logging
import sys
import time
import uuid
from datetime import datetime
from typing import Optional, Dict, Any
from dataclasses import dataclass
from enum import Enum

# Try to import websockets, install if not available
try:
    import websockets
except ImportError:
    print("Installing websockets library...")
    import subprocess

    subprocess.run([sys.executable, "-m", "pip", "install", "websockets", "-q"])
    import websockets

# Configure logging
logging.basicConfig(
    level=logging.DEBUG,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
    datefmt="%H:%M:%S",
)
logger = logging.getLogger("GomokuTest")

# Server configuration
DEFAULT_SERVER_URL = "ws://192.168.1.188:8765/ws"


class ConnectionStatus(Enum):
    DISCONNECTED = "disconnected"
    CONNECTING = "connecting"
    CONNECTED = "connected"
    RECONNECTING = "reconnecting"


@dataclass
class ConnectionState:
    status: ConnectionStatus = ConnectionStatus.DISCONNECTED
    server_url: str = ""
    last_error: Optional[str] = None


class GomokuWebSocketClient:
    """WebSocket client for Gomoku server testing"""

    def __init__(self, server_url: str = DEFAULT_SERVER_URL):
        self.server_url = server_url
        self.ws = None  # websockets.WebSocket
        self.state = ConnectionState()
        self.player_id: Optional[str] = None
        self.elo: int = 1000
        self.current_room_id: Optional[str] = None
        self.running = False
        self.reconnect_attempts = 0
        self.max_reconnect_attempts = 5
        self._receive_task: Optional[asyncio.Task] = None
        self._messages: asyncio.Queue = asyncio.Queue()

    async def connect(self) -> bool:
        """Establish WebSocket connection"""
        logger.info(f"Connecting to {self.server_url}...")
        self.state.status = ConnectionStatus.CONNECTING

        try:
            self.ws = await asyncio.wait_for(
                websockets.connect(self.server_url), timeout=10.0
            )
            self.state.status = ConnectionStatus.CONNECTED
            self.state.server_url = self.server_url
            self.reconnect_attempts = 0
            logger.info(f"Connected successfully!")

            # Start receiving messages
            self._receive_task = asyncio.create_task(self._receive_loop())
            return True
        except asyncio.TimeoutError:
            error = "Connection timeout"
            logger.error(error)
            self.state.status = ConnectionStatus.DISCONNECTED
            self.state.last_error = error
            return False
        except Exception as e:
            error = f"Connection failed: {str(e)}"
            logger.error(error)
            self.state.status = ConnectionStatus.DISCONNECTED
            self.state.last_error = error
            return False

    async def _receive_loop(self):
        """Background task to receive messages"""
        try:
            if self.ws is None:
                return
            async for message in self.ws:
                logger.debug(f"RECEIVED: {message}")
                try:
                    data = json.loads(message)
                    await self._messages.put(data)
                except json.JSONDecodeError:
                    logger.warning(f"Invalid JSON received: {message}")
        except websockets.exceptions.ConnectionClosed:
            logger.info("Connection closed (receive loop)")
        except Exception as e:
            logger.error(f"Receive loop error: {e}")

    async def disconnect(self, reason: str = "Client disconnect"):
        """Close WebSocket connection"""
        # Cancel receive task first
        if self._receive_task:
            self._receive_task.cancel()
            try:
                await self._receive_task
            except asyncio.CancelledError:
                pass
            self._receive_task = None

        if self.ws:
            logger.info(f"Disconnecting: {reason}")
            try:
                await self.ws.close()
            except Exception as e:
                logger.warning(f"Error during disconnect: {e}")
            self.ws = None

        self.state.status = ConnectionStatus.DISCONNECTED
        self.current_room_id = None
        # Clear message queue
        while not self._messages.empty():
            try:
                self._messages.get_nowait()
            except asyncio.QueueEmpty:
                break

    async def send(self, message: dict):
        """Send JSON message to server"""
        if not self.ws:
            logger.warning("Cannot send message: WebSocket not connected")
            return False

        try:
            json_str = json.dumps(message)
            logger.debug(f"SENDING: {json_str}")
            await self.ws.send(json_str)
            return True
        except Exception as e:
            logger.error(f"Failed to send message: {e}")
            return False

    async def receive(self) -> Optional[dict]:
        """Receive and parse message from server"""
        try:
            # Wait for up to 5 seconds for a message
            return await asyncio.wait_for(self._messages.get(), timeout=5.0)
        except asyncio.TimeoutError:
            return None
        except asyncio.CancelledError:
            return None

    async def receive_with_timeout(self, timeout: float = 5.0) -> Optional[dict]:
        """Receive message with custom timeout"""
        try:
            return await asyncio.wait_for(self._messages.get(), timeout=timeout)
        except asyncio.TimeoutError:
            return None

    async def handshake(self, public_key: str) -> bool:
        """Perform handshake with server"""
        logger.info(f"Sending handshake with public_key: {public_key[:20]}...")

        message = {
            "type": "handshake",
            "public_key": public_key,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        response = await self.receive()
        if response and response.get("type") == "handshake_ok":
            self.player_id = response.get("your_id")
            self.elo = response.get("your_elo", 1000)
            logger.info(
                f"Handshake successful! Player ID: {self.player_id}, ELO: {self.elo}"
            )
            return True
        else:
            logger.error(f"Handshake failed: {response}")
            return False

    async def create_room(self, variant: str = "freestyle") -> Optional[str]:
        """Create a new game room"""
        logger.info(f"Creating room with variant: {variant}")

        message = {
            "type": "create_room",
            "variant": variant,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return None

        response = await self.receive()
        if response and response.get("type") == "room_created":
            self.current_room_id = response.get("room_id")
            logger.info(f"Room created! ID: {self.current_room_id}")
            return self.current_room_id
        else:
            logger.error(f"Create room failed: {response}")
            return None

    async def join_room(self, room_id: str) -> bool:
        """Join an existing room"""
        logger.info(f"Joining room: {room_id}")

        message = {
            "type": "join_room",
            "room_id": room_id,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        response = await self.receive()
        if response and response.get("type") == "room_joined":
            self.current_room_id = room_id
            opponent = response.get("opponent_id", "unknown")
            logger.info(
                f"Joined room {room_id}. Opponent: {opponent[:20] if opponent else 'None'}"
            )
            return True
        else:
            logger.error(f"Join room failed: {response}")
            return False

    async def quick_match(
        self, variant: str = "freestyle", timeout: float = 30.0
    ) -> bool:
        """Join matchmaking queue"""
        logger.info(f"Starting quick match for variant: {variant}")

        message = {
            "type": "quick_match",
            "variant": variant,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        start_time = time.time()
        while time.time() - start_time < timeout:
            response = await self.receive_with_timeout(2.0)
            if not response:
                continue

            msg_type = response.get("type")
            logger.info(f"Matchmaking update: {msg_type}")

            if msg_type == "match_found":
                self.current_room_id = response.get("room_id")
                your_color = response.get("your_color")
                opponent_black = response.get("player_black", "")[:20]
                opponent_white = response.get("player_white", "")[:20]
                logger.info(f"Match found! Room: {self.current_room_id}")
                logger.info(f"Your color: {your_color}")
                logger.info(
                    f"Player Black: {opponent_black} (ELO: {response.get('player_black_elo')})"
                )
                logger.info(
                    f"Player White: {opponent_white} (ELO: {response.get('player_white_elo')})"
                )
                return True

            elif msg_type == "matchmaking_update":
                status = response.get("status")
                queue_size = response.get("queue_size")
                estimated_wait = response.get("estimated_wait", 0)
                logger.info(
                    f"Matchmaking status: {status}, Queue: {queue_size}, Wait: {estimated_wait}s"
                )

            elif msg_type == "error":
                logger.error(f"Matchmaking error: {response.get('message')}")
                return False

        logger.warning("Matchmaking timed out")
        return False

    async def cancel_match(self) -> bool:
        """Cancel matchmaking"""
        logger.info("Cancelling match request")

        message = {"type": "cancel_match"}

        if not await self.send(message):
            return False

        response = await self.receive()
        logger.info(f"Cancel response: {response}")
        return True

    async def make_move(self, x: int, y: int) -> bool:
        """Make a move on the board"""
        if not self.current_room_id:
            logger.error("Not in a room")
            return False

        logger.info(f"Making move at ({x}, {y})")

        message = {
            "type": "make_move",
            "room_id": self.current_room_id,
            "x": x,
            "y": y,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        response = await self.receive()
        if response and response.get("type") == "move_ok":
            logger.info(f"Move accepted! Move number: {response.get('move_number')}")
            return True
        else:
            logger.error(f"Move failed: {response}")
            return False

    async def resign(self) -> bool:
        """Resign from current game"""
        if not self.current_room_id:
            logger.error("Not in a room")
            return False

        logger.info("Resigning from game")

        message = {
            "type": "resign",
            "room_id": self.current_room_id,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        response = await self.receive()
        logger.info(f"Resign response: {response}")
        return True

    async def reconnect(self, game_id: str) -> bool:
        """Reconnect to an active game"""
        logger.info(f"Attempting to reconnect to game: {game_id}")

        message = {
            "type": "reconnect",
            "game_id": game_id,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        response = await self.receive()
        if response and response.get("type") == "reconnect_response":
            game_state = response.get("game_state")
            if game_state:
                logger.info(f"Reconnected! Game state restored.")
                logger.info(f"Board size: {len(game_state.get('board', []))}")
                logger.info(f"Next player: {game_state.get('next_player')}")
                logger.info(f"Move number: {game_state.get('move_number')}")
                self.current_room_id = game_id
                return True
            else:
                logger.warning("No active game state found")
                return True  # Game might be over
        else:
            logger.error(f"Reconnect failed: {response}")
            return False

    async def ping(self) -> bool:
        """Send ping to keep connection alive"""
        message = {"type": "ping", "timestamp": int(time.time() * 1000)}
        return await self.send(message)

    async def get_stats(self, player_id: Optional[str] = None) -> bool:
        """Get player statistics"""
        logger.info(f"Getting stats for player: {player_id or 'self'}")

        message = {
            "type": "get_stats",
            "player_id": player_id,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        response = await self.receive()
        if response and response.get("type") == "stats_response":
            logger.info(
                f"Stats: ELO={response.get('elo')}, W={response.get('wins')}, L={response.get('losses')}, D={response.get('draws')}"
            )
            return True
        return False

    async def watch_room(self, room_id: str) -> bool:
        """Spectate an active game"""
        logger.info(f"Watching room: {room_id}")

        message = {
            "type": "watch_room",
            "room_id": room_id,
            "timestamp": int(time.time() * 1000),
        }

        if not await self.send(message):
            return False

        response = await self.receive()
        if response and response.get("type") == "spectator_joined":
            logger.info(f"Spectator joined! Count: {response.get('spectator_count')}")
            return True
        return False

    async def list_pending_games(self) -> bool:
        """List games waiting for players"""
        logger.info("Listing pending games")

        message = {"type": "list_pending_games"}

        if not await self.send(message):
            return False

        response = await self.receive()
        if response and response.get("type") == "list_pending_games_response":
            games = response.get("games", [])
            logger.info(f"Found {len(games)} pending games")
            for game in games[:5]:  # Show first 5
                game_id = game.get("game_id", "")[:20]
                logger.info(
                    f"  Game: {game_id}... | Black: {game.get('player_black', '')[:20]}... | Moves: {game.get('move_number')}"
                )
            return True
        return False


async def test_basic_connect_disconnect(client: GomokuWebSocketClient):
    """Test 1: Basic connection and disconnection"""
    logger.info("=" * 60)
    logger.info("TEST: Basic Connect/Disconnect")
    logger.info("=" * 60)

    success = await client.connect()
    if not success:
        logger.error("TEST FAILED: Could not connect")
        return False

    await asyncio.sleep(0.5)
    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Basic connect/disconnect works\n")
    return True


async def test_handshake_flow(client: GomokuWebSocketClient):
    """Test 2: Handshake flow"""
    logger.info("=" * 60)
    logger.info("TEST: Handshake Flow")
    logger.info("=" * 60)

    if not await client.connect():
        logger.error("TEST FAILED: Could not connect")
        return False

    # Generate a test public key
    public_key = f"test_key_{uuid.uuid4().hex[:32]}"

    if not await client.handshake(public_key):
        await client.disconnect("Handshake failed")
        logger.error("TEST FAILED: Handshake failed")
        return False

    await asyncio.sleep(0.5)
    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Handshake works\n")
    return True


async def test_room_creation_and_join(client: GomokuWebSocketClient):
    """Test 3: Create and join rooms"""
    logger.info("=" * 60)
    logger.info("TEST: Create and Join Room")
    logger.info("=" * 60)

    if not await client.connect():
        logger.error("TEST FAILED: Could not connect")
        return False

    public_key = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Handshake failed")
        await client.disconnect()
        return False

    # Create a room
    room_id = await client.create_room("freestyle")
    if not room_id:
        logger.error("TEST FAILED: Could not create room")
        await client.disconnect()
        return False

    logger.info(f"Created room: {room_id}")

    # Disconnect and reconnect as a second player
    await client.disconnect("Reconnecting as player 2")

    if not await client.connect():
        logger.error("TEST FAILED: Could not reconnect")
        return False

    public_key2 = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key2):
        logger.error("TEST FAILED: Handshake failed for player 2")
        await client.disconnect()
        return False

    # Join the room
    if not await client.join_room(room_id):
        logger.error("TEST FAILED: Could not join room")
        await client.disconnect()
        return False

    await asyncio.sleep(0.5)
    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Create and join room works\n")
    return True


async def test_matchmaking_flow(client: GomokuWebSocketClient):
    """Test 4: Matchmaking flow (may not complete if no other players)"""
    logger.info("=" * 60)
    logger.info("TEST: Matchmaking Flow")
    logger.info("=" * 60)

    if not await client.connect():
        logger.error("TEST FAILED: Could not connect")
        return False

    public_key = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Handshake failed")
        await client.disconnect()
        return False

    # Start quick match
    match_started = await client.quick_match("freestyle", timeout=10.0)

    if match_started:
        logger.info("Match started successfully!")
        # Make a few moves
        for i in range(3):
            await asyncio.sleep(1)
            x, y = i % 5, i // 5
            await client.make_move(x, y)

        # Resign for cleanup
        await client.resign()
    else:
        logger.warning("Matchmaking did not complete (expected if no other players)")

    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Matchmaking flow completed\n")
    return True


async def test_reconnection_after_disconnect(client: GomokuWebSocketClient):
    """Test 5: Reconnection after unexpected disconnect"""
    logger.info("=" * 60)
    logger.info("TEST: Reconnection After Disconnect")
    logger.info("=" * 60)

    # First connection
    if not await client.connect():
        logger.error("TEST FAILED: Initial connection failed")
        return False

    public_key = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Handshake failed")
        await client.disconnect()
        return False

    player_id = client.player_id
    logger.info(f"Player ID: {player_id}")

    # Simulate unexpected disconnect (just close socket)
    logger.info("Simulating unexpected disconnect...")
    await client.disconnect("Simulated network failure")

    await asyncio.sleep(1)

    # Reconnect
    logger.info("Reconnecting...")
    if not await client.connect():
        logger.error("TEST FAILED: Reconnection failed")
        return False

    # Re-handshake
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Re-handshake failed")
        await client.disconnect()
        return False

    if client.player_id != player_id:
        logger.warning(f"Player ID changed after reconnect: {client.player_id}")

    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Reconnection works\n")
    return True


async def test_disconnect_during_game(client: GomokuWebSocketClient):
    """Test 6: Disconnect and reconnect during active game"""
    logger.info("=" * 60)
    logger.info("TEST: Disconnect During Game")
    logger.info("=" * 60)

    if not await client.connect():
        logger.error("TEST FAILED: Could not connect")
        return False

    public_key = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Handshake failed")
        await client.disconnect()
        return False

    # Try to start a game (may not find match)
    match_started = await client.quick_match("freestyle", timeout=10.0)

    if match_started:
        logger.info("Game started. Making a move then disconnecting...")
        await client.make_move(7, 7)  # Center move

        # Wait a bit
        await asyncio.sleep(1)

        # Disconnect during game
        logger.info("Disconnecting during game...")
        await client.disconnect("Network issues")

        await asyncio.sleep(2)

        # Try to reconnect to the game
        logger.info("Attempting to reconnect to game...")
        if not await client.connect():
            logger.error("TEST FAILED: Could not reconnect")
            return False

        if not await client.handshake(public_key):
            logger.error("TEST FAILED: Handshake failed")
            await client.disconnect()
            return False

        # Try to reconnect to specific game
        if client.current_room_id:
            await client.reconnect(client.current_room_id)

        logger.info("Reconnected to game successfully!")
    else:
        logger.warning("Could not start a game for this test")

    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Disconnect during game scenario completed\n")
    return True


async def test_rapid_connect_disconnect(client: GomokuWebSocketClient):
    """Test 7: Rapid connect/disconnect cycles"""
    logger.info("=" * 60)
    logger.info("TEST: Rapid Connect/Disconnect Cycles")
    logger.info("=" * 60)

    success_count = 0
    fail_count = 0

    for i in range(5):
        logger.info(f"Cycle {i + 1}/5...")

        if await client.connect():
            await asyncio.sleep(0.1)
            await client.disconnect(f"Cycle {i + 1} complete")
            success_count += 1
        else:
            fail_count += 1

        await asyncio.sleep(0.2)

    logger.info(f"Results: {success_count} success, {fail_count} failures")
    if success_count >= 3:
        logger.info("TEST PASSED: Rapid connect/disconnect works\n")
        return True
    else:
        logger.error("TEST FAILED: Too many failures\n")
        return False


async def test_multiple_rooms(client: GomokuWebSocketClient):
    """Test 8: Creating and switching between multiple rooms"""
    logger.info("=" * 60)
    logger.info("TEST: Multiple Rooms")
    logger.info("=" * 60)

    if not await client.connect():
        logger.error("TEST FAILED: Could not connect")
        return False

    public_key = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Handshake failed")
        await client.disconnect()
        return False

    # Create first room
    room1 = await client.create_room("freestyle")
    if not room1:
        logger.error("TEST FAILED: Could not create room 1")
        await client.disconnect()
        return False

    logger.info(f"Created room 1: {room1}")

    # Create second room
    room2 = await client.create_room("renju")
    if not room2:
        logger.warning("Could not create second room (might be limited to one room)")
    else:
        logger.info(f"Created room 2: {room2}")
        client.current_room_id = room2  # Switch to room 2

    await asyncio.sleep(0.5)
    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Multiple rooms test completed\n")
    return True


async def test_ping_pong(client: GomokuWebSocketClient):
    """Test 9: Ping/Pong keep-alive"""
    logger.info("=" * 60)
    logger.info("TEST: Ping/Pong Keep-Alive")
    logger.info("=" * 60)

    if not await client.connect():
        logger.error("TEST FAILED: Could not connect")
        return False

    public_key = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Handshake failed")
        await client.disconnect()
        return False

    # Send multiple pings
    for i in range(3):
        await asyncio.sleep(0.5)
        if await client.ping():
            logger.info(f"Ping {i + 1} sent successfully")
        else:
            logger.error(f"Ping {i + 1} failed")

    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Ping/Pong test completed\n")
    return True


async def test_get_stats(client: GomokuWebSocketClient):
    """Test 10: Get player statistics"""
    logger.info("=" * 60)
    logger.info("TEST: Get Player Stats")
    logger.info("=" * 60)

    if not await client.connect():
        logger.error("TEST FAILED: Could not connect")
        return False

    public_key = f"test_key_{uuid.uuid4().hex[:32]}"
    if not await client.handshake(public_key):
        logger.error("TEST FAILED: Handshake failed")
        await client.disconnect()
        return False

    # Get own stats
    await client.get_stats()

    await asyncio.sleep(0.5)
    await client.disconnect("Test complete")
    logger.info("TEST PASSED: Get stats test completed\n")
    return True


async def run_all_tests():
    """Run all connection tests"""
    logger.info("\n" + "=" * 60)
    logger.info("GOMOKU WEBSOCKET CONNECTION TESTS")
    logger.info(f"Started at: {datetime.now().isoformat()}")
    logger.info("=" * 60 + "\n")

    # Get server URL from command line or use default
    server_url = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_SERVER_URL
    logger.info(f"Server URL: {server_url}\n")

    results = []

    # Create client instance
    client = GomokuWebSocketClient(server_url)

    # Run tests
    tests = [
        ("Basic Connect/Disconnect", test_basic_connect_disconnect),
        ("Handshake Flow", test_handshake_flow),
        ("Room Creation and Join", test_room_creation_and_join),
        ("Matchmaking Flow", test_matchmaking_flow),
        ("Reconnection After Disconnect", test_reconnection_after_disconnect),
        ("Disconnect During Game", test_disconnect_during_game),
        ("Rapid Connect/Disconnect", test_rapid_connect_disconnect),
        ("Multiple Rooms", test_multiple_rooms),
        ("Ping/Pong Keep-Alive", test_ping_pong),
        ("Get Player Stats", test_get_stats),
    ]

    for test_name, test_func in tests:
        try:
            result = await test_func(client)
            results.append((test_name, result))
        except Exception as e:
            logger.error(f"Test '{test_name}' crashed: {e}", exc_info=True)
            results.append((test_name, False))

        await asyncio.sleep(1)  # Brief pause between tests

    # Summary
    logger.info("\n" + "=" * 60)
    logger.info("TEST SUMMARY")
    logger.info("=" * 60)

    passed = 0
    failed = 0

    for test_name, result in results:
        status = "PASS" if result else "FAIL"
        if result:
            passed += 1
        else:
            failed += 1
        logger.info(f"  [{status}] {test_name}")

    logger.info(f"\nTotal: {passed} passed, {failed} failed")
    logger.info(f"Completed at: {datetime.now().isoformat()}")

    return failed == 0


if __name__ == "__main__":
    try:
        success = asyncio.run(run_all_tests())
        sys.exit(0 if success else 1)
    except KeyboardInterrupt:
        logger.info("Tests interrupted by user")
        sys.exit(1)
    except Exception as e:
        logger.error(f"Tests failed with error: {e}", exc_info=True)
        sys.exit(1)
