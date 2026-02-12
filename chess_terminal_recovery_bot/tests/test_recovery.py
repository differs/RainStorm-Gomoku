"""Tests for terminal recovery module."""

import asyncio
import pytest
import tempfile
import os
from datetime import datetime, timedelta
from pathlib import Path
from unittest.mock import Mock, AsyncMock, patch

from chess_bot.terminal_recovery import (
    RecoveryEventType,
    RecoveryEvent,
    StateSerializer,
    RecoveryManager,
    SignalHandler,
    TerminalRecovery,
    RecoverySimulation,
)
from chess_bot.state_machine import BotState, BotStateMachine, InGameStateData
from chess_bot.game_state import GameState, GamePlayer
from chess_bot.config import BotConfig


class TestRecoveryEvent:
    """Tests for RecoveryEvent."""

    def test_event_creation(self):
        """Test basic event creation."""
        event = RecoveryEvent(type=RecoveryEventType.SHUTDOWN)
        assert event.type == RecoveryEventType.SHUTDOWN
        assert event.timestamp is not None
        assert event.recovered is False
        assert event.details == {}

    def test_event_with_details(self):
        """Test event with details."""
        details = {"room_id": "test-123", "reason": "timeout"}
        event = RecoveryEvent(type=RecoveryEventType.MOVE_TIMEOUT, details=details)
        assert event.details["room_id"] == "test-123"
        assert event.details["reason"] == "timeout"


class TestStateSerializer:
    """Tests for StateSerializer."""

    @pytest.fixture
    def temp_dir(self):
        """Create temporary directory for tests."""
        with tempfile.TemporaryDirectory() as tmpdir:
            yield Path(tmpdir)

    @pytest.fixture
    def serializer(self, temp_dir):
        """Create serializer with temp directory."""
        return StateSerializer(state_file=temp_dir / "test_state.json")

    @pytest.fixture
    def bot_state(self):
        """Create test bot state."""
        sm = BotStateMachine()
        sm.set_player_id("test-player-123")
        sm.start_game("test-room-456", "white", True)
        return sm

    @pytest.fixture
    def game_state(self):
        """Create test game state."""
        gs = GameState()
        gs.start_game("test-room-456")
        return gs

    @pytest.fixture
    def config(self):
        """Create test config."""
        return BotConfig(server_url="ws://localhost:8765")

    def test_save_and_load(self, serializer, bot_state, game_state, config):
        """Test saving and loading state."""
        # Save state
        result = serializer.save_state(bot_state, game_state, config)
        assert result is True
        assert serializer.state_file.exists()

        # Load state
        data, timestamp = serializer.load_state()
        assert data is not None
        assert timestamp is not None

        # Verify data
        assert data["bot_config"]["server_url"] == "ws://localhost:8765"
        assert data["state_machine"]["player_id"] == "test-player-123"
        assert data["state_machine"]["state"] == "IN_GAME"

    def test_delete_state(self, serializer, bot_state, game_state, config):
        """Test deleting state file."""
        serializer.save_state(bot_state, game_state, config)
        assert serializer.state_file.exists()

        result = serializer.delete_state()
        assert result is True
        assert not serializer.state_file.exists()

    def test_is_state_stale(self, serializer, bot_state, game_state, config):
        """Test stale state detection."""
        # Fresh state should not be stale
        assert serializer.is_state_stale(max_age_hours=1) is False

        # After deleting, should be stale
        serializer.delete_state()
        assert serializer.is_state_stale() is True

    def test_nonexistent_state(self):
        """Test loading nonexistent state."""
        serializer = StateSerializer(state_file=Path("/nonexistent/state.json"))
        data, timestamp = serializer.load_state()
        assert data is None
        assert timestamp is None


class TestRecoveryManager:
    """Tests for RecoveryManager."""

    @pytest.fixture
    def manager(self):
        """Create recovery manager."""
        return RecoveryManager()

    def test_record_event(self, manager):
        """Test recording events."""
        event = RecoveryEvent(type=RecoveryEventType.SHUTDOWN)
        manager.record_event(event)

        assert len(manager.recent_events) == 1
        assert manager.recent_events[0].type == RecoveryEventType.SHUTDOWN

    def test_clear_events(self, manager):
        """Test clearing events."""
        for _ in range(5):
            manager.record_event(RecoveryEvent(type=RecoveryEventType.SHUTDOWN))

        assert len(manager.recent_events) == 5

        manager.clear_events()
        assert len(manager.recent_events) == 0

    def test_create_event(self, manager):
        """Test creating and recording event."""
        event = manager.create_event(RecoveryEventType.RECONNECT, {"attempt": 3})

        assert event.type == RecoveryEventType.RECONNECT
        assert event.details["attempt"] == 3
        assert len(manager.recent_events) == 1


class TestSignalHandler:
    """Tests for SignalHandler."""

    def test_initial_state(self):
        """Test initial state."""
        handler = SignalHandler()
        assert handler.shutdown_requested is False

    def test_shutdown_request(self):
        """Test shutdown request."""
        handler = SignalHandler()
        handler._shutdown_requested = True

        assert handler.shutdown_requested is True


class TestRecoverySimulation:
    """Tests for RecoverySimulation."""

    def test_initial_state(self):
        """Test initial simulation state."""
        sim = RecoverySimulation()
        assert sim.disconnect_count == 0

    def test_reset(self):
        """Test resetting simulation."""
        sim = RecoverySimulation(disconnect_probability=1.0)

        # Trigger some disconnects
        for _ in range(5):
            sim.should_simulate_disconnect()

        assert sim.disconnect_count == 5

        sim.reset()
        assert sim.disconnect_count == 0

    def test_min_interval(self):
        """Test minimum interval between disconnects."""
        sim = RecoverySimulation(disconnect_probability=1.0, min_interval=10.0)

        # First call should succeed
        assert sim.should_simulate_disconnect() is True

        # Second call should be blocked by min_interval
        assert sim.should_simulate_disconnect() is False

    def test_max_disconnects(self):
        """Test maximum number of simulated disconnects."""
        sim = RecoverySimulation(disconnect_probability=1.0, min_interval=0.0)

        # Simulate more than 10 disconnects
        for _ in range(15):
            sim.should_simulate_disconnect()

        # Should stop after 10
        assert sim.should_simulate_disconnect() is False


class TestTerminalRecovery:
    """Tests for TerminalRecovery."""

    @pytest.fixture
    def temp_dir(self):
        """Create temporary directory."""
        with tempfile.TemporaryDirectory() as tmpdir:
            yield Path(tmpdir)

    @pytest.fixture
    def recovery(self, temp_dir):
        """Create terminal recovery instance."""
        config = BotConfig()
        return TerminalRecovery(config=config, state_file=temp_dir / "recovery.json")

    def test_initialization(self, recovery):
        """Test recovery initialization."""
        recovery.initialize()
        assert recovery._initialized is True

        status = recovery.get_recovery_status()
        assert status["initialized"] is True
        assert status["shutdown_requested"] is False

    def test_shutdown(self, recovery):
        """Test recovery shutdown."""
        recovery.initialize()
        recovery.shutdown()
        assert recovery._initialized is False

    def test_recovery_status(self, recovery):
        """Test recovery status reporting."""
        status = recovery.get_recovery_status()
        assert "initialized" in status
        assert "shutdown_requested" in status
        assert "recovery_in_progress" in status
        assert "recent_events" in status
        assert "state_file_exists" in status


if __name__ == "__main__":
    pytest.main([__file__, "-v"])
