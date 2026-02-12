"""Tests for state machine module."""

import pytest
import threading
from datetime import datetime, timedelta

from chess_bot.state_machine import BotState, BotStateMachine, InGameStateData


class TestBotState:
    """Tests for BotState enum."""

    def test_state_values(self):
        """Test that all expected states exist."""
        assert BotState.DISCONNECTED is not None
        assert BotState.HANDSHAKING is not None
        assert BotState.IDLE is not None
        assert BotState.IN_GAME is not None
        assert BotState.WAITING_FOR_RESTART is not None
        assert BotState.GAME_OVER is not None

    def test_state_ordering(self):
        """Test that states can be compared."""
        assert BotState.DISCONNECTED != BotState.IN_GAME
        assert BotState.IDLE != BotState.IN_GAME


class TestInGameStateData:
    """Tests for InGameStateData."""

    def test_default_values(self):
        """Test default initialization."""
        state = InGameStateData()
        assert state.room_id == ""
        assert state.is_my_turn is False
        assert state.awaiting_confirmation is False
        assert state.move_in_flight is False
        assert state.last_move_number == 0
        assert state.move_sent_at is None

    def test_serialization(self):
        """Test to_dict and from_dict."""
        original = InGameStateData(
            room_id="test-room-123",
            is_my_turn=True,
            awaiting_confirmation=True,
            move_in_flight=True,
            last_move_number=5,
            move_sent_at=datetime.now(),
        )

        serialized = original.to_dict()
        restored = InGameStateData.from_dict(serialized)

        assert restored.room_id == original.room_id
        assert restored.is_my_turn == original.is_my_turn
        assert restored.awaiting_confirmation == original.awaiting_confirmation
        assert restored.move_in_flight == original.move_in_flight
        assert restored.last_move_number == original.last_move_number

    def test_serialization_with_none_time(self):
        """Test serialization when move_sent_at is None."""
        state = InGameStateData()
        serialized = state.to_dict()
        restored = InGameStateData.from_dict(serialized)

        assert restored.move_sent_at is None


class TestBotStateMachine:
    """Tests for BotStateMachine."""

    def test_initial_state(self):
        """Test initial state after creation."""
        sm = BotStateMachine()
        assert sm.state == BotState.DISCONNECTED
        assert not sm.is_connected
        assert not sm.is_in_game

    def test_state_transition(self):
        """Test state transitions."""
        sm = BotStateMachine()

        sm.state = BotState.HANDSHAKING
        assert sm.state == BotState.HANDSHAKING

        sm.state = BotState.IDLE
        assert sm.state == BotState.IDLE
        assert sm.is_connected

    def test_thread_safety(self):
        """Test that state operations are thread-safe."""
        sm = BotStateMachine()
        errors = []
        barrier = threading.Barrier(10)

        def change_state():
            try:
                barrier.wait()
                for _ in range(100):
                    sm.state = BotState.IN_GAME
                    assert sm.state == BotState.IN_GAME
                    sm.state = BotState.IDLE
                    assert sm.state == BotState.IDLE
            except Exception as e:
                errors.append(e)

        threads = [threading.Thread(target=change_state) for _ in range(10)]
        for t in threads:
            t.start()
        for t in threads:
            t.join()

        assert len(errors) == 0

    def test_start_game(self):
        """Test starting a new game."""
        sm = BotStateMachine()

        sm.start_game("room-123", "white", True)

        assert sm.state == BotState.IN_GAME
        assert sm.is_in_game
        assert sm.room_id == "room-123"
        assert sm.player_color == "white"

        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.room_id == "room-123"
        assert in_game_state.is_my_turn is True

    def test_end_game(self):
        """Test ending a game."""
        sm = BotStateMachine()
        sm.start_game("room-123", "white", True)

        sm.end_game()

        assert sm.state == BotState.IDLE
        assert not sm.is_in_game
        assert sm.room_id is None

    def test_set_my_turn(self):
        """Test setting turn."""
        sm = BotStateMachine()
        sm.start_game("room-123", "white", True)

        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.is_my_turn is True

        sm.set_my_turn(False)
        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.is_my_turn is False

        sm.set_my_turn(True)
        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.is_my_turn is True

    def test_mark_move_sent(self):
        """Test marking move as sent."""
        sm = BotStateMachine()
        sm.start_game("room-123", "white", True)

        sm.mark_move_sent()

        assert sm.move_in_flight is True
        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.move_in_flight is True
        assert in_game_state.move_sent_at is not None

    def test_mark_move_confirmed(self):
        """Test marking move as confirmed."""
        sm = BotStateMachine()
        sm.start_game("room-123", "white", True)
        sm.mark_move_sent()

        sm.mark_move_confirmed()

        assert sm.move_in_flight is False
        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert not in_game_state.awaiting_confirmation
        assert not in_game_state.is_my_turn

    def test_increment_move_number(self):
        """Test incrementing move number."""
        sm = BotStateMachine()
        sm.start_game("room-123", "white", True)

        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.last_move_number == 0

        sm.increment_move_number()
        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.last_move_number == 1

        sm.increment_move_number()
        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert in_game_state.last_move_number == 2

    def test_player_id(self):
        """Test setting player ID."""
        sm = BotStateMachine()

        assert sm.player_id is None

        sm.set_player_id("player-123")
        assert sm.player_id == "player-123"

    def test_serialization(self):
        """Test full state serialization."""
        sm = BotStateMachine()
        sm.set_player_id("player-123")
        sm.start_game("room-123", "white", True)
        sm.mark_move_sent()

        serialized = sm.to_dict()
        restored = BotStateMachine.from_dict(serialized)

        assert restored.player_id == sm.player_id
        assert restored.room_id == sm.room_id
        assert restored.player_color == sm.player_color

    def test_is_move_stale(self):
        """Test stale move detection."""
        sm = BotStateMachine()
        sm.start_game("room-123", "white", True)
        sm.mark_move_sent()

        # Move should not be stale immediately
        assert not sm.is_move_stale(timeout_ms=1000)

    def test_get_time_since_last_state_change(self):
        """Test time tracking."""
        sm = BotStateMachine()

        initial_time = sm.get_time_since_last_state_change()
        assert initial_time < 0.1  # Should be very small

        sm.state = BotState.IDLE
        time_after_change = sm.get_time_since_last_state_change()
        assert time_after_change < 0.1

    def test_awaiting_confirmation(self):
        """Test awaiting confirmation flag."""
        sm = BotStateMachine()
        sm.start_game("room-123", "white", True)

        in_game_state = sm.in_game_state
        assert in_game_state is not None
        assert not in_game_state.awaiting_confirmation

        in_game_state.awaiting_confirmation = True
        assert sm.awaiting_confirmation is True


if __name__ == "__main__":
    pytest.main([__file__, "-v"])
