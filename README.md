# Rainstorm - Gomoku Game Server & Client

A production-ready Gomoku (Five-in-a-Row) game server with Android client, featuring real-time multiplayer, ELO rating system, and AI opponents.

[![Google Play](https://img.shields.io/badge/Google%20Play-上架-00C853?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=org.wedevs.gomokurainstorm)

**Live on Google Play**: [Rainstorm Gomoku](https://play.google.com/store/apps/details?id=org.wedevs.gomokurainstorm)

## Architecture

```
rainstorm/
├── src/                          # Rust game server
│   ├── main.rs                   # Server entry point
│   ├── messages.rs               # WebSocket message definitions
│   ├── room/                     # Game room management
│   ├── matchmaking/              # Matchmaking system
│   ├── game/                     # Game logic (board, rules)
│   ├── redis/                    # Redis cache integration
│   ├── db/                       # Database layer
│   ├── elo/                      # ELO rating calculation
│   └── crypto/                   # Cryptographic utilities
├── kotlin-rainstorm-client/      # Android client (Kotlin/Jetpack Compose)
├── rainstorm-auto-bot/           # AI bot client
├── rainstorm-ai/                 # Rust AI library
└── shared-schema/                # Protocol definitions
```

## Features

- **Real-time Multiplayer**: WebSocket-based game server with sub-second latency
- **Matchmaking**: Automatic player pairing based on ELO rating
- **Game Variants**: Freestyle and Renju rule sets
- **ELO Rating System**: Competitive ranking with statistical tracking
- **Spectator Mode**: Watch ongoing games as a spectator
- **Reconnection Support**: Resume games after network interruptions
- **Ad Bonus System**: Double ELO rewards for watching ads
- **AI Opponents**: Native AI and Rapfi NNUE integration
- **Multi-language Support**: Internationalization ready

## Tech Stack

### Server
- **Language**: Rust 1.70+
- **Web Framework**: Actix-web
- **WebSocket**: Tungstenite
- **Cache**: Redis
- **Database**: SQLite (player data)

### Client
- **Language**: Kotlin
- **UI**: Jetpack Compose
- **Architecture**: MVVM + Clean Architecture
- **WebSocket**: OkHttp

### AI
- **Native Engine**: Alpha-Beta search with VCF/VCA
- **NNUE Engine**: Rapfi integration for strong AI

## Getting Started

### Prerequisites

- Rust 1.70+
- Redis server
- Android Studio (for client)

### Running the Server

```bash
# Development
cargo run -p rainstorm-server

# Production
cargo build -p rainstorm-server --release
./target/release/rainstorm-server
```

### Android Client

```bash
cd kotlin-rainstorm-client
./gradlew assembleDebug
```

### AI Bot

```bash
# Native AI mode
cargo run -p gomoku-bot -- --level 10

# Rapfi NNUE mode
cargo run -p gomoku-bot --features rapfi --release -- --level 18
```

## WebSocket Protocol

### Client → Server Messages

| Message | Description |
|---------|-------------|
| `handshake` | Initial authentication |
| `create_room` | Create a new game room |
| `join_room` | Join existing room |
| `quick_match` | Enter matchmaking queue |
| `make_move` | Place a stone |
| `resign` | Surrender the game |
| `watch_room` | Spectate a game |
| `get_stats` | Query player statistics |
| `get_leaderboard` | Get top players |

### Server → Client Messages

| Message | Description |
|---------|-------------|
| `handshake_ok` | Authentication successful |
| `match_found` | Matchmaking completed |
| `game_state` | Full game state update |
| `turn_info` | Current turn information |
| `game_over` | Game ended |
| `stats_response` | Player statistics |
| `leaderboard_response` | Rankings |

### Unified Game State

The `game_state` message provides the complete game state:

```json
{
  "type": "game_state",
  "room_id": "uuid",
  "status": "in_progress",
  "board": [0,0,1,2,...],
  "your_color": "black",
  "opponent_id": "...",
  "opponent_color": "white",
  "next_turn": "black",
  "can_move": true,
  "move_number": 5,
  "time_limit": 60,
  "remaining_time": 45
}
```

## Game Rules

### Freestyle
- Standard Gomoku: five or more stones in a row wins
- No restrictions on opening moves

### Renju
- Black (first player) cannot place more than five stones in a row
- Black cannot make double-three or double-four openings

## ELO Rating

Starting ELO: 1500

| Rank | ELO Range | Title |
|------|-----------|-------|
| Beginner | 0-1199 | Novice |
| Amateur | 1200-1399 | Amateur |
| Intermediate | 1400-1599 | Practitioner |
| Advanced | 1600-1799 | Expert |
| Master | 1800-1999 | Master |
| Grandmaster | 2000+ | Grandmaster |

## Project Structure

### Server (`src/`)

```
src/
├── main.rs              # Application entry, WebSocket handler
├── messages.rs           # Message serialization/deserialization
├── crypto/
│   └── mod.rs           # Ed25519 signature verification
├── db/
│   └── mod.rs           # SQLite player database
├── elo/
│   └── mod.rs           # ELO calculation
├── game/
│   ├── mod.rs           # Board, rules, win detection
│   └── tests.rs         # Game logic tests
├── geo/
│   └── mod.rs           # IP to country lookup
├── match/
│   ├── matchmaking.rs   # Queue management
│   └── pairer.rs        # Player matching
├── metrics/
│   └── mod.rs           # Telemetry
├── redis/
│   └── mod.rs           # Game state caching
├── room/
│   ├── manager.rs        # Room registry
│   └── service.rs       # Game logic
└── state.rs             # Global server state
```

### Client (`kotlin-rainstorm-client/`)

```
kotlin-rainstorm-client/
├── app/src/main/java/com/gomoku/client/
│   ├── data/
│   │   ├── dto/         # Data transfer objects
│   │   ├── repository/  # Data layer
│   │   └── websocket/   # WebSocket client
│   ├── domain/
│   │   ├── model/       # Domain models
│   │   └── usecase/     # Business logic
│   └── presentation/
│       ├── viewmodel/   # ViewModels
│       └── ui/          # Compose screens
└── gradle/              # Build configuration
```

## Configuration

Environment variables:

| Variable | Default | Description |
|----------|---------|-------------|
| `REDIS_URL` | redis://localhost | Redis connection |
| `DATABASE_URL` | data.db | SQLite database |
| `PORT` | 8080 | Server port |
| `LOG_LEVEL` | info | Logging verbosity |

## Testing

```bash
# Server tests
cargo test -p rainstorm

# Game logic tests
cargo test -p rainstorm --lib game

# Integration tests
cargo test -p rainstorm --test integration
```

## Documentation

- [Protocol Schema](./shared-schema/game-protocol.json)

## License

- Server & Bot: GPL-3.0
- AI Library: Apache 2.0
- Android Client: Apache 2.0

## Credits

- **Rapfi**: Neural network Gomoku AI (GPL-3.0)
- **Actix**: Actor framework for Rust
- **Jetpack Compose**: Modern Android UI toolkit
