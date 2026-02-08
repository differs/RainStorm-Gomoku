# Key Files Reference

## Server-Side (Rust)

### Core Game Logic
- `/home/de/works/rainstorm/src/game/mod.rs` (740 lines)
  - Board representation and state management
  - Win detection algorithms
  - Game rules (Freestyle and Renju)
  - Move validation

- `/home/de/works/rainstorm/src/room/service.rs` (1400+ lines)
  - RoomService: Main game room actor
  - Move handling: `handle_make_move()`
  - Game over logic: `handle_game_over()`
  - Turn management: `notify_your_turn()`
  - Spectator support
  - Player connection management

- `/home/de/works/rainstorm/src/room/mod.rs`
  - RoomCommand enum (actor pattern)
  - RoomState structure
  - RoomRegistry and RoomHandle

### State Management
- `/home/de/works/rainstorm/src/state.rs` (169 lines)
  - AppState: Global application state
  - PlayerHotRegistry: Sharded concurrent player data (32 shards)
  - PlayerHotData: Online player state
  - Player registry functions

### Messages & Protocol
- `/home/de/works/rainstorm/src/messages.rs` (445 lines)
  - ClientMessage enum: All client→server message types
  - ServerMessage enum: All server→client message types
  - Complete message definitions with documentation
  - New protocol: game_start, your_turn, opponent_moved, game_over

### Configuration
- `/home/de/works/rainstorm/src/config/mod.rs` (343 lines)
  - GameConfig: move_timeout_seconds, disconnect_timeout_seconds
  - RoomConfig: idle_timeout_seconds, cleanup_delay_seconds
  - RedisConfig, DatabaseConfig, MatchmakingConfig
  - All configuration structures with defaults

### Main Server
- `/home/de/works/rainstorm/src/main.rs` (1600+ lines)
  - WebSocket handler: `handle_ws_session()`
  - Message handler: `handle_client_message()`
  - Route handlers for all message types
  - HTTP endpoints (/ws, /rooms_list, /room_detail, /metrics, /health)

### Supporting Services
- `/home/de/works/rainstorm/src/elo/mod.rs`
  - ELO rating calculation
  - Ad bonus multiplier calculations
  - Rank determination

- `/home/de/works/rainstorm/src/matchmaking/service.rs`
  - Matchmaking queue management
  - Player matching algorithms

- `/home/de/works/rainstorm/src/db/mod.rs`
  - Database operations
  - Player statistics storage
  - Game record persistence

- `/home/de/works/rainstorm/src/redis/mod.rs`
  - Game outcome caching
  - Player last game tracking
  - Ad bonus claim tracking

- `/home/de/works/rainstorm/src/metrics.rs`
  - Game duration tracking
  - Active games/connections counting
  - Prometheus metrics exposure

---

## Client-Side (Kotlin/Android)

### WebSocket Communication
- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/websocket/GomokuWebSocketClient.kt` (142 lines)
  - WebSocket connection management
  - Message parsing and emission
  - Connection state management
  - Reconnection logic

### Data Transfer Objects (DTOs)
- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ClientMessages.kt` (128 lines)
  - Serializable client message definitions
  - Handshake, CreateRoom, JoinRoom, MakeMove, Resign, etc.
  - Sealed class pattern for type-safe messages

- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/dto/ServerMessages.kt` (200+ lines)
  - Serializable server message definitions
  - GameStart, YourTurn, OpponentMoved, GameOver, etc.
  - Error messages, spectator messages, stats responses

### Game ViewModel
- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/viewmodel/GameViewModel.kt` (300+ lines)
  - Main game state management
  - Game flow orchestration
  - Turn management
  - AI difficulty selection
  - Local vs online game modes

### Game Repository
- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/data/repository/GameRepository.kt`
  - Game state repository pattern
  - Message event handling
  - Game history management
  - Spectator game management

### Game UI
- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/screens/game/GameScreen.kt`
  - Main game UI
  - Move input handling
  - Turn indicators
  - Board rendering

- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/main/java/com/gomoku/client/presentation/ui/components/GameBoard.kt`
  - Clickable game board component
  - Stone rendering
  - Move validation UI feedback

---

## Key Configuration Files

- `/home/de/works/rainstorm/config.yaml`
  - Server port and host
  - Game timeouts (move_timeout_seconds: 60, disconnect_timeout_seconds: 120)
  - Room idle timeouts
  - ELO multipliers for ad bonus
  - Database and Redis connection settings

- `/home/de/works/rainstorm/Cargo.toml`
  - Rust dependencies
  - Actix-web, Tokio, DashMap, serde, etc.

---

## Test Files

- `/home/de/works/rainstorm/src/game/tests.rs` (100+ tests)
  - Board creation tests
  - Move validation tests
  - Win detection tests (horizontal, vertical, diagonal, anti-diagonal)
  - Game rule tests (freestyle vs renju)

- `/home/de/works/rainstorm/kotlin-rainstorm-client/app/src/test/java/com/gomoku/client/GameLogicTests.kt`
  - Client-side game logic tests

---

## Documentation Files

- `/home/de/works/rainstorm/README.md` - Project overview
- `/home/de/works/rainstorm/CODE_STYLE.md` - Code style guide
- `/home/de/works/rainstorm/ISSUES.md` - Known issues
- `/home/de/works/rainstorm/ARCHITECTURE.md` - This comprehensive architecture document

---

## Important Code Locations by Feature

### Turn Management
- Server: `src/room/service.rs` - `handle_make_move()`, `notify_your_turn()`
- Client: `GameViewModel.kt` - Turn state management
- Messages: `src/messages.rs` - YourTurn, OpponentMoved messages

### Move Validation
- Server: `src/game/mod.rs` - `Board::is_valid_move()`, `Board::make_move()`
- Server: `src/room/service.rs` - `handle_make_move()` for additional checks
- Client: `GameBoard.kt` - UI-level validation feedback

### Game Over Detection
- Server: `src/game/mod.rs` - `Board::check_winner()`
- Server: `src/room/service.rs` - `handle_game_over()`, `save_game_to_database()`
- Client: `GameViewModel.kt` - Game result UI

### Time Management
- Config: `src/config/mod.rs` - GameConfig struct with timeout fields
- Status: Currently configured but not actively enforced
- Metrics: `src/metrics.rs` - Game duration tracking

### Player State
- Server: `src/state.rs` - PlayerHotData, player registry
- Server: `src/main.rs` - Player registration in `handle_handshake()`
- Client: `GameViewModel.kt` - Player state observations

### Message Protocol
- Definition: `src/messages.rs` (server), `data/dto/` (client)
- Handling: `src/main.rs` `handle_client_message()`
- Serialization: Serde on server, Kotlinx.serialization on client

### Spectator Features
- Server: `src/room/service.rs` - `handle_add_spectator()`, `handle_remove_spectator()`
- Messages: `src/messages.rs` - SpectatorGameStart, SpectatorGameOver
- Client: `SpectatorScreen.kt`, `SpectatorGameRoom.kt` model

### ELO System
- Calculation: `src/elo/mod.rs` - EloCalculator
- Storage: `src/db/mod.rs` - Database updates
- Ad Bonus: `src/main.rs` - `RequestAdBonus` handler
- Redis: `src/redis/mod.rs` - Game outcome caching

