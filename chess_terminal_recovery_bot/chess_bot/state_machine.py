"""State machine for the chess bot, inspired by rainstorm-auto-bot patterns."""

from dataclasses import dataclass, field
from datetime import datetime
from enum import Enum, auto
from typing import Optional
import json
import threading

from chess_bot.config import MOVE_CONFIRMATION_TIMEOUT_MS


class BotState(Enum):
    """Bot state enumeration matching rainstorm-auto-bot patterns."""

    DISCONNECTED = auto()
    HANDSHAKING = auto()
    IDLE = auto()
    IN_GAME = auto()
    WAITING_FOR_RESTART = auto()
    GAME_OVER = auto()


@dataclass
class InGameStateData:
    """Data structure for in-game state tracking."""

    room_id: str = ""
    is_my_turn: bool = False
    awaiting_confirmation: bool = False
    move_in_flight: bool = False
    last_move_number: int = 0
    move_sent_at: Optional[datetime] = None

    def to_dict(self) -> dict:
        return {
            "room_id": self.room_id,
            "is_my_turn": self.is_my_turn,
            "awaiting_confirmation": self.awaiting_confirmation,
            "move_in_flight": self.move_in_flight,
            "last_move_number": self.last_move_number,
            "move_sent_at": self.move_sent_at.isoformat()
            if self.move_sent_at
            else None,
        }

    @classmethod
    def from_dict(cls, data: dict) -> "InGameStateData":
        return cls(
            room_id=data.get("room_id", ""),
            is_my_turn=data.get("is_my_turn", False),
            awaiting_confirmation=data.get("awaiting_confirmation", False),
            move_in_flight=data.get("move_in_flight", False),
            last_move_number=data.get("last_move_number", 0),
            move_sent_at=datetime.fromisoformat(data["move_sent_at"])
            if data.get("move_sent_at")
            else None,
        )


@dataclass
class BotStateMachine:
    """State machine for chess bot with thread-safe operations."""

    _state: BotState = BotState.DISCONNECTED
    _state_lock: threading.Lock = field(default_factory=threading.Lock)
    _in_game_state: Optional[InGameStateData] = None
    _player_id: Optional[str] = None
    _player_color: str = "white"
    _room_id: Optional[str] = None
    _last_state_change: datetime = field(default_factory=datetime.now)

    @property
    def state(self) -> BotState:
        """Get current state (thread-safe)."""
        with self._state_lock:
            return self._state

    @state.setter
    def state(self, new_state: BotState) -> None:
        """Set new state (thread-safe)."""
        with self._state_lock:
            old_state = self._state
            self._state = new_state
            self._last_state_change = datetime.now()
            print(f"[STATE] Transition: {old_state.name} -> {new_state.name}")

    @property
    def is_connected(self) -> bool:
        """Check if bot is connected to server."""
        with self._state_lock:
            return self._state not in (BotState.DISCONNECTED, BotState.HANDSHAKING)

    @property
    def is_in_game(self) -> bool:
        """Check if bot is currently in a game."""
        with self._state_lock:
            return self._state == BotState.IN_GAME

    @property
    def in_game_state(self) -> Optional[InGameStateData]:
        """Get in-game state data."""
        with self._state_lock:
            return self._in_game_state

    def start_game(self, room_id: str, player_color: str, is_my_turn: bool) -> None:
        """Start a new game."""
        with self._state_lock:
            self._state = BotState.IN_GAME
            self._in_game_state = InGameStateData(
                room_id=room_id,
                is_my_turn=is_my_turn,
                awaiting_confirmation=False,
                move_in_flight=False,
                last_move_number=0,
            )
            self._room_id = room_id
            self._player_color = player_color
            self._last_state_change = datetime.now()

    def end_game(self) -> None:
        """End current game."""
        with self._state_lock:
            if self._state == BotState.IN_GAME:
                self._state = BotState.IDLE
            self._in_game_state = None
            self._room_id = None
            self._last_state_change = datetime.now()

    def set_my_turn(self, is_my_turn: bool) -> None:
        """Set whose turn it is."""
        with self._state_lock:
            if self._in_game_state:
                self._in_game_state.is_my_turn = is_my_turn

    def mark_move_sent(self) -> None:
        """Mark that a move has been sent to server."""
        with self._state_lock:
            if self._in_game_state:
                self._in_game_state.move_in_flight = True
                self._in_game_state.move_sent_at = datetime.now()
                self._in_game_state.awaiting_confirmation = True

    def mark_move_confirmed(self) -> None:
        """Mark that server has confirmed our move."""
        with self._state_lock:
            if self._in_game_state:
                self._in_game_state.move_in_flight = False
                self._in_game_state.awaiting_confirmation = False
                self._in_game_state.is_my_turn = False

    def increment_move_number(self) -> None:
        """Increment move number."""
        with self._state_lock:
            if self._in_game_state:
                self._in_game_state.last_move_number += 1

    def set_player_id(self, player_id: str) -> None:
        """Set player ID after handshake."""
        self._player_id = player_id

    @property
    def player_id(self) -> Optional[str]:
        """Get player ID."""
        return self._player_id

    @property
    def room_id(self) -> Optional[str]:
        """Get current room ID."""
        with self._state_lock:
            return self._room_id

    @property
    def player_color(self) -> str:
        """Get player color."""
        return self._player_color

    @property
    def awaiting_confirmation(self) -> bool:
        """Check if waiting for move confirmation."""
        with self._state_lock:
            return (
                self._in_game_state.awaiting_confirmation
                if self._in_game_state
                else False
            )

    @property
    def move_in_flight(self) -> bool:
        """Check if a move is in flight to server."""
        with self._state_lock:
            return self._in_game_state.move_in_flight if self._in_game_state else False

    def to_dict(self) -> dict:
        """Serialize state to dictionary for recovery."""
        with self._state_lock:
            return {
                "state": self._state.name,
                "player_id": self._player_id,
                "player_color": self._player_color,
                "room_id": self._room_id,
                "last_state_change": self._last_state_change.isoformat(),
                "in_game_state": self._in_game_state.to_dict()
                if self._in_game_state
                else None,
            }

    @classmethod
    def from_dict(cls, data: dict) -> "BotStateMachine":
        """Deserialize state from dictionary for recovery."""
        state_machine = cls()
        state_machine._state = BotState[data.get("state", "DISCONNECTED")]
        state_machine._player_id = data.get("player_id")
        state_machine._player_color = data.get("player_color", "white")
        state_machine._room_id = data.get("room_id")
        state_machine._last_state_change = (
            datetime.fromisoformat(data["last_state_change"])
            if data.get("last_state_change")
            else datetime.now()
        )

        if data.get("in_game_state"):
            state_machine._in_game_state = InGameStateData.from_dict(
                data["in_game_state"]
            )

        return state_machine

    def is_move_stale(self, timeout_ms: int = MOVE_CONFIRMATION_TIMEOUT_MS) -> bool:
        """Check if a move has been in flight too long."""
        with self._state_lock:
            if not self._in_game_state or not self._in_game_state.move_sent_at:
                return False
            elapsed_ms = (
                datetime.now() - self._in_game_state.move_sent_at
            ).total_seconds() * 1000
            return elapsed_ms > timeout_ms

    def get_time_since_last_state_change(self) -> float:
        """Get seconds since last state change."""
        with self._state_lock:
            return (datetime.now() - self._last_state_change).total_seconds()
