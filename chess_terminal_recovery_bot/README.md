# Chess Terminal Recovery Bot

A Python3 chess bot with terminal recovery simulation, inspired by [rainstorm-auto-bot](https://github.com/your-org/rainstorm-auto-bot) patterns. This bot connects to a chess server, plays games, and handles terminal disconnects gracefully with state persistence and recovery.

## Features

- **WebSocket Communication**: Full async WebSocket client with reconnection support
- **State Machine**: Robust state machine pattern for bot state management
- **Terminal Recovery**: Graceful shutdown handling and state persistence
- **Move Tracking**: Track moves in-flight and recover from network issues
- **Auto-Reconnect**: Exponential backoff reconnection strategy
- **Periodic State Save**: Automatic state backup during gameplay

## Architecture

The bot is structured into several key modules:

```
chess_bot/
├── config.py              # Configuration constants and BotConfig class
├── state_machine.py       # Bot state management with thread safety
├── chess_engine.py        # Chess move generation and evaluation
├── game_state.py          # Game state and move tracking
├── ws_client.py          # WebSocket client with recovery
├── terminal_recovery.py   # Recovery mechanisms and signal handling
└── main.py               # Main bot entry point
```

## Installation

```bash
# Create virtual environment
python -m venv venv
source venv/bin/activate  # Linux/Mac
# or
.\venv\Scripts\activate  # Windows

# Install dependencies
pip install -e ".[dev]"
```

## Usage

```bash
# Basic usage
python -m chess_bot.main --server ws://localhost:8765 --color white

# With timeout settings
python -m chess_bot.main -s ws://chess-server.com -c black -t 5000 --think-time 3000

# Disable auto-reconnect
python -m chess_bot.main --no-reconnect

# Verbose logging
python -m chess_bot.main -v
```

## Command Line Options

| Option | Short | Default | Description |
|--------|-------|---------|-------------|
| `--server` | `-s` | ws://localhost:8765 | WebSocket server URL |
| `--color` | `-c` | white | Player color (white/black) |
| `--timeout` | `-t` | 5000 | Move timeout in milliseconds |
| `--think-time` | | 3000 | AI think time in milliseconds |
| `--no-reconnect` | | False | Disable auto-reconnect |
| `--verbose` | `-v` | False | Enable verbose logging |

## Recovery Mechanisms

### State Persistence

The bot saves its state periodically to `~/.chess_bot/bot_state.json`. This includes:
- Bot configuration
- State machine state
- Game state (board position, moves)
- Chess engine FEN

### Graceful Shutdown

On receiving SIGINT, SIGTERM, or SIGHUP:
1. Current state is saved to disk
2. WebSocket connection is closed cleanly
3. Periodic save tasks are cancelled

### Network Recovery

When disconnected:
1. Exponential backoff reconnection (1s, 2s, 4s, ... max 60s)
2. Up to 10 reconnection attempts
3. State verification after reconnect
4. Resume game if in progress

### Move Tracking

- Moves in-flight are tracked with timestamps
- Stale moves (no confirmation within timeout) trigger state recovery
- Move confirmation resets the in-flight flag

## State Machine

The bot follows this state transition pattern:

```
DISCONNECTED -> HANDSHAKING -> IDLE
                              |
                              v
                      WAITING_FOR_RESTART
                              |
                              v
                        (quick match) -> IN_GAME -> (game over) -> WAITING_FOR_RESTART
```

## WebSocket Protocol

The bot implements these message types:

| Type | Direction | Description |
|------|-----------|-------------|
| handshake | bidirectional | Initial authentication |
| game_start | server->bot | Game begins |
| your_turn | server->bot | Move request |
| opponent_moved | server->bot | Opponent move |
| make_move | bot->server | Send move |
| game_over | server->bot | Game ended |
| error | server->bot | Server error |

## Testing

```bash
# Run all tests
pytest tests/

# Run specific test file
pytest tests/test_state_machine.py -v

# Run with coverage
pytest --cov=chess_bot tests/
```

## Configuration File

You can also create a configuration file:

```json
{
    "server_url": "ws://localhost:8765",
    "player_color": "white",
    "move_timeout_ms": 5000,
    "think_time_ms": 3000,
    "auto_reconnect": true
}
```

Then run:
```bash
python -m chess_bot.main --config config.json
```

## Development

### Adding New Message Handlers

1. Add message type to `WsMessageType` enum in `ws_client.py`
2. Register handler in `ChessBot._setup_message_handlers()`
3. Implement handler method in `ChessBot` class

### Extending the Chess Engine

The `ChessEngine` class provides:
- Legal move generation
- Position evaluation
- Move execution

To add a stronger AI, override `get_best_move()` with your evaluation function.

## Recovery Simulation

For testing recovery mechanisms, use the `RecoverySimulation` class:

```python
from chess_bot.terminal_recovery import RecoverySimulation

sim = RecoverySimulation(
    disconnect_probability=0.01,  # 1% chance per check
    min_interval=10.0            # minimum 10s between disconnects
)

# In your main loop
if sim.should_simulate_disconnect():
    await bot.ws_client.disconnect()
```

## License

MIT License - see LICENSE file for details.
