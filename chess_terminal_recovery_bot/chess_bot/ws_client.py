"""WebSocket client with recovery support, inspired by rainstorm-auto-bot ws_client.rs."""

import asyncio
import json
import logging
import os
import signal
import sys
import threading
import time
from contextlib import asynccontextmanager
from dataclasses import dataclass, field
from datetime import datetime, timedelta
from enum import Enum, auto
from pathlib import Path
from typing import Any, Callable, Dict, List, Optional, Tuple
import uuid
from urllib.parse import urljoin

import websockets
from websockets.exceptions import (
    ConnectionClosed,
    ConnectionClosedError,
)

from chess_bot.config import (
    DEFAULT_SERVER_URL,
    WEBSOCKET_RECEIVE_TIMEOUT_SECS,
    WEBSOCKET_PING_INTERVAL_SECS,
    INITIAL_RECONNECT_DELAY_SECS,
    MAX_RECONNECT_DELAY_SECS,
    MAX_RECONNECT_ATTEMPTS,
)
from chess_bot.state_machine import BotState

logger = logging.getLogger(__name__)


class WsMessageType(Enum):
    """WebSocket message types."""

    HANDSHAKE = "handshake"
    HANDSHAKE_OK = "handshake_ok"
    GAME_START = "game_start"
    YOUR_TURN = "your_turn"
    OPPONENT_MOVED = "opponent_moved"
    GAME_OVER = "game_over"
    MOVE_OK = "move_ok"
    ERROR = "error"
    PING = "ping"
    PONG = "pong"
    GET_TURN = "get_turn"
    TURN_INFO = "turn_info"
    CREATE_ROOM = "create_room"
    ROOM_CREATED = "room_created"
    JOIN_ROOM = "join_room"
    ROOM_JOINED = "room_joined"
    QUICK_MATCH = "quick_match"
    MATCH_FOUND = "match_found"
    RESIGN = "resign"
    RESUME_GAME = "resume_game"
    UNKNOWN = "unknown"


@dataclass
class WsMessage:
    """WebSocket message wrapper."""

    type: WsMessageType
    data: Dict[str, Any]
    raw: str
    timestamp: datetime = field(default_factory=datetime.now)

    @classmethod
    def from_json(cls, text: str) -> "WsMessage":
        try:
            data = json.loads(text)
            msg_type = data.get("type", "unknown")
            return cls(
                type=WsMessageType(msg_type)
                if msg_type in [e.value for e in WsMessageType]
                else WsMessageType.UNKNOWN,
                data=data,
                raw=text,
            )
        except (json.JSONDecodeError, ValueError) as e:
            logger.error(f"Failed to parse message: {e}")
            return cls(
                type=WsMessageType.UNKNOWN,
                data={},
                raw=text,
            )


@dataclass
class WsClientError:
    """WebSocket client error."""

    code: int
    message: str
    is_recoverable: bool = True


class ReconnectStrategy:
    """Reconnection strategy with exponential backoff."""

    def __init__(
        self,
        initial_delay: float = INITIAL_RECONNECT_DELAY_SECS,
        max_delay: float = MAX_RECONNECT_DELAY_SECS,
        max_attempts: int = MAX_RECONNECT_ATTEMPTS,
    ):
        self.initial_delay = initial_delay
        self.max_delay = max_delay
        self.max_attempts = max_attempts
        self.current_attempt = 0
        self.current_delay = initial_delay

    def reset(self) -> None:
        """Reset strategy to initial state."""
        self.current_attempt = 0
        self.current_delay = self.initial_delay

    def next_delay(self) -> Optional[float]:
        """Get next delay before reconnect attempt."""
        if self.current_attempt >= self.max_attempts:
            return None

        delay = self.current_delay
        self.current_attempt += 1
        self.current_delay = min(delay * 2, self.max_delay)
        return delay

    @property
    def can_retry(self) -> bool:
        """Check if more retry attempts are available."""
        return self.current_attempts < self.max_attempts

    @property
    def current_attempts(self) -> int:
        return self.current_attempt


class MessageQueue:
    """Thread-safe message queue for pending messages."""

    def __init__(self, max_size: int = 100):
        self._queue: List[WsMessage] = []
        self._lock = threading.Lock()
        self._max_size = max_size

    def put(self, message: WsMessage) -> None:
        """Add message to queue."""
        with self._lock:
            if len(self._queue) >= self._max_size:
                self._queue.pop(0)
            self._queue.append(message)

    def get_all(self) -> List[WsMessage]:
        """Get all messages and clear queue."""
        with self._lock:
            messages = self._queue.copy()
            self._queue.clear()
            return messages

    def clear(self) -> None:
        """Clear the queue."""
        with self._lock:
            self._queue.clear()

    def __len__(self) -> int:
        with self._lock:
            return len(self._queue)


class WebSocketClient:
    """WebSocket client with auto-reconnect and recovery support."""

    def __init__(
        self,
        server_url: str = DEFAULT_SERVER_URL,
        auto_reconnect: bool = True,
        reconnect_strategy: Optional[ReconnectStrategy] = None,
    ):
        self.server_url = server_url
        self.auto_reconnect = auto_reconnect
        self.reconnect_strategy = reconnect_strategy or ReconnectStrategy()
        self._websocket: Optional[WebSocketClientProtocol] = None
        self._player_id: Optional[str] = None
        self._room_id: Optional[str] = None
        self._message_handlers: Dict[WsMessageType, List[Callable]] = {}
        self._incoming_messages = asyncio.Queue()
        self._running = False
        self._receive_task: Optional[asyncio.Task] = None
        self._lock = threading.Lock()
        self._message_queue = MessageQueue()
        self._last_pong: Optional[datetime] = None
        self._ping_task: Optional[asyncio.Task] = None

    @property
    def player_id(self) -> Optional[str]:
        """Get player ID."""
        return self._player_id

    @player_id.setter
    def player_id(self, player_id: str) -> None:
        """Set player ID."""
        self._player_id = player_id

    @property
    def room_id(self) -> Optional[str]:
        """Get current room ID."""
        return self._room_id

    @room_id.setter
    def room_id(self, room_id: Optional[str]) -> None:
        """Set room ID."""
        self._room_id = room_id

    def is_connected(self) -> bool:
        """Check if connected to server."""
        return self._websocket is not None and self._websocket.open

    def register_handler(self, message_type: WsMessageType, handler: Callable) -> None:
        """Register a handler for a message type."""
        if message_type not in self._message_handlers:
            self._message_handlers[message_type] = []
        self._message_handlers[message_type].append(handler)

    async def connect(self) -> bool:
        """Connect to WebSocket server."""
        try:
            if self._websocket and self._websocket.open:
                await self._websocket.close()

            url = self.server_url
            if not url.endswith("/ws"):
                url = f"{url.rstrip('/')}/ws"

            self._websocket = await asyncio.wait_for(
                websockets.connect(url),
                timeout=10.0,
            )

            self.reconnect_strategy.reset()
            logger.info(f"Connected to {url}")
            self._running = True

            self._receive_task = asyncio.create_task(self._receive_loop())
            self._ping_task = asyncio.create_task(self._ping_loop())

            return True

        except asyncio.TimeoutError:
            logger.error("Connection timeout")
            return False
        except Exception as e:
            logger.error(f"Connection failed: {e}")
            return False

    async def disconnect(self) -> None:
        """Disconnect from WebSocket server."""
        self._running = False

        if self._ping_task:
            self._ping_task.cancel()
            try:
                await self._ping_task
            except asyncio.CancelledError:
                pass

        if self._receive_task:
            self._receive_task.cancel()
            try:
                await self._receive_task
            except asyncio.CancelledError:
                pass

        if self._websocket:
            try:
                await self._websocket.close()
            except Exception:
                pass
            self._websocket = None

        logger.info("Disconnected from server")

    async def _receive_loop(self) -> None:
        """Background task to receive messages."""
        while self._running:
            try:
                if self._websocket and self._websocket.open:
                    message = await asyncio.wait_for(
                        self._websocket.recv(),
                        timeout=WEBSOCKET_RECEIVE_TIMEOUT_SECS,
                    )

                    ws_message = WsMessage.from_json(message)
                    await self._incoming_messages.put(ws_message)

                    if ws_message.type == WsMessageType.UNKNOWN:
                        logger.debug(f"Unknown message: {message}")

            except asyncio.TimeoutError:
                continue
            except ConnectionClosedError:
                logger.warning("Connection closed by server")
                break
            except Exception as e:
                if self._running:
                    logger.error(f"Receive error: {e}")
                break

        await self._handle_disconnect()

    async def _ping_loop(self) -> None:
        """Background task to send periodic pings."""
        while self._running:
            try:
                await asyncio.sleep(WEBSOCKET_PING_INTERVAL_SECS)
                if self._websocket and self._websocket.open:
                    await self.send_message(
                        "ping", {"timestamp": int(datetime.now().timestamp())}
                    )
            except asyncio.CancelledError:
                break
            except Exception as e:
                logger.error(f"Ping error: {e}")
                break

    async def _handle_disconnect(self) -> None:
        """Handle disconnection and attempt reconnect."""
        if not self._running:
            return

        if self.auto_reconnect:
            delay = self.reconnect_strategy.next_delay()
            if delay is not None:
                logger.info(
                    f"Reconnecting in {delay:.1f}s (attempt {self.reconnect_strategy.current_attempts}/{self.reconnect_strategy.max_attempts})"
                )
                await asyncio.sleep(delay)

                if await self.connect():
                    logger.info("Reconnected successfully")
                    self._message_queue.clear()
                else:
                    logger.warning("Reconnect failed")
            else:
                logger.error("Max reconnect attempts reached")
        else:
            logger.info("Auto-reconnect disabled, not reconnecting")

    async def send_message(self, msg_type: str, data: Dict[str, Any]) -> bool:
        """Send a message to the server."""
        try:
            if not self._websocket or not self._websocket.open:
                logger.warning("Cannot send message: not connected")
                return False

            message = {"type": msg_type, **data}
            await self._websocket.send(json.dumps(message))
            logger.debug(f"Sent: {message}")
            return True

        except Exception as e:
            logger.error(f"Failed to send message: {e}")
            return False

    async def handshake(self, public_key: str) -> Tuple[str, str, int]:
        """Perform handshake with server."""
        timestamp = int(datetime.now().timestamp())

        success = await self.send_message(
            "handshake",
            {
                "public_key": public_key,
                "timestamp": timestamp,
            },
        )

        if not success:
            raise Exception("Failed to send handshake")

        response = await self._wait_for_message(
            [WsMessageType.HANDSHAKE_OK, WsMessageType.ERROR]
        )

        if not response:
            raise Exception("No handshake response")

        if response.type == WsMessageType.ERROR:
            code = response.data.get("code", 0)
            message = response.data.get("message", "unknown")
            raise Exception(f"Handshake error [{code}]: {message}")

        server_public_key = response.data.get("server_public_key", "")
        player_id = response.data.get("your_id", "")
        elo = response.data.get("your_elo", 0)

        self._player_id = player_id
        logger.info(f"Handshake successful: player_id={player_id}, elo={elo}")

        return server_public_key, player_id, elo

    async def create_room(self, variant: str = "standard") -> str:
        """Create a new game room."""
        success = await self.send_message("create_room", {"variant": variant})
        if not success:
            raise Exception("Failed to send create_room request")

        response = await self._wait_for_message(
            [WsMessageType.ROOM_CREATED, WsMessageType.ERROR]
        )

        if not response:
            raise Exception("No create_room response")

        if response.type == WsMessageType.ERROR:
            raise Exception(
                f"Create room error: {response.data.get('message', 'unknown')}"
            )

        room_id = response.data.get("room_id", "")
        self._room_id = room_id
        logger.info(f"Room created: {room_id}")
        return room_id

    async def join_room(self, room_id: str) -> Tuple[str, str, int, str]:
        """Join an existing room."""
        success = await self.send_message("join_room", {"room_id": room_id})
        if not success:
            raise Exception("Failed to send join_room request")

        response = await self._wait_for_message(
            [WsMessageType.ROOM_JOINED, WsMessageType.ERROR]
        )

        if not response:
            raise Exception("No join_room response")

        if response.type == WsMessageType.ERROR:
            raise Exception(
                f"Join room error: {response.data.get('message', 'unknown')}"
            )

        returned_room_id = response.data.get("room_id", "")
        opponent_id = response.data.get("opponent_id", "")
        opponent_elo = response.data.get("opponent_elo", 0)
        color = response.data.get("color", "white")

        self._room_id = returned_room_id
        logger.info(f"Joined room {returned_room_id} as {color}")

        return returned_room_id, opponent_id, opponent_elo, color

    async def quick_match(self, variant: str = "standard") -> bool:
        """Request quick match."""
        return await self.send_message("quick_match", {"variant": variant})

    async def send_move(self, room_id: str, uci_move: str) -> bool:
        """Send a chess move."""
        return await self.send_message(
            "make_move",
            {
                "room_id": room_id,
                "uci": uci_move,
            },
        )

    async def resign(self, room_id: str) -> bool:
        """Resign from current game."""
        return await self.send_message("resign", {"room_id": room_id})

    async def get_turn(self, room_id: str) -> bool:
        """Request current turn information."""
        return await self.send_message("get_turn", {"room_id": room_id})

    async def resume_game(self) -> bool:
        """Request to resume a game after reconnect."""
        return await self.send_message("resume_game", {})

    async def ping(self) -> int:
        """Send ping and wait for pong."""
        timestamp = int(datetime.now().timestamp())
        success = await self.send_message("ping", {"timestamp": timestamp})
        if not success:
            raise Exception("Failed to send ping")

        response = await self._wait_for_message([WsMessageType.PONG], timeout=5.0)

        if response and response.type == WsMessageType.PONG:
            return response.data.get("timestamp", 0)
        raise Exception("No pong response")

    async def _wait_for_message(
        self,
        expected_types: List[WsMessageType],
        timeout: float = 10.0,
    ) -> Optional[WsMessage]:
        """Wait for a specific message type."""
        start_time = asyncio.get_event_loop().time()

        while (asyncio.get_event_loop().time() - start_time) < timeout:
            try:
                message = await asyncio.wait_for(
                    self._incoming_messages.get(),
                    timeout=1.0,
                )

                if message.type in expected_types:
                    return message

                self._message_queue.put(message)

            except asyncio.TimeoutError:
                continue

        logger.warning(
            f"Timeout waiting for message types: {[t.name for t in expected_types]}"
        )
        return None

    async def receive_message(self, timeout: float = 1.0) -> Optional[WsMessage]:
        """Receive next message with timeout."""
        try:
            return await asyncio.wait_for(
                self._incoming_messages.get(),
                timeout=timeout,
            )
        except asyncio.TimeoutError:
            return None

    async def process_messages(self) -> None:
        """Process all queued messages."""
        while not self._incoming_messages.empty():
            try:
                message = await self._incoming_messages.get()
                await self._dispatch_message(message)
            except asyncio.queues.QueueEmpty:
                break

    async def _dispatch_message(self, message: WsMessage) -> None:
        """Dispatch message to registered handlers."""
        handlers = self._message_handlers.get(message.type, [])
        for handler in handlers:
            try:
                if asyncio.iscoroutinefunction(handler):
                    await handler(message)
                else:
                    handler(message)
            except Exception as e:
                logger.error(f"Handler error for {message.type.name}: {e}")

    def clear_room(self) -> None:
        """Clear current room ID."""
        self._room_id = None

    def __repr__(self) -> str:
        status = "connected" if self.is_connected() else "disconnected"
        return (
            f"WebSocketClient({status}, player={self._player_id}, room={self._room_id})"
        )
