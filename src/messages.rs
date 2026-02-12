//! WebSocket message definitions
//!
//! This module defines all client and server messages for the
//! WebSocket protocol used between players and the game server.
//! Messages are serialized with JSON and include tags for discrimination.

use serde::{Deserialize, Serialize};

/// Messages sent from client to server
///
/// These messages are received by the WebSocket server from connected clients
/// and processed by the appropriate handlers.
#[derive(Serialize, Deserialize, Debug, Clone)]
#[serde(tag = "type")]
pub enum ClientMessage {
    /// Initial handshake with public key authentication
    #[serde(rename = "handshake")]
    Handshake {
        /// Player's public key for authentication
        public_key: String,
        /// Client timestamp for replay protection
        timestamp: i64,
    },
    /// Create a new game room
    #[serde(rename = "create_room")]
    CreateRoom {
        /// Game variant ("freestyle" or "renju")
        variant: String,
    },
    /// Join an existing room
    #[serde(rename = "join_room")]
    JoinRoom {
        /// Room ID to join
        room_id: String,
    },
    /// Enter matchmaking queue
    #[serde(rename = "quick_match")]
    QuickMatch {
        /// Game variant to match ("freestyle" or "renju")
        variant: String,
    },
    /// Cancel matchmaking request
    #[serde(rename = "cancel_match")]
    CancelMatch,
    /// Make a move on the board (simplified protocol)
    #[serde(rename = "make_move")]
    MakeMove {
        /// Room ID containing the game
        room_id: String,
        /// X coordinate (0-14)
        x: u8,
        /// Y coordinate (0-14)
        y: u8,
    },
    /// Resign from the current game
    #[serde(rename = "resign")]
    Resign {
        /// Room ID of the game to resign from
        room_id: String,
    },
    /// Keep-alive ping with timestamp
    #[serde(rename = "ping")]
    Ping {
        /// Client timestamp
        timestamp: i64,
    },
    /// Request player statistics
    #[serde(rename = "get_stats")]
    GetStats {
        /// Player ID to query (None for self)
        player_id: Option<String>,
    },
    /// Request leaderboard
    #[serde(rename = "get_leaderboard")]
    GetLeaderboard {
        /// Maximum number of entries to return
        limit: Option<i32>,
    },
    /// Request game history
    #[serde(rename = "get_game_history")]
    GetGameHistory {
        /// Player ID to query (None for self)
        player_id: Option<String>,
        /// Maximum number of games to return
        limit: Option<i32>,
    },
    /// Watch an ongoing game as spectator
    #[serde(rename = "watch_room")]
    WatchRoom {
        /// Room ID to watch
        room_id: String,
    },
    /// Query whose turn it is
    #[serde(rename = "get_turn")]
    GetTurn {
        /// Room ID to query
        room_id: String,
    },
    /// Request ad bonus for previous game
    #[serde(rename = "request_ad_bonus")]
    RequestAdBonus,
    /// Resume game after reconnect - get current game state
    #[serde(rename = "resume_game")]
    ResumeGame,
    /// List pending games that the player can reconnect to
    #[serde(rename = "list_pending_games")]
    ListPendingGames,
    /// Reconnect to a specific game by game ID
    #[serde(rename = "reconnect")]
    Reconnect {
        /// Game ID to reconnect to
        game_id: String,
    },
    /// Enable nickname feature (called after watching ad)
    #[serde(rename = "enable_nickname")]
    EnableNickname,
    /// Set a custom nickname (requires nickname_enabled = true)
    #[serde(rename = "set_nickname")]
    SetNickname {
        /// The nickname to set (max 50 characters)
        nickname: String,
        /// Signature proving the player owns this nickname
        signature: String,
    },
}

/// Messages sent from server to client
#[derive(Serialize, Deserialize, Debug, Clone)]
#[serde(tag = "type")]
pub enum ServerMessage {
    /// Successful handshake response
    #[serde(rename = "handshake_ok")]
    HandshakeOk {
        /// Server's ephemeral public key
        server_public_key: String,
        /// Player's assigned ID
        your_id: String,
        /// Player's current ELO
        your_elo: i32,
        /// Player's nickname (None if not set)
        your_nickname: Option<String>,
    },
    /// Error response
    #[serde(rename = "error")]
    Error {
        /// Error code
        code: i32,
        /// Error message
        message: String,
        /// Optional hint for client
        hint: Option<String>,
    },
    /// Room created successfully
    #[serde(rename = "room_created")]
    RoomCreated {
        /// New room ID
        room_id: String,
    },
    /// Successfully joined a room
    #[serde(rename = "room_joined")]
    RoomJoined {
        /// Room ID
        room_id: String,
        /// Opponent's player ID
        opponent_id: String,
        /// Opponent's ELO rating
        opponent_elo: i32,
        /// Opponent's country code
        opponent_country: String,
        /// Your color ("black" or "white")
        color: String,
    },
    /// Match found, game starting
    #[serde(rename = "match_found")]
    MatchFound {
        /// Room ID
        room_id: String,
        /// Black player ID
        player_black: String,
        /// Black player's ELO
        player_black_elo: i32,
        /// Black player's country
        player_black_country: Option<String>,
        /// Black player's rank name
        player_black_rank_name: String,
        /// White player ID
        player_white: String,
        /// White player's ELO
        player_white_elo: i32,
        /// White player's country
        player_white_country: Option<String>,
        /// White player's rank name
        player_white_rank_name: String,
        /// Game ruleset
        rules: String,
        /// Your color ("black" or "white")
        your_color: String,
    },
    /// Matchmaking queue status update
    #[serde(rename = "matchmaking_update")]
    MatchmakingUpdate {
        /// Status message
        status: String,
        /// Current queue size
        queue_size: usize,
        /// Estimated wait time in seconds
        estimated_wait: Option<u64>,
    },
    /// ========== NEW SIMPLIFIED PROTOCOL ==========

    /// Game starting - sent to both players when match begins
    #[serde(rename = "game_start")]
    GameStart {
        /// Room ID
        room_id: String,
        /// Board state (225 bytes, 0=empty, 1=black, 2=white)
        board: Vec<u8>,
        /// Your color ("black" or "white")
        your_color: String,
        /// Opponent's player ID
        opponent_id: String,
        /// Opponent's ELO rating
        opponent_elo: i32,
        /// Opponent's country code (ISO 3166-1 alpha-2)
        opponent_country: Option<String>,
        /// Opponent's nickname (if set)
        opponent_nickname: Option<String>,
        /// Opponent's rank name
        opponent_rank_name: String,
        /// Opponent's color
        opponent_color: String,
        /// Who moves first ("black" or "white")
        next_turn: String,
        /// Current move number (count of non-zero pieces on board)
        move_number: u32,
        /// Move numbers for each cell (0 if empty, 1-N for move order)
        move_numbers: Vec<u16>,
    },

    /// It's your turn to make a move
    #[serde(rename = "your_turn")]
    YourTurn {
        /// Room ID
        room_id: String,
        /// Current move number
        move_number: u32,
        /// Your color
        your_color: String,
        /// Current board state
        board: Vec<u8>,
        /// Time limit for this move in seconds (from server config)
        time_limit: u32,
        /// Remaining time in seconds (accounting for any server-side elapsed time)
        remaining_time: f32,
    },

    /// Opponent made a move
    #[serde(rename = "opponent_moved")]
    OpponentMoved {
        /// Room ID
        room_id: String,
        /// Move number
        move_number: u32,
        /// Opponent's move coordinates
        x: u8,
        y: u8,
        /// Updated board state
        board: Vec<u8>,
        /// Who moves next ("black" or "white")
        next_turn: String,
        /// Winner if game ended
        winner: Option<String>,
        /// How long the opponent took for this move (in seconds)
        move_time: f32,
    },

    /// Game ended
    #[serde(rename = "game_over")]
    GameOver {
        /// Room ID
        room_id: String,
        /// Winner: "black", "white", or "draw"
        winner: String,
        /// Reason: "five_in_a_row", "resignation", "timeout", "draw"
        reason: String,
        /// Final board state
        final_board: Vec<u8>,
        /// Winning line (start and end points) - None for draw
        winning_line: Option<(u8, u8, u8, u8)>,
        /// Whether ad bonus is available for this game
        ad_bonus_available: bool,
        /// Player's ELO before the game
        elo_before: i32,
        /// Base ELO change from game (without ad bonus)
        base_change: i32,
        /// Bonus ELO from watching ad (0 if not watched yet)
        bonus: i32,
        /// Final ELO after game and bonus
        elo_after: i32,
    },

    /// ========== END NEW PROTOCOL ==========

    /// Move accepted (deprecated, use opponent_moved instead)
    #[serde(rename = "move_ok")]
    MoveOk {
        /// Room ID
        room_id: String,
        /// Move sequence number
        move_number: u32,
    },
    /// Current game state (deprecated, use new protocol instead)
    #[serde(rename = "game_state")]
    GameState {
        /// Room ID
        room_id: String,
        /// Board state (225 bytes, 0=empty, 1=black, 2=white)
        board: Vec<u8>,
        /// Next player to move (1=black, 2=white)
        next_player: u8,
        /// Last move coordinates or None
        last_move: Option<(u8, u8)>,
        /// Total move count
        move_number: u32,
        /// Black player ID
        player_black: String,
        /// White player ID
        player_white: String,
        /// Black player's ELO
        black_elo: i32,
        /// White player's ELO
        white_elo: i32,
        /// Whether game is over
        game_over: bool,
        /// Winner player ID or None
        winner: Option<String>,
    },
    /// Ping response
    #[serde(rename = "pong")]
    Pong {
        /// Timestamp from client's ping
        timestamp: i64,
    },
    /// Player statistics response
    #[serde(rename = "stats_response")]
    StatsResponse {
        /// Player ID
        player_id: String,
        /// Current ELO
        elo: i32,
        /// Total wins
        wins: i32,
        /// Total losses
        losses: i32,
        /// Total draws
        draws: i32,
        /// Current streak
        streak: i32,
        /// Maximum streak achieved
        max_streak: i32,
        /// Rank name
        rank_name: String,
        /// Country code
        country: Option<String>,
    },
    /// Leaderboard response
    #[serde(rename = "leaderboard_response")]
    LeaderboardResponse {
        /// List of top players
        players: Vec<LeaderboardEntry>,
    },
    /// Game history response
    #[serde(rename = "game_history_response")]
    GameHistoryResponse {
        /// List of games
        games: Vec<GameHistoryEntry>,
    },
    /// Spectator joined notification
    #[serde(rename = "spectator_joined")]
    SpectatorJoined {
        /// Room ID
        room_id: String,
        /// Spectator's player ID
        spectator_id: String,
        /// Total spectator count
        spectator_count: usize,
    },
    /// Game state for spectator (full game info when joining)
    #[serde(rename = "spectator_game_start")]
    SpectatorGameStart {
        /// Room ID
        room_id: String,
        /// Board state
        board: Vec<u8>,
        /// Black player ID
        player_black: String,
        /// White player ID
        player_white: String,
        /// Black player ELO
        elo_black: i32,
        /// White player ELO
        elo_white: i32,
        /// Next player to move ("black" or "white")
        next_turn: String,
        /// Current move number
        move_number: u32,
        /// Whether game is over
        game_over: bool,
        /// Winner if game over
        winner: Option<String>,
    },
    /// Game over notification for spectators
    #[serde(rename = "spectator_game_over")]
    SpectatorGameOver {
        /// Room ID
        room_id: String,
        /// Winner ("black", "white", or empty for draw)
        winner: String,
        /// Reason for game end
        reason: String,
        /// Final board state
        final_board: Vec<u8>,
        /// Winning line (start and end points) - None for draw
        winning_line: Option<(u8, u8, u8, u8)>,
        /// Black player final ELO
        new_elo_black: i32,
        /// White player final ELO
        new_elo_white: i32,
    },
    /// Turn information response
    #[serde(rename = "turn_info")]
    TurnInfo {
        /// Room ID
        room_id: String,
        /// Next player ID
        next_player: String,
        /// Whether current player can move
        can_move: bool,
    },
    /// Ad bonus applied confirmation
    #[serde(rename = "ad_bonus_applied")]
    AdBonusApplied {
        /// Game ID bonus was applied to
        game_id: String,
        /// ELO multiplier applied
        multiplier: f64,
        /// Base ELO change from game (without ad bonus)
        base_change: i32,
        /// Bonus ELO change (additional, not total)
        /// Win: base_change * 2, Loss: base_change / 2 (abs value)
        bonus: i32,
        /// ELO before this game (original ELO before game)
        elo_before: i32,
        /// Final ELO after bonus applied
        elo_after: i32,
        /// Game outcome ("win", "loss", "draw")
        outcome: String,
    },
    /// Response containing list of pending games for reconnection
    #[serde(rename = "list_pending_games_response")]
    ListPendingGamesResponse {
        /// List of pending games
        games: Vec<PendingGameInfo>,
    },
    /// Response to reconnect request
    #[serde(rename = "reconnect_response")]
    ReconnectResponse {
        /// Game ID
        game_id: String,
        /// Current game state (None if game not found or already ended)
        game_state: Option<Box<ServerMessage>>,
    },
    /// Response to enable nickname request
    #[serde(rename = "nickname_enabled")]
    NicknameEnabled {
        /// Whether the operation was successful
        success: bool,
        /// Message describing the result
        message: String,
    },
    /// Response to set nickname request
    #[serde(rename = "nickname_set")]
    NicknameSet {
        /// Whether the operation was successful
        success: bool,
        /// The nickname that was set (None if failed)
        nickname: Option<String>,
        /// Message describing the result
        message: String,
    },
}

/// Entry in the leaderboard response
#[derive(Serialize, Deserialize, Debug, Clone)]
pub struct LeaderboardEntry {
    /// Player's rank (1-based)
    pub rank: u32,
    /// Player ID
    pub player_id: String,
    /// Current ELO
    pub elo: i32,
    /// Total wins
    pub wins: i32,
    /// Total losses
    pub losses: i32,
    /// Total draws
    pub draws: i32,
    /// Country code
    pub country: Option<String>,
}

/// Entry in the game history response
#[derive(Serialize, Deserialize, Debug, Clone)]
pub struct GameHistoryEntry {
    /// Unique game identifier
    pub game_id: String,
    /// Opponent's player ID
    pub opponent_id: String,
    /// Opponent's ELO rating at game time
    pub opponent_elo: i32,
    /// Game result ("win", "loss", "draw")
    pub result: String,
    /// ELO change from this game
    pub elo_change: i32,
    /// Game ruleset used
    pub rules: String,
    /// Number of moves in the game
    pub move_count: i32,
    /// When the game was played
    pub created_at: String,
}

/// Information about a pending game for reconnection
#[derive(Serialize, Deserialize, Debug, Clone)]
pub struct PendingGameInfo {
    /// Game ID
    pub game_id: String,
    /// Board state (225 bytes, 0=empty, 1=black, 2=white)
    pub board: Vec<u8>,
    /// Your color ("black" or "white")
    pub your_color: String,
    /// Opponent's player ID
    pub opponent_id: String,
    /// Opponent's ELO rating
    pub opponent_elo: i32,
    /// Opponent's country code
    pub opponent_country: Option<String>,
    /// Opponent's nickname
    pub opponent_nickname: Option<String>,
    /// Opponent's rank name
    pub opponent_rank_name: String,
    /// Who moves next ("black" or "white")
    pub next_turn: String,
    /// Current move number
    pub move_number: u32,
    /// Remaining seconds before timeout (None if not applicable)
    pub remaining_seconds: Option<i32>,
}
