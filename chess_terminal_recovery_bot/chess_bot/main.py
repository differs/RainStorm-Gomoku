#!/usr/bin/env python3
"""
Chess Terminal Recovery Bot - Main Entry Point

A chess bot with terminal recovery simulation, inspired by rainstorm-auto-bot patterns.
This bot connects to a chess server, plays games, and handles terminal disconnects
gracefully with state persistence and recovery.
"""

import asyncio
import argparse
import json
import logging
import sys
from datetime import datetime
from pathlib import Path
from typing import Optional
import uuid

from chess_bot.config import (
    BotConfig,
    DEFAULT_SERVER_URL,
    DEFAULT_MOVE_TIMEOUT_MS,
    DEFAULT_THINK_TIME_MS,
    BOT_VERSION,
)
from chess_bot.state_machine import BotState, BotStateMachine, InGameStateData
from chess_bot.game_state import GameState, GamePlayer
from chess_bot.chess_engine import ChessEngine, ChessMove
from chess_bot.ws_client import (
    WebSocketClient,
    WsMessage,
    WsMessageType,
    WsClientError,
)
from chess_bot.terminal_recovery import (
    TerminalRecovery,
    RecoveryManager,
    RecoveryEvent,
    RecoveryEventType,
    SignalHandler,
)

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s - %(name)s - %(levelname)s - %(message)s",
)
logger = logging.getLogger(__name__)


class ChessBot:
    """Main chess bot class coordinating all components."""

    def __init__(self, config: Optional[BotConfig] = None):
        self.config = config or BotConfig()
        self.ws_client = WebSocketClient(
            server_url=self.config.server_url,
            auto_reconnect=self.config.auto_reconnect,
        )
        self.state_machine = BotStateMachine()
        self.game_state = GameState()
        self.chess_engine = ChessEngine()
        self.recovery = TerminalRecovery(self.config)
        self._running = False
        self._message_handlers = {}

        self._setup_message_handlers()

    def _setup_message_handlers(self):
        """Set up WebSocket message handlers."""
        self.ws_client.register_handler(
            WsMessageType.HANDSHAKE_OK, self._on_handshake_ok
        )
        self.ws_client.register_handler(WsMessageType.GAME_START, self._on_game_start)
        self.ws_client.register_handler(WsMessageType.YOUR_TURN, self._on_your_turn)
        self.ws_client.register_handler(
            WsMessageType.OPPONENT_MOVED, self._on_opponent_moved
        )
        self.ws_client.register_handler(WsMessageType.GAME_OVER, self._on_game_over)
        self.ws_client.register_handler(WsMessageType.MOVE_OK, self._on_move_ok)
        self.ws_client.register_handler(WsMessageType.ERROR, self._on_error)
        self.ws_client.register_handler(WsMessageType.TURN_INFO, self._on_turn_info)

    def initialize(self) -> None:
        """Initialize bot components."""
        self.recovery.initialize()
        logger.info(f"Chess Bot v{BOT_VERSION} initialized")

    async def run(self) -> None:
        """Main bot loop."""
        self._running = True
        logger.info(f"Connecting to {self.config.server_url}...")

        await self.recovery.start_periodic_save(self.state_machine, self.game_state)

        connected = await self.ws_client.connect()
        if not connected:
            logger.error("Failed to connect to server")
            return

        await self._perform_handshake()

        await self._game_loop()

    async def _perform_handshake(self) -> None:
        """Perform WebSocket handshake."""
        try:
            public_key = uuid.uuid4().hex
            server_pubkey, player_id, elo = await self.ws_client.handshake(public_key)
            self.state_machine.set_player_id(player_id)
            logger.info(f"Handshake successful: {player_id} (Elo: {elo})")

        except Exception as e:
            logger.error(f"Handshake failed: {e}")
            raise

    async def _game_loop(self) -> None:
        """Main game processing loop."""
        reconnect_attempts = 0
        max_reconnect = 10

        while self._running:
            try:
                message = await self.ws_client.receive_message(timeout=1.0)

                if message:
                    reconnect_attempts = 0
                    await self._process_message(message)

                if self.recovery.check_shutdown_request():
                    await self._shutdown()
                    break

                await self._check_timers()

            except Exception as e:
                logger.error(f"Game loop error: {e}")
                reconnect_attempts += 1

                if reconnect_attempts >= max_reconnect:
                    logger.error("Max reconnect attempts reached")
                    break

                await asyncio.sleep(min(reconnect_attempts, 60))

    async def _process_message(self, message: WsMessage) -> None:
        """Process incoming WebSocket message."""
        msg_type = message.type

        if msg_type == WsMessageType.HANDSHAKE_OK:
            await self._on_handshake_ok(message)
        elif msg_type == WsMessageType.GAME_START:
            await self._on_game_start(message)
        elif msg_type == WsMessageType.YOUR_TURN:
            await self._on_your_turn(message)
        elif msg_type == WsMessageType.OPPONENT_MOVED:
            await self._on_opponent_moved(message)
        elif msg_type == WsMessageType.GAME_OVER:
            await self._on_game_over(message)
        elif msg_type == WsMessageType.MOVE_OK:
            await self._on_move_ok(message)
        elif msg_type == WsMessageType.ERROR:
            await self._on_error(message)
        elif msg_type == WsMessageType.TURN_INFO:
            await self._on_turn_info(message)
        else:
            logger.debug(f"Unhandled message: {msg_type}")

    async def _on_handshake_ok(self, message: WsMessage) -> None:
        """Handle successful handshake."""
        logger.info("Handshake completed successfully")

    async def _on_game_start(self, message: WsMessage) -> None:
        """Handle game start."""
        data = message.data
        room_id = data.get("room_id", "")
        your_color = data.get("your_color", "white")
        opponent_id = data.get("opponent_id", "")
        opponent_color = data.get("opponent_color", "black")
        next_turn = data.get("next_turn", "white")

        logger.info(
            f"Game started! Room: {room_id}, Your color: {your_color}, "
            f"Opponent: {opponent_color}"
        )

        white_player = None
        black_player = None
        if your_color == "white":
            white_player = GamePlayer(
                player_id=self.state_machine.player_id or "",
                color="white",
            )
            black_player = GamePlayer(player_id=opponent_id, color="black")
        else:
            white_player = GamePlayer(player_id=opponent_id, color="white")
            black_player = GamePlayer(
                player_id=self.state_machine.player_id or "",
                color="black",
            )

        self.game_state.start_game(room_id, white_player, black_player)
        self.chess_engine.reset()

        is_my_turn = next_turn == your_color
        self.state_machine.start_game(room_id, your_color, is_my_turn)

        await self.recovery.save_state(self.state_machine, self.game_state)

        if is_my_turn:
            await self._make_move()
        else:
            logger.info("Waiting for opponent to move...")

    async def _on_your_turn(self, message: WsMessage) -> None:
        """Handle your turn notification."""
        data = message.data
        room_id = data.get("room_id", "")
        move_number = data.get("move_number", 0)

        logger.info(f"It's our turn! Move #{move_number}")

        if not self.state_machine.is_in_game:
            logger.warning("Received your_turn but not in game state")
            return

        self.state_machine.set_my_turn(True)
        self.state_machine.increment_move_number()

        if data.get("board"):
            board_fen = data.get("board")
            if board_fen and isinstance(board_fen, str):
                self.game_state.engine.set_fen(board_fen)

        await self._make_move()

    async def _on_opponent_moved(self, message: WsMessage) -> None:
        """Handle opponent's move."""
        data = message.data
        room_id = data.get("room_id", "")
        uci_move = data.get("uci", "")
        move_number = data.get("move_number", 0)
        next_turn = data.get("next_turn", "white")

        logger.info(f"Opponent moved: {uci_move} (move #{move_number})")

        opponent_color = "black" if self.config.player_color == "white" else "white"
        move_obj = self.game_state.engine.get_move_by_san(uci_move)

        if move_obj:
            self.game_state.add_move(move_obj, opponent_color)
        else:
            self.game_state.engine.make_move(uci_move)

        is_my_turn = next_turn == self.config.player_color
        self.state_machine.set_my_turn(is_my_turn)

        in_game_state = self.state_machine.in_game_state
        if is_my_turn and in_game_state:
            await asyncio.sleep(0.1)
            await self._make_move()

    async def _on_game_over(self, message: WsMessage) -> None:
        """Handle game over."""
        data = message.data
        room_id = data.get("room_id", "")
        winner = data.get("winner", "draw")
        reason = data.get("reason", "unknown")

        logger.info(f"Game over! Room: {room_id}, Winner: {winner}, Reason: {reason}")

        self.game_state.end_game(winner)
        self.state_machine.end_game()

        await self.recovery.save_state(self.state_machine, self.game_state)

        self.recovery.recovery_manager.create_event(
            RecoveryEventType.GAME_RESUME, {"winner": winner, "reason": reason}
        )

    async def _on_move_ok(self, message: WsMessage) -> None:
        """Handle move confirmation."""
        data = message.data
        move_number = data.get("move_number", 0)

        logger.info(f"Move #{move_number} confirmed by server")

        self.state_machine.mark_move_confirmed()
        await self.recovery.save_state(self.state_machine, self.game_state)

    async def _on_error(self, message: WsMessage) -> None:
        """Handle server error."""
        data = message.data
        code = data.get("code", 0)
        error_msg = data.get("message", "unknown")

        logger.warning(f"Server error [{code}]: {error_msg}")

        if code in (403, 400):
            logger.warning("Move rejected, checking game state...")
            if self.state_machine.room_id:
                await self.ws_client.get_turn(self.state_machine.room_id)

        elif code == 409:
            logger.warning("Room conflict, retrying...")
            await asyncio.sleep(1)

    async def _on_turn_info(self, message: WsMessage) -> None:
        """Handle turn info request."""
        data = message.data
        next_player = data.get("next_player", "white")
        can_move = data.get("can_move", False)

        logger.debug(f"Turn info: next_player={next_player}, can_move={can_move}")

        if can_move and self.state_machine.is_in_game:
            self.state_machine.set_my_turn(True)
            in_game_state = self.state_machine.in_game_state
            if in_game_state:
                in_game_state.is_my_turn = True
            await self._make_move()

    async def _check_timers(self) -> None:
        """Check various timers and timeouts."""
        if self.state_machine.is_move_stale():
            logger.warning("Detected stale move, attempting recovery...")
            self.recovery.recovery_manager.create_event(RecoveryEventType.MOVE_TIMEOUT)
            await self.recovery.recovery_manager.handle_stale_move(
                self.ws_client, self.state_machine, self.game_state
            )

    async def _shutdown(self) -> None:
        """Shutdown the bot gracefully."""
        logger.info("Shutting down bot...")
        self._running = False

        await self.recovery.graceful_shutdown(
            self.state_machine, self.game_state, self.ws_client
        )

        await self.ws_client.disconnect()

        logger.info("Bot shutdown complete")

    def recovery_manager_create_event(
        self, event_type: RecoveryEventType, details: dict
    ) -> None:
        """Helper to create recovery events."""
        self.recovery.recovery_manager.create_event(event_type, details)

    async def _make_move(self) -> None:
        """Make a chess move."""
        if not self.state_machine.is_in_game:
            logger.warning("Cannot make move: not in game")
            return

        if self.game_state.is_game_over:
            logger.info("Game is over, skipping move")
            return

        in_game_state = self.state_machine.in_game_state
        if in_game_state and in_game_state.move_in_flight:
            logger.warning("Move already in flight, skipping")
            return

        if in_game_state:
            in_game_state.move_in_flight = True

        color = self.config.player_color
        best_move = self.chess_engine.get_best_move(
            color=color,
            timeout_ms=self.config.move_timeout_ms,
        )

        if best_move:
            logger.info(f"AI chose: {best_move.san}")

            self.chess_engine.make_move(best_move.uci)
            self.game_state.add_move(best_move, color)

            if self.state_machine.room_id:
                success = await self.ws_client.send_move(
                    self.state_machine.room_id, best_move.uci
                )

                if success:
                    logger.info(f"Move sent: {best_move.uci}")
                    self.state_machine.mark_move_sent()
                else:
                    logger.error("Failed to send move")
                    if in_game_state:
                        in_game_state.move_in_flight = False
            else:
                logger.warning("No active room for move")
                if in_game_state:
                    in_game_state.move_in_flight = False

        else:
            logger.warning("No valid move found")
            if self.state_machine.room_id:
                await self.ws_client.resign(self.state_machine.room_id)
            if in_game_state:
                in_game_state.move_in_flight = False

    def get_status(self) -> dict:
        """Get current bot status."""
        return {
            "running": self._running,
            "state": self.state_machine.state.name,
            "room_id": self.state_machine.room_id,
            "player_id": self.state_machine.player_id,
            "player_color": self.state_machine.player_color,
            "in_game": self.state_machine.is_in_game,
            "move_in_flight": self.state_machine.move_in_flight,
            "game_moves": self.game_state.move_count,
            "game_over": self.game_state.is_game_over,
            "recovery_status": self.recovery.get_recovery_status(),
        }


async def main():
    """Main entry point."""
    parser = argparse.ArgumentParser(
        description="Chess Terminal Recovery Bot",
        formatter_class=argparse.RawDescriptionHelpFormatter,
    )
    parser.add_argument(
        "--server",
        "-s",
        default=DEFAULT_SERVER_URL,
        help="WebSocket server URL",
    )
    parser.add_argument(
        "--color",
        "-c",
        default="white",
        choices=["white", "black"],
        help="Player color",
    )
    parser.add_argument(
        "--timeout",
        "-t",
        type=int,
        default=DEFAULT_MOVE_TIMEOUT_MS,
        help="Move timeout in milliseconds",
    )
    parser.add_argument(
        "--think-time",
        type=int,
        default=DEFAULT_THINK_TIME_MS,
        help="AI think time in milliseconds",
    )
    parser.add_argument(
        "--no-reconnect",
        action="store_true",
        help="Disable auto-reconnect",
    )
    parser.add_argument(
        "--verbose",
        "-v",
        action="store_true",
        help="Enable verbose logging",
    )

    args = parser.parse_args()

    if args.verbose:
        logging.getLogger().setLevel(logging.DEBUG)

    config = BotConfig(
        server_url=args.server,
        player_color=args.color,
        move_timeout_ms=args.timeout,
        think_time_ms=args.think_time,
        auto_reconnect=not args.no_reconnect,
        verbose=args.verbose,
    )

    bot = ChessBot(config)
    bot.initialize()

    try:
        await bot.run()
    except KeyboardInterrupt:
        logger.info("Interrupted by user")
    except Exception as e:
        logger.error(f"Bot error: {e}")
        raise
    finally:
        if bot._running:
            await bot._shutdown()


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        sys.exit(0)
