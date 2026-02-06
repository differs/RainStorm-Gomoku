# Gomoku Android Client

A commercial-grade Android client for the Gomoku game server, built with Kotlin and Jetpack Compose.

## Architecture

The app follows Clean Architecture principles with three main layers:

### Domain Layer (`domain/`)
- **Models**: Core business objects (`Player`, `GameRoom`, `Board`, `Stone`, etc.)
- **Use Cases**: Business logic encapsulated in single-responsibility classes

### Data Layer (`data/`)
- **DTOs**: Data Transfer Objects for WebSocket message serialization
- **Repository**: Manages game state and WebSocket communication
- **WebSocket Client**: Real-time communication with the server

### Presentation Layer (`presentation/`)
- **ViewModels**: UI state management with Kotlin Flow
- **Screens**: Jetpack Compose UI screens
- **Components**: Reusable UI components (GameBoard, TurnIndicator, etc.)
- **Theme**: Material3 theming with light/dark support

## Features

- **Real-time Gameplay**: WebSocket-based communication with the server
- **Matchmaking**: Queue system with variant selection (Freestyle/Renju)
- **Game Board**: 15x15 board with stone placement and win detection
- **Player Stats**: ELO rating, win/loss records, rank progression
- **Profile Management**: View player statistics and achievements
- **Reconnection Handling**: Automatic state recovery on disconnect

## Tech Stack

- **Language**: Kotlin 1.9.21
- **UI Framework**: Jetpack Compose with Material3
- **Architecture**: Clean Architecture with MVVM
- **DI**: Hilt
- **Networking**: OkHttp WebSocket
- **Async**: Kotlin Coroutines & Flow
- **Serialization**: Kotlinx Serialization

## Project Structure

```
app/src/main/java/com/gomoku/client/
├── GomokuApplication.kt          # Hilt Application
├── data/
│   ├── dto/
│   │   ├── ClientMessages.kt     # Client-to-server messages
│   │   └── ServerMessages.kt     # Server-to-client messages
│   ├── repository/
│   │   └── GameRepository.kt     # Game state management
│   └── websocket/
│       └── GomokuWebSocketClient.kt
├── di/
│   └── AppModule.kt              # Dependency injection
├── domain/
│   ├── model/
│   │   └── DomainModels.kt       # Core business models
│   └── usecase/
│       └── GameUseCases.kt       # Business logic
├── presentation/
│   ├── navigation/
│   │   ├── NavGraph.kt           # Navigation setup
│   │   └── Screen.kt             # Screen routes
│   ├── ui/
│   │   ├── MainActivity.kt       # Entry point
│   │   ├── components/
│   │   │   └── GameBoard.kt      # Board rendering
│   │   ├── screens/
│   │   │   ├── home/
│   │   │   ├── game/
│   │   │   ├── matchmaking/
│   │   │   └── profile/
│   │   └── theme/
│   │       ├── Color.kt
│   │       ├── Theme.kt
│   │       └── Typography.kt
│   └── viewmodel/
│       └── GameViewModel.kt      # Game state management
└── util/
    └── Logger.kt                 # Logging utility
```

## Setup

1. Install Android Studio (Arctic Fox or newer)
2. Clone the repository
3. Open the `gomoku-client` directory in Android Studio
4. Sync Gradle files
5. Run on an emulator or device

## Build Configuration

- **Min SDK**: 26 (Android 8.0)
- **Target SDK**: 34 (Android 14)
- **Compile SDK**: 34
- **Gradle**: 8.4
- **AGP**: 8.2.0

## WebSocket Protocol

### Connection Flow
1. Connect to `ws://host:port`
2. Send `handshake` message
3. Receive `handshake_response`
4. Optionally register key with `register_key`
5. Request match with `match_request`
6. Play game with `move` messages
7. Handle game events

### Key Messages

**Client → Server:**
```kotlin
ClientMessage.Handshake(publicKey)
ClientMessage.MatchRequest(variant = "freestyle")
ClientMessage.Move(gameId, point(x, y))
ClientMessage.Resign
```

**Server → Client:**
```kotlin
ServerMessage.MatchFound(...)
ServerMessage.GameState(...)
ServerMessage.MoveConfirmed(...)
ServerMessage.GameOver(...)
```

## Testing

Run unit tests:
```bash
./gradlew test
```

Run lint:
```bash
./gradlew lint
```

## License

MIT License
