"""Game state management for chess, inspired by rainstorm-auto-bot game_state.rs."""

from dataclasses import dataclass, field
from datetime import datetime
from typing import Optional, Dict, Any
import json
import threading

from chess_bot.chess_engine import ChessEngine, ChessMove


@dataclass
class GameStateError:
    """Error types for game state operations."""

    type: str
    message: str
    details: Optional[Dict[str, Any]] = None


@dataclass
class MoveRecord:
    """Record of a move made in the game."""

    move_number: int
    san: str
    uci: str
    player: str
    timestamp: datetime = field(default_factory=datetime.now)
    is_capture: bool = False
    is_check: bool = False
    is_checkmate: bool = False

    def to_dict(self) -> dict:
        return {
            "move_number": self.move_number,
            "san": self.san,
            "uci": self.uci,
            "player": self.player,
            "timestamp": self.timestamp.isoformat(),
            "is_capture": self.is_capture,
            "is_check": self.is_check,
            "is_checkmate": self.is_checkmate,
        }

    @classmethod
    def from_dict(cls, data: dict) -> "MoveRecord":
        return cls(
            move_number=data["move_number"],
            san=data["san"],
            uci=data["uci"],
            player=data["player"],
            timestamp=datetime.fromisoformat(data["timestamp"])
            if data.get("timestamp")
            else datetime.now(),
            is_capture=data.get("is_capture", False),
            is_check=data.get("is_check", False),
            is_checkmate=data.get("is_checkmate", False),
        )


@dataclass
class GamePlayer:
    """Information about a player in the game."""

    player_id: str
    color: str  # "white" or "black"
    rating: Optional[int] = None
    is_connected: bool = True

    def to_dict(self) -> dict:
        return {
            "player_id": self.player_id,
            "color": self.color,
            "rating": self.rating,
            "is_connected": self.is_connected,
        }

    @classmethod
    def from_dict(cls, data: dict) -> "GamePlayer":
        return cls(
            player_id=data.get("player_id", ""),
            color=data.get("color", "white"),
            rating=data.get("rating"),
            is_connected=data.get("is_connected", True),
        )


@dataclass
class GameState:
    """Game state management class, inspired by rainstorm-auto-bot patterns."""

    _engine: ChessEngine = field(default_factory=ChessEngine)
    _moves: list = field(default_factory=list)
    _current_turn: str = "white"
    _game_over: bool = False
    _game_result: Optional[str] = None
    _game_start_time: Optional[datetime] = None
    _last_move_time: Optional[datetime] = None
    _white_player: Optional[GamePlayer] = None
    _black_player: Optional[GamePlayer] = None
    _room_id: Optional[str] = None
    _lock: threading.Lock = field(default_factory=threading.Lock)

    def __post_init__(self):
        self._engine = ChessEngine()

    def reset(self) -> None:
        """Reset game state to initial state."""
        with self._lock:
            self._engine.reset()
            self._moves.clear()
            self._current_turn = "white"
            self._game_over = False
            self._game_result = None
            self._game_start_time = None
            self._last_move_time = None
            self._white_player = None
            self._black_player = None
            self._room_id = None

    def start_game(
        self,
        room_id: str,
        white_player: Optional[GamePlayer] = None,
        black_player: Optional[GamePlayer] = None,
    ) -> None:
        """Start a new game."""
        with self._lock:
            self.reset()
            self._room_id = room_id
            self._white_player = white_player
            self._black_player = black_player
            self._game_start_time = datetime.now()
            self._current_turn = "white"

    def end_game(self, result: str) -> None:
        """End the game with a result."""
        with self._lock:
            self._game_over = True
            self._game_result = result

    def add_move(self, move_obj: ChessMove, player: str) -> MoveRecord:
        """Add a move to the game."""
        with self._lock:
            move_number = len(self._moves) // 2 + 1
            if player == "black" and len(self._moves) % 2 == 0:
                move_number = len(self._moves) // 2 + 1

            record = MoveRecord(
                move_number=move_number,
                san=move_obj.san,
                uci=move_obj.uci,
                player=player,
                is_capture=move_obj.is_capture,
                is_check=move_obj.is_check,
                is_checkmate=move_obj.is_checkmate,
            )

            self._moves.append(record)
            self._engine.make_move(move_obj.uci)
            self._current_turn = "black" if player == "white" else "white"
            self._last_move_time = datetime.now()

            return record

    def add_move_by_uci(self, uci: str, player: str) -> Optional[MoveRecord]:
        """Add a move by UCI notation."""
        with self._lock:
            move = self._engine.get_move_by_san(uci)
            if move:
                return self.add_move(move, player)
            return None

    def undo_last_move(self) -> Optional[MoveRecord]:
        """Undo the last move."""
        with self._lock:
            if self._moves:
                move_record = self._moves.pop()
                self._engine.undo_move()
                self._current_turn = (
                    "black" if move_record.player == "white" else "white"
                )
                return move_record
            return None

    @property
    def engine(self) -> ChessEngine:
        """Get the chess engine."""
        return self._engine

    @property
    def moves(self) -> list:
        """Get list of all moves."""
        return self._moves.copy()

    @property
    def move_count(self) -> int:
        """Get number of moves made."""
        return len(self._moves)

    @property
    def current_turn(self) -> str:
        """Get current player's turn."""
        return self._current_turn

    @property
    def is_game_over(self) -> bool:
        """Check if game is over."""
        return self._game_over

    @property
    def game_result(self) -> Optional[str]:
        """Get game result."""
        return self._game_result

    @property
    def board_fen(self) -> str:
        """Get current board FEN."""
        return self._engine.get_fen()

    @property
    def pgn_moves(self) -> str:
        """Get moves in PGN format."""
        pgn = []
        for i, move_record in enumerate(self._moves):
            if i % 2 == 0:
                pgn.append(f"{move_record.move_number}. {move_record.san}")
            else:
                pgn.append(move_record.san)
        return " ".join(pgn)

    @property
    def room_id(self) -> Optional[str]:
        """Get current room ID."""
        return self._room_id

    @room_id.setter
    def room_id(self, room_id: str) -> None:
        """Set room ID."""
        self._room_id = room_id

    @property
    def white_player(self) -> Optional[GamePlayer]:
        """Get white player."""
        return self._white_player

    @property
    def black_player(self) -> Optional[GamePlayer]:
        """Get black player."""
        return self._black_player

    @property
    def game_start_time(self) -> Optional[datetime]:
        """Get game start time."""
        return self._game_start_time

    @property
    def elapsed_time(self) -> float:
        """Get elapsed time in seconds since game start."""
        if self._game_start_time:
            return (datetime.now() - self._game_start_time).total_seconds()
        return 0

    def sync_from_server_board(self, board_array: list, next_player: str) -> None:
        """Sync game state from server board representation."""
        with self._lock:
            fen_parts = board_array[0].split()
            if len(fen_parts) >= 4:
                self._engine.set_fen(board_array[0])
                self._current_turn = next_player

    def to_dict(self) -> dict:
        """Serialize game state to dictionary."""
        with self._lock:
            return {
                "board_fen": self.board_fen,
                "moves": [m.to_dict() for m in self._moves],
                "current_turn": self._current_turn,
                "game_over": self._game_over,
                "game_result": self._game_result,
                "room_id": self._room_id,
                "game_start_time": self._game_start_time.isoformat()
                if self._game_start_time
                else None,
                "white_player": self._white_player.to_dict()
                if self._white_player
                else None,
                "black_player": self._black_player.to_dict()
                if self._black_player
                else None,
            }

    @classmethod
    def from_dict(cls, data: dict) -> "GameState":
        """Deserialize game state from dictionary."""
        state = cls()
        if data.get("board_fen"):
            state._engine.set_fen(data["board_fen"])

        state._moves = [MoveRecord.from_dict(m) for m in data.get("moves", [])]
        state._current_turn = data.get("current_turn", "white")
        state._game_over = data.get("game_over", False)
        state._game_result = data.get("game_result")
        state._room_id = data.get("room_id")

        if data.get("game_start_time"):
            state._game_start_time = datetime.fromisoformat(data["game_start_time"])

        if data.get("white_player"):
            state._white_player = GamePlayer.from_dict(data["white_player"])

        if data.get("black_player"):
            state._black_player = GamePlayer.from_dict(data["black_player"])

        return state

    def __repr__(self) -> str:
        return f"GameState(room={self._room_id}, moves={len(self._moves)}, turn={self._current_turn})"
