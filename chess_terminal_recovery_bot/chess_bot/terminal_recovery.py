"""Terminal recovery system for chess bot, inspired by rainstorm-auto-bot patterns.

This module implements graceful shutdown, state persistence, and recovery mechanisms
to handle terminal disconnects and resume games properly.
"""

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
from typing import Any, Callable, Dict, Optional, Tuple
import uuid

from chess_bot.config import (
    BotConfig,
    DEFAULT_STATE_FILE,
    GAME_STATE_TIMEOUT_SECS,
    MOVE_CONFIRMATION_TIMEOUT_MS,
    STATE_SAVE_INTERVAL_SECS,
    STATE_FILE_DIR,
)
from chess_bot.state_machine import BotState, BotStateMachine, InGameStateData
from chess_bot.game_state import GameState
from chess_bot.ws_client import WebSocketClient, WsMessage, WsMessageType
from chess_bot.chess_engine import ChessEngine, ChessMove

logger = logging.getLogger(__name__)


class RecoveryEventType(Enum):
    """Types of recovery events."""

    SHUTDOWN = auto()
    RECONNECT = auto()
    STATE_SYNC = auto()
    MOVE_TIMEOUT = auto()
    GAME_RESUME = auto()


@dataclass
class RecoveryEvent:
    """Event triggered during recovery process."""

    type: RecoveryEventType
    timestamp: datetime = field(default_factory=datetime.now)
    details: Dict[str, Any] = field(default_factory=dict)
    recovered: bool = False


class StateSerializer:
    """Handles serialization and deserialization of bot state for recovery."""

    def __init__(self, state_file: Path = DEFAULT_STATE_FILE):
        self.state_file = state_file
        self.state_file.parent.mkdir(parents=True, exist_ok=True)

    def save_state(
        self,
        bot_state: BotStateMachine,
        game_state: GameState,
        config: BotConfig,
    ) -> bool:
        """Save current state to file."""
        try:
            state_data = {
                "version": "1.0",
                "timestamp": datetime.now().isoformat(),
                "bot_config": config.to_dict(),
                "state_machine": bot_state.to_dict(),
                "game_state": game_state.to_dict(),
                "engine_fen": game_state.board_fen,
            }

            temp_file = self.state_file.with_suffix(".tmp")
            with open(temp_file, "w") as f:
                json.dump(state_data, f, indent=2)

            temp_file.replace(self.state_file)
            logger.info(f"State saved to {self.state_file}")
            return True

        except Exception as e:
            logger.error(f"Failed to save state: {e}")
            return False

    def load_state(
        self,
    ) -> Tuple[Optional[Dict], Optional[datetime]]:
        """Load saved state from file."""
        try:
            if not self.state_file.exists():
                return None, None

            with open(self.state_file, "r") as f:
                state_data = json.load(f)

            timestamp = datetime.fromisoformat(state_data.get("timestamp", ""))
            logger.info(f"State loaded from {self.state_file} (saved at {timestamp})")
            return state_data, timestamp

        except Exception as e:
            logger.error(f"Failed to load state: {e}")
            return None, None

    def delete_state(self) -> bool:
        """Delete saved state file."""
        try:
            if self.state_file.exists():
                self.state_file.unlink()
                logger.info("State file deleted")
            return True
        except Exception as e:
            logger.error(f"Failed to delete state: {e}")
            return False

    def is_state_stale(self, max_age_hours: int = 24) -> bool:
        """Check if saved state is too old."""
        try:
            if not self.state_file.exists():
                return True

            timestamp = datetime.fromisoformat(
                json.load(open(self.state_file)).get("timestamp", "")
            )
            age = datetime.now() - timestamp
            return age > timedelta(hours=max_age_hours)

        except Exception:
            return True


class RecoveryManager:
    """Manages recovery operations for the chess bot."""

    def __init__(
        self,
        serializer: Optional[StateSerializer] = None,
        on_recovery_event: Optional[Callable[[RecoveryEvent], None]] = None,
    ):
        self.serializer = serializer or StateSerializer()
        self.on_recovery_event = on_recovery_event
        self._recovery_events: list = []
        self._lock = threading.Lock()
        self._recovery_in_progress = False

    def record_event(self, event: RecoveryEvent) -> None:
        """Record a recovery event."""
        with self._lock:
            self._recovery_events.append(event)
            logger.info(f"Recovery event: {event.type.name} at {event.timestamp}")

        if self.on_recovery_event:
            self.on_recovery_event(event)

    def create_event(
        self,
        event_type: RecoveryEventType,
        details: Optional[Dict[str, Any]] = None,
    ) -> RecoveryEvent:
        """Create and record a recovery event."""
        event = RecoveryEvent(type=event_type, details=details or {})
        self.record_event(event)
        return event

    @property
    def recent_events(self) -> list:
        """Get recent recovery events."""
        with self._lock:
            return self._recovery_events[-10:].copy()

    def clear_events(self) -> None:
        """Clear recovery event history."""
        with self._lock:
            self._recovery_events.clear()

    @property
    def is_recovery_in_progress(self) -> bool:
        """Check if recovery is in progress."""
        return self._recovery_in_progress

    async def attempt_state_recovery(
        self,
        ws_client: WebSocketClient,
        bot_state: BotStateMachine,
        game_state: GameState,
    ) -> bool:
        """Attempt to recover game state after reconnect."""
        self._recovery_in_progress = True
        self.create_event(RecoveryEventType.STATE_SYNC)

        try:
            if not ws_client.is_connected():
                logger.warning("Cannot sync state: not connected")
                return False

            if bot_state.room_id:
                logger.info(f"Requesting state sync for room {bot_state.room_id}")
                await ws_client.resume_game()

                response = await ws_client.receive_message(timeout=5.0)
                if response and response.type in (
                    WsMessageType.GAME_START,
                    WsMessageType.YOUR_TURN,
                ):
                    logger.info("Game state recovered successfully")
                    self.create_event(RecoveryEventType.STATE_SYNC, {"recovered": True})
                    return True

            logger.warning("No active room to recover")
            return False

        except Exception as e:
            logger.error(f"State recovery failed: {e}")
            return False
        finally:
            self._recovery_in_progress = False

    async def handle_stale_move(
        self,
        ws_client: WebSocketClient,
        bot_state: BotStateMachine,
        game_state: GameState,
    ) -> bool:
        """Handle a move that has been in flight too long."""
        self.create_event(RecoveryEventType.MOVE_TIMEOUT)

        if bot_state.is_move_stale(MOVE_CONFIRMATION_TIMEOUT_MS):
            logger.warning("Move appears stale, requesting state sync...")

            if bot_state.room_id:
                await ws_client.get_turn(bot_state.room_id)

                response = await ws_client.receive_message(timeout=5.0)
                if response:
                    logger.info(
                        f"Received response for stale move: {response.type.name}"
                    )
                    return True

        return False

    def validate_state_integrity(
        self,
        bot_state: BotStateMachine,
        game_state: GameState,
    ) -> Tuple[bool, str]:
        """Validate that saved state is consistent."""
        try:
            if bot_state.state == BotState.IN_GAME:
                if not bot_state.room_id:
                    return False, "In game but no room_id"

                if not game_state.room_id:
                    return False, "Game state missing room_id"

                if game_state.is_game_over and bot_state.state == BotState.IN_GAME:
                    return False, "Game over but bot still in game"

            return True, "State valid"

        except Exception as e:
            return False, f"State validation error: {e}"


class SignalHandler:
    """Handles OS signals for graceful shutdown."""

    def __init__(self):
        self._shutdown_requested = False
        self._original_handlers: Dict[int, Any] = {}
        self._lock = threading.Lock()

    def setup(self) -> None:
        """Set up signal handlers."""
        signals = [signal.SIGINT, signal.SIGTERM, signal.SIGHUP]
        for sig in signals:
            self._original_handlers[sig] = signal.signal(sig, self._handle_signal)

    def restore(self) -> None:
        """Restore original signal handlers."""
        for sig, handler in self._original_handlers.items():
            signal.signal(sig, handler)

    def _handle_signal(self, signum: int, frame) -> None:
        """Handle received signal."""
        with self._lock:
            if self._shutdown_requested:
                logger.warning("Second signal received, forcing exit")
                sys.exit(1)

            self._shutdown_requested = True
            try:
                sig_name = signal.Signals(signum).name
            except ValueError:
                sig_name = str(signum)
            logger.info(f"Received {sig_name}, initiating graceful shutdown...")

    @property
    def shutdown_requested(self) -> bool:
        """Check if shutdown was requested."""
        with self._lock:
            return self._shutdown_requested


class TerminalRecovery:
    """Main terminal recovery orchestrator.

    This class coordinates all recovery mechanisms:
    - Signal handling for graceful shutdown
    - Periodic state persistence
    - Recovery validation
    - Move confirmation tracking
    """

    def __init__(
        self,
        config: Optional[BotConfig] = None,
        state_file: Optional[Path] = None,
    ):
        self.config = config or BotConfig()
        self.serializer = StateSerializer(state_file or self.config.state_file)
        self.recovery_manager = RecoveryManager(self.serializer)
        self.signal_handler = SignalHandler()
        self._state_save_task: Optional[asyncio.Task] = None
        self._shutdown_event = asyncio.Event()
        self._lock = threading.Lock()
        self._initialized = False

    def initialize(self) -> None:
        """Initialize the recovery system."""
        if self._initialized:
            return

        STATE_FILE_DIR.mkdir(parents=True, exist_ok=True)
        self.signal_handler.setup()
        self._initialized = True
        logger.info("Terminal recovery system initialized")

    def shutdown(self) -> None:
        """Shutdown the recovery system."""
        self.signal_handler.restore()
        self._shutdown_event.set()
        self._initialized = False
        logger.info("Terminal recovery system shutdown")

    async def start_periodic_save(
        self,
        bot_state: BotStateMachine,
        game_state: GameState,
    ) -> None:
        """Start periodic state saving."""
        self._state_save_task = asyncio.create_task(
            self._periodic_save_loop(bot_state, game_state)
        )

    async def stop_periodic_save(self) -> None:
        """Stop periodic state saving."""
        if self._state_save_task:
            self._state_save_task.cancel()
            try:
                await self._state_save_task
            except asyncio.CancelledError:
                pass

    async def _periodic_save_loop(
        self,
        bot_state: BotStateMachine,
        game_state: GameState,
    ) -> None:
        """Background task to periodically save state."""
        while not self._shutdown_event.is_set():
            try:
                await asyncio.sleep(STATE_SAVE_INTERVAL_SECS)
                self.serializer.save_state(bot_state, game_state, self.config)
            except asyncio.CancelledError:
                break
            except Exception as e:
                logger.error(f"Periodic save error: {e}")

    async def save_state(
        self,
        bot_state: BotStateMachine,
        game_state: GameState,
    ) -> bool:
        """Save current state."""
        return self.serializer.save_state(bot_state, game_state, self.config)

    def check_shutdown_request(self) -> bool:
        """Check if shutdown was requested via signal."""
        return self.signal_handler.shutdown_requested

    async def graceful_shutdown(
        self,
        bot_state: BotStateMachine,
        game_state: GameState,
        ws_client: Optional[WebSocketClient] = None,
    ) -> None:
        """Perform graceful shutdown with state save."""
        self.recovery_manager.create_event(
            RecoveryEventType.SHUTDOWN,
            {"room_id": bot_state.room_id},
        )

        logger.info("Performing graceful shutdown...")

        if ws_client and ws_client.is_connected():
            if bot_state.room_id and bot_state.move_in_flight:
                logger.info("Attempting to save move before shutdown...")
                self.serializer.save_state(bot_state, game_state, self.config)

            try:
                await ws_client.disconnect()
            except Exception as e:
                logger.error(f"Error disconnecting WebSocket: {e}")

        await self.stop_periodic_save()

        self.serializer.save_state(bot_state, game_state, self.config)

        self.shutdown()
        logger.info("Graceful shutdown complete")

    def get_recovery_status(self) -> Dict[str, Any]:
        """Get current recovery system status."""
        return {
            "initialized": self._initialized,
            "shutdown_requested": self.check_shutdown_request(),
            "recovery_in_progress": self.recovery_manager.is_recovery_in_progress,
            "recent_events": [e.type.name for e in self.recovery_manager.recent_events],
            "state_file_exists": self.serializer.state_file.exists(),
        }


class RecoverySimulation:
    """Simulates terminal disconnects for testing recovery mechanisms."""

    def __init__(
        self,
        disconnect_probability: float = 0.01,
        min_interval: float = 10.0,
    ):
        self.disconnect_probability = disconnect_probability
        self.min_interval = min_interval
        self._last_disconnect = 0.0
        self._disconnect_count = 0
        self._lock = threading.Lock()

    def should_simulate_disconnect(self) -> bool:
        """Determine if a disconnect should be simulated."""
        with self._lock:
            now = time.time()
            if now - self._last_disconnect < self.min_interval:
                return False

            if self._disconnect_count > 10:
                return False

            import random

            if random.random() < self.disconnect_probability:
                self._last_disconnect = now
                self._disconnect_count += 1
                logger.info(f"Simulating disconnect #{self._disconnect_count}")
                return True

        return False

    def reset(self) -> None:
        """Reset simulation state."""
        with self._lock:
            self._last_disconnect = 0.0
            self._disconnect_count = 0

    @property
    def disconnect_count(self) -> int:
        """Get number of simulated disconnects."""
        with self._lock:
            return self._disconnect_count
