# Rainstorm Gomoku Game Architecture Overview

## 1. Game State Management

### Architecture Overview
The game uses a **distributed, asynchronous actor-based architecture** built with Rust and Actix-web for the server.

#### Core Components:
- **RoomService**: Manages individual game room state and logic
- **MatchmakingService**: Handles player queue matching
- **AppState**: Global application state with player registry
- **RoomRegistry**: DashMap-based concurrent game room storage

### Game State Structure (RoomState)

```rust
pub struct RoomState {
    pub id: String,
    pub board: Vec<u8>,           // 225 bytes (15x15): 0=empty, 1=black, 2=white
    pub move_numbers: Vec<u8>,     // Track move sequence per cell
    pub next_player: u8,           // Current player: 1=black, 2=white
    pub move_number: u32,          // Total move count
    pub last_move: Option<(u8, u8)>, // Last move coordinates
    pub black_player: Option<String>,
    pub white_player: Option<String>,
    pub black_elo: i32,
    pub white_elo: i32,
    pub game_over: bool,
    pub winner: Option<String>,
}
```

### Player State (PlayerHotData)

Players are tracked in a sharded concurrent map for efficient access:
```rust
pub struct PlayerHotData {
    pub id: String,
    pub elo: i32,
    pub public_key: String,
    pub country: Option<String>,
    pub current_room: Option<String>,      // Room player is in
    pub spectator_room: Option<String>,    // Room player is watching
    pub ws_tx: WsSessionTx,                // WebSocket channel for sending messages
}
```

#### Sharding Strategy:
- **32 shards** in the player registry using FxHash for distribution
- Reduces lock contention in concurrent access patterns
- Hash function: `(hash as usize) & (SHARD_COUNT - 1)`

---

## 2. Turn Logic & Move Handling

### Turn Management Flow

1. **Game Start**: Black always moves first (next_player = 1)
2. **Move Processing**:
   - Validate it's the correct player's turn
   - Check if coordinates are valid (0-14)
   - Check if position is empty
   - Update board state
   - Toggle next_player (1 ↔ 2)
   - Check for winner
   - Check for draw (all 225 cells filled)

3. **Turn Notification**:
   - After a valid move, send "your_turn" to the next player
   - Next player can now make their move

### Move Validation (on Server)

```rust
async fn handle_make_move(&self, player_id: String, x: u8, y: u8) {
    // 1. Check game is not over
    if state.game_over {
        return Error("Game is already over");
    }
    
    // 2. Check it's the current player's turn
    if expected_player != Some(player_id) {
        return Error("Not your turn");
    }
    
    // 3. Check coordinates
    if x >= 15 || y >= 15 {
        return Error("Invalid coordinates");
    }
    
    // 4. Check cell is empty
    if board[idx] != 0 {
        return Error("Position is occupied");
    }
    
    // 5. Apply move
    state.board[idx] = state.next_player;
    state.move_number += 1;
    state.last_move = Some((x, y));
    state.next_player = if state.next_player == 1 { 2 } else { 1 };
    
    // 6. Check for win condition
    if winner = check_winner() {
        handle_game_over(winner, "five_in_a_row");
    }
    
    // 7. Notify next player
    notify_your_turn(next_player);
}
```

### Win Detection

Checks from the last move position in 4 directions:
- Horizontal: (1, 0)
- Vertical: (0, 1)
- Diagonal: (1, 1)
- Anti-diagonal: (1, -1)

Counts consecutive stones in both directions. Win occurs at **5 or more consecutive stones**.

### Game Rules

#### Freestyle Rules:
- Overlines (6+ stones) count as a win
- No forbidden moves
- Default board size: 15x15

#### Renju Rules:
- Overlines (6+) do NOT count as a win
- Black player has forbidden moves:
  - **Double-three**: Two separate open threes on the board
  - **Double-four**: Two separate groups of exactly 4 stones
  - **Overline creation**: Creating 6+ in a row
- White has no move restrictions

---

## 3. Network Message Protocol

### Client → Server Messages (ClientMessage)

#### Connection & Authentication
- **handshake**: Initial connection with public key
  ```json
  {"type": "handshake", "public_key": "...", "timestamp": 1234567890}
  ```

#### Room Management
- **create_room**: Create a new private room
  ```json
  {"type": "create_room", "variant": "freestyle"}
  ```
- **join_room**: Join an existing room
  ```json
  {"type": "join_room", "room_id": "room123"}
  ```
- **quick_match**: Enter matchmaking queue
  ```json
  {"type": "quick_match", "variant": "freestyle"}
  ```
- **cancel_match**: Exit matchmaking queue
  ```json
  {"type": "cancel_match"}
  ```

#### Game Actions
- **make_move**: Submit a move
  ```json
  {"type": "make_move", "room_id": "room123", "x": 7, "y": 7}
  ```
- **resign**: Give up the game
  ```json
  {"type": "resign", "room_id": "room123"}
  ```

#### Game State Queries
- **get_turn**: Check whose turn it is
  ```json
  {"type": "get_turn", "room_id": "room123"}
  ```
- **resume_game**: Reconnect to ongoing game
  ```json
  {"type": "resume_game"}
  ```

#### Information Requests
- **get_stats**: Get player statistics
- **get_leaderboard**: Get top players
- **get_game_history**: Get player's game history
- **watch_room**: Start spectating a room

#### Keep-Alive
- **ping**: Client heartbeat
  ```json
  {"type": "ping", "timestamp": 1234567890}
  ```

### Server → Client Messages (ServerMessage)

#### Authentication Response
- **handshake_ok**:
  ```json
  {"type": "handshake_ok", "server_public_key": "...", "your_id": "player123", "your_elo": 1600}
  ```

#### Game State Messages (NEW PROTOCOL)
- **game_start**: Sent when both players are ready
  ```json
  {
    "type": "game_start",
    "room_id": "room123",
    "board": [0,0,...,0],      // 225 bytes
    "your_color": "black",
    "opponent_id": "opponent456",
    "opponent_color": "white",
    "next_turn": "black"
  }
  ```

- **your_turn**: Notification that it's your turn
  ```json
  {
    "type": "your_turn",
    "room_id": "room123",
    "move_number": 5,
    "your_color": "black",
    "board": [0,0,...,0]
  }
  ```

- **opponent_moved**: Opponent made a move
  ```json
  {
    "type": "opponent_moved",
    "room_id": "room123",
    "move_number": 5,
    "x": 7,
    "y": 7,
    "board": [0,0,...,0],
    "next_turn": "white",
    "winner": null
  }
  ```

- **game_over**: Game ended
  ```json
  {
    "type": "game_over",
    "room_id": "room123",
    "winner": "black",              // or "white" or "draw"
    "reason": "five_in_a_row",      // "resignation", "timeout", "draw"
    "final_board": [0,0,...,0],
    "ad_bonus_available": true,
    "new_elo_black": 1650,
    "new_elo_white": 1550
  }
  ```

#### Turn Information
- **turn_info**:
  ```json
  {
    "type": "turn_info",
    "room_id": "room123",
    "next_player": "black",
    "can_move": true
  }
  ```

#### Matchmaking
- **match_found**: Players matched for a game
  ```json
  {
    "type": "match_found",
    "room_id": "room123",
    "player_black": "player123",
    "player_black_elo": 1600,
    "player_black_country": "US",
    "player_black_rank_name": "Expert",
    "player_white": "opponent456",
    "player_white_elo": 1550,
    "player_white_country": "CN",
    "player_white_rank_name": "Master",
    "rules": "freestyle",
    "your_color": "black"
  }
  ```

#### Error Response
- **error**:
  ```json
  {
    "type": "error",
    "code": 403,
    "message": "Not your turn",
    "hint": "Wait for your opponent"
  }
  ```

#### Spectator Messages
- **spectator_game_start**: Game state when spectator joins
- **spectator_game_over**: Game ended (for spectators)
- **spectator_joined**: New spectator notification

#### Other Responses
- **pong**: Heartbeat response
- **stats_response**: Player statistics
- **leaderboard_response**: Top players list
- **game_history_response**: Game history
- **ad_bonus_applied**: Ad reward confirmation

---

## 4. Time Constraints & Timers

### Configuration-Based Timing

All time limits are configured in `config.yaml` under the `game` section:

```yaml
game:
  disconnect_timeout_seconds: 120    # Time before disconnected player forfeits
  move_timeout_seconds: 60           # Time allowed per move
  forfeit_elo_penalty_multiplier: 1.5
  game_state_ttl_seconds: 120        # How long to cache game state in Redis
  ad_bonus_winner_multiplier: 2.0
  ad_bonus_loser_multiplier: 0.5
```

#### Configuration Defaults:
- **Move Timeout**: 60 seconds per move
- **Disconnect Timeout**: 120 seconds before forfeit
- **Game State TTL**: 120 seconds (Redis cache)
- **Room Idle Timeout**: 300 seconds (config.room.idle_timeout_seconds)
- **Room Cleanup Delay**: 30 seconds after game ends

### Current Timer Implementation Status

⚠️ **NOTE**: The timeout/timer functionality is **configured but not actively enforced** in the current codebase.

The configuration exists, but there are no active timer tasks that:
- Monitor move timeout and auto-resign player
- Monitor disconnection timeout and declare loss
- Auto-cleanup idle rooms after timeout

### Game Duration Tracking

The system tracks game duration for metrics:
```rust
pub async fn record_game_completed(&self, duration: f64, moves: u32) {
    // Records game duration in seconds and move count for analytics
}
```

Games are timed from start to finish, and average game duration is exposed via the `/metrics` endpoint.

---

## 5. Client-Server Interaction Flow

### Typical Game Flow

```
1. CLIENT: Connect to WebSocket
   ↓
2. CLIENT → SERVER: handshake (with public key)
3. SERVER → CLIENT: handshake_ok (with server key)
   ↓
4. CLIENT → SERVER: quick_match OR join_room
5. SERVER: Creates/finds room, queues player
   ↓
6. SERVER: When 2 players ready: send game_start to both
7. SERVER → CLIENT: game_start (full board state, whose turn)
   ↓
8. SERVER → CLIENT(BLACK): your_turn (black player is first)
   ↓
9. CLIENT(BLACK) → SERVER: make_move (x, y)
10. SERVER: Validates move, updates board
11. SERVER → CLIENT(WHITE): opponent_moved (with new board state)
12. SERVER → CLIENT(WHITE): your_turn
    ↓
13. CLIENT(WHITE) → SERVER: make_move (x, y)
... (repeat steps 10-13 until game ends)
    ↓
N. SERVER: Detects win/draw
N+1. SERVER → BOTH: game_over (winner, reason, final_board, ELO changes)
N+2. SERVER: Updates database with game result
N+3. SERVER: Updates player stats and ELO ratings
```

### WebSocket Message Ordering

Messages are sent sequentially with no guarantee of ordering (due to async nature), but the game state ensures:
- **Move sequence is enforced**: Only the correct player can move
- **Board state is authoritative**: Server maintains source of truth
- **Clients are stateless**: All validation happens server-side

---

## 6. ELO Rating System

### ELO Calculation

Uses a standard Elo rating system with:
- Base K-factor varies by player rating level
- Winner and loser ratings are both adjusted
- Draws award half points to both players

#### Ad Bonus Multiplier
After a game, players can claim an "ad bonus" (watch ad) to multiply their ELO change:
- **Winner**: 2.0x multiplier (default)
- **Loser**: 0.5x multiplier (default)
- **Draw**: 1.0x (no bonus)

### ELO Update Flow

1. Game ends
2. Calculate ELO change using standard formula
3. Store game outcome in Redis (with 3-day TTL)
4. Store game outcome in PostgreSQL
5. When player requests ad bonus: recalculate with multiplier
6. Update player stats in database

---

## 7. Data Persistence

### PostgreSQL Database
- Player statistics (ELO, wins, losses, draws, streaks)
- Game history and results
- Player public keys and metadata

### Redis Cache
- **Game outcomes** (TTL: 259200s = 3 days)
- **Game state** (TTL: 120s)
- **Player last game ID** (for ad bonus tracking)
- Ad bonus claim tracking

### Database Updates

Game results are saved asynchronously:
```rust
async fn save_game_to_database(&self, outcome: &GameOutcome) {
    // Updates:
    // - player_stats for both players
    // - game_records with game details
    // - player ratings
}
```

---

## 8. Room Management

### Room Lifecycle

1. **Creation**: Via `create_room` or implicit via matchmaking
2. **Player Connection**: Players added via `AddPlayer` command
3. **Game Start**: When both players connected, `StartGame` sent
4. **Active Game**: Players make moves via `MakeMove` commands
5. **Game Over**: Winner determined, `handle_game_over` called
6. **Cleanup**: Room kept for `cleanup_delay_seconds` then removed

### Room Commands (Actor Pattern)

The RoomService is an async actor that processes commands:

```rust
pub enum RoomCommand {
    TryAddPlayer { player_id, public_key, elo, tx, respond_to },
    AddPlayer { player_id, public_key, elo, tx },
    AddSpectator { spectator_id, tx },
    RemoveSpectator { spectator_id },
    StartGame,
    GetFullState { player_id, respond_to },
    MakeMove { player_id, x, y },
    Resign { player_id },
    GetState { player_id },
    QueryTurn { player_id, respond_to },
    QueryRoomInfo { respond_to },
    QueryRoomDetail { respond_to },
    Stop,
}
```

Commands are sent via mpsc channels and processed in order.

---

## 9. Spectator Mode

### Spectator Features

- Can join any active room with `watch_room`
- Receive full game state when joining: `spectator_game_start`
- Receive move updates: `opponent_moved`
- Notified when spectator joins/leaves
- Cannot make moves or affect game state

### Spectator Notifications

Spectators receive:
- Full board state when joining
- Player information and ELO
- All moves as they happen
- Game over notification with result

---

## 10. Authentication & Security

### Handshake Process

1. Client sends `handshake` with public key
2. Server generates ephemeral key pair
3. Server responds with `handshake_ok` containing server's public key
4. Client uses server's key for verification (future encryption)

### Current Security Status

- Public key infrastructure in place
- Cryptographic service available: `CryptoService`
- **Actual encryption/signing**: Not fully implemented in current version

---

## 11. Error Handling

### Error Response Format

```json
{
  "type": "error",
  "code": <HTTP-like code>,
  "message": "<human-readable message>",
  "hint": "<optional helpful hint>"
}
```

### Common Error Codes

- **400**: Bad request (invalid move coordinates, invalid position)
- **403**: Forbidden (not your turn, room full, not authorized)
- **404**: Not found (room not found, game not found)
- **409**: Conflict (duplicate action, already claimed bonus)
- **500**: Server error (database error, internal error)

---

## 12. Key Implementation Details

### Async Architecture

- Built with Tokio async runtime
- WebSocket handled with Actix-web
- RoomService runs as independent async task
- Non-blocking I/O throughout

### Message Flow

```
WebSocket Frame
    ↓
parse JSON → ClientMessage
    ↓
handle_client_message() → validates & routes
    ↓
RoomCommand sent to room actor
    ↓
RoomService processes in order (no race conditions)
    ↓
Updates RoomState (behind RwLock)
    ↓
Sends ServerMessage to players/spectators
    ↓
Serialized to JSON
    ↓
WebSocket sent to client
```

### Concurrency Strategy

- **Player registry**: Sharded DashMap (32 shards)
- **Room storage**: DashMap (one entry per room)
- **Room state**: RwLock (readers for queries, writers for moves)
- **Spectators**: RwLock<Vec<...>>
- **WebSocket channels**: mpsc unbounded channels

This design minimizes lock contention while ensuring game state consistency.

---

## 13. Missing/Future Implementations

The following are configured but not yet fully implemented:

1. **Move Timeout Enforcement**: Timer to auto-resign players who don't move
2. **Disconnect Timeout**: Auto-forfeit for disconnected players
3. **Room Auto-Cleanup**: Automatic removal of idle/old rooms
4. **Encryption/Signing**: Full cryptographic message signing
5. **Rate Limiting**: Message rate limiting per connection
6. **Replay Protection**: Timestamp-based replay attack prevention

---

## Summary Table

| Component | Type | Location | Purpose |
|-----------|------|----------|---------|
| RoomService | Actor | room/service.rs | Game state management & move handling |
| AppState | Struct | state.rs | Global app state & player registry |
| GameStart | Message | messages.rs | Game initialization to clients |
| YourTurn | Message | messages.rs | Turn notification |
| OpponentMoved | Message | messages.rs | Move broadcast to other player |
| GameOver | Message | messages.rs | Game result notification |
| move_timeout_seconds | Config | config.rs | Move time limit (60s default) |
| board | Vec<u8> | RoomState | 15x15 board (225 cells) |
| next_player | u8 | RoomState | Current turn (1=black, 2=white) |

---

## Architecture Diagram (Text)

```
┌─────────────────────────────────────────────────────────────┐
│                         Clients (WebSocket)                   │
└──────────────────────┬──────────────────────────────────────┘
                       │ JSON Messages
                       ↓
        ┌──────────────────────────────┐
        │  WebSocket Handler            │
        │  (Main.rs handle_ws_session)  │
        └───────────┬────────────────────┘
                    │
          ┌─────────┴──────────┐
          ↓                    ↓
    ┌──────────────┐    ┌──────────────────┐
    │ ClientMessage│    │  Authenticate   │
    │  Parsing     │    │  Check player_id │
    └──────┬───────┘    └────────┬─────────┘
           ↓                     ↓
    ┌─────────────────────────────────────┐
    │     handle_client_message()         │
    │     (Routes to appropriate handler) │
    └──────────┬────────────────────────┘
               │
      ┌────────┴─────────┬──────────────┬──────────────┐
      ↓                  ↓              ↓              ↓
  ┌─────────┐      ┌──────────┐   ┌──────────┐   ┌─────────┐
  │QuickMatch│     │JoinRoom  │   │MakeMove  │   │Resign   │
  └────┬────┘      └──────┬───┘   └────┬─────┘   └────┬────┘
       │                  │            │             │
       └──────────────────┼────────────┼─────────────┘
                          ↓
              ┌────────────────────────┐
              │  RoomRegistry/Command  │
              │  (Send command to room)│
              └────────┬───────────────┘
                       ↓
            ┌────────────────────────┐
            │   RoomService (Actor)  │
            │                        │
            │ - RoomState (RwLock)   │
            │ - Player Channels      │
            │ - Spectators           │
            │                        │
            │ Process commands:      │
            │ - AddPlayer            │
            │ - MakeMove             │
            │ - Resign               │
            │ - GameOver             │
            └────────┬───────────────┘
                     │
        ┌────────────┼────────────┐
        ↓            ↓            ↓
   ┌─────────┐  ┌────────┐  ┌──────────┐
   │Validate │  │Update  │  │Check Win │
   │Move     │  │Board   │  │Condition │
   └──────┬──┘  └────┬───┘  └────┬─────┘
          │         │           │
          └─────────┴───────────┘
                    ↓
        ┌────────────────────────────┐
        │ Send ServerMessage to:     │
        │ - Current player (your_turn)│
        │ - Other player (opponent_moved)│
        │ - Spectators               │
        │ - Redis/Database           │
        └─────────┬──────────────────┘
                  ↓
           ┌────────────────┐
           │ JSON serialize │
           │ Send via WebSo │
           └────────────────┘
```
