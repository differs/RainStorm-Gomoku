"""Configuration constants for the chess bot, inspired by rainstorm-auto-bot."""

from pathlib import Path
from typing import Optional

# WebSocket Configuration
DEFAULT_SERVER_URL: str = "ws://localhost:8765"
WEBSOCKET_RECEIVE_TIMEOUT_SECS: int = 30
WEBSOCKET_PING_INTERVAL_SECS: int = 25

# Game Configuration
DEFAULT_BOARD_SIZE: int = 8
DEFAULT_MOVE_TIMEOUT_MS: int = 5000
DEFAULT_THINK_TIME_MS: int = 3000
AI_THINK_DELAY_MS: int = 50

# Recovery Configuration
GAME_STATE_TIMEOUT_SECS: int = 3
MOVE_CONFIRMATION_TIMEOUT_MS: int = 2000
STATE_SAVE_INTERVAL_SECS: int = 5
MAX_RECONNECT_ATTEMPTS: int = 10
INITIAL_RECONNECT_DELAY_SECS: int = 1
MAX_RECONNECT_DELAY_SECS: int = 60

# Restart Configuration
GAME_OVER_RESTART_DELAY_SECS: int = 3
AD_BONUS_REQUEST_DELAY_SECS: int = 29

# State File Configuration
DEFAULT_STATE_FILE: Path = Path.home() / ".chess_bot" / "bot_state.json"
STATE_FILE_DIR: Path = Path.home() / ".chess_bot"

# Logging Configuration
LOG_LEVEL: str = "INFO"
LOG_FORMAT: str = "%(asctime)s - %(name)s - %(levelname)s - %(message)s"

# Bot Configuration
DEFAULT_BOT_NAME: str = "ChessBot-Terminal"
BOT_VERSION: str = "0.1.0"


class BotConfig:
    """Bot configuration class."""

    def __init__(
        self,
        server_url: str = DEFAULT_SERVER_URL,
        bot_name: Optional[str] = None,
        player_color: str = "white",
        move_timeout_ms: int = DEFAULT_MOVE_TIMEOUT_MS,
        think_time_ms: int = DEFAULT_THINK_TIME_MS,
        auto_reconnect: bool = True,
        state_file: Optional[Path] = None,
        verbose: bool = False,
    ):
        self.server_url = server_url
        self.bot_name = bot_name or DEFAULT_BOT_NAME
        self.player_color = player_color
        self.move_timeout_ms = move_timeout_ms
        self.think_time_ms = think_time_ms
        self.auto_reconnect = auto_reconnect
        self.state_file = state_file or DEFAULT_STATE_FILE
        self.verbose = verbose

    def to_dict(self) -> dict:
        return {
            "server_url": self.server_url,
            "bot_name": self.bot_name,
            "player_color": self.player_color,
            "move_timeout_ms": self.move_timeout_ms,
            "think_time_ms": self.think_time_ms,
            "auto_reconnect": self.auto_reconnect,
            "state_file": str(self.state_file),
            "verbose": self.verbose,
        }

    @classmethod
    def from_dict(cls, data: dict) -> "BotConfig":
        return cls(
            server_url=data.get("server_url", DEFAULT_SERVER_URL),
            bot_name=data.get("bot_name"),
            player_color=data.get("player_color", "white"),
            move_timeout_ms=data.get("move_timeout_ms", DEFAULT_MOVE_TIMEOUT_MS),
            think_time_ms=data.get("think_time_ms", DEFAULT_THINK_TIME_MS),
            auto_reconnect=data.get("auto_reconnect", True),
            state_file=Path(data.get("state_file", DEFAULT_STATE_FILE)),
            verbose=data.get("verbose", False),
        )
