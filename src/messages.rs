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
    /// ========== NEW UNIFIED GAME STATE PROTOCOL ==========

    /// Unified game state message - replaces game_start, your_turn, opponent_moved
    #[serde(rename = "game_state")]
    GameState {
        /// Room ID
        room_id: String,
        /// Game status: "waiting", "in_progress", "game_over"
        status: String,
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
        /// Who moves next ("black", "white", or null if game over)
        next_turn: Option<String>,
        /// Whether current player can make a move
        can_move: bool,
        /// Current move number (count of non-zero pieces on board)
        move_number: u32,
        /// Move numbers for each cell (0 if empty, 1-N for move order)
        move_numbers: Vec<u32>,
        /// Time limit for moves in seconds
        time_limit: Option<i32>,
        /// Remaining time in seconds
        remaining_time: Option<i32>,
        /// Winner if game ended ("black", "white", "draw", or null)
        winner: Option<String>,
        /// Reason for game end if over: "five_in_a_row", "resignation", "timeout", "draw"
        reason: Option<String>,
        /// Winning line coordinates (all points in the line)
        winning_line: Option<Vec<u8>>,
        /// Whether ad bonus is available
        ad_bonus_available: Option<bool>,
        /// Player's ELO before the game
        elo_before: Option<i32>,
        /// Base ELO change from game (without ad bonus)
        base_change: Option<i32>,
        /// Bonus ELO from watching ad
        bonus: Option<i32>,
        /// Final ELO after game and bonus
        elo_after: Option<i32>,
    },

    /// ========== END UNIFIED PROTOCOL ==========

    /// Move accepted (deprecated, use opponent_moved instead)
    #[serde(rename = "move_ok")]
    MoveOk {
        /// Room ID
        room_id: String,
        /// Move sequence number
        move_number: u32,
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
        /// Nickname
        nickname: Option<String>,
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
        /// Winning line coordinates (all points in the line) - None for draw
        winning_line: Option<Vec<u8>>,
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
    /// Whether opponent has disconnected
    pub opponent_disconnected: bool,
}

#[cfg(test)]
mod tests {
    use super::*;

    // ============================================================================
    // ServerMessage - HandshakeOk Tests
    // ============================================================================

    #[test]
    fn test_handshake_ok_serialization() {
        let msg = ServerMessage::HandshakeOk {
            server_public_key: "server_pk_abc123".to_string(),
            your_id: "player_xyz".to_string(),
            your_elo: 1200,
            your_nickname: Some("深蓝继承者".to_string()),
        };

        let json = serde_json::to_string(&msg).expect("Failed to serialize");
        assert!(json.contains("handshake_ok"));
        assert!(json.contains("player_xyz"));
    }

    #[test]
    fn test_handshake_ok_deserialization() {
        let json = r#"{
            "type": "handshake_ok",
            "server_public_key": "pk_test",
            "your_id": "player123",
            "your_elo": 1000,
            "your_nickname": null
        }"#;

        let msg: ServerMessage = serde_json::from_str(json).expect("Failed to deserialize");
        match msg {
            ServerMessage::HandshakeOk { your_id, your_elo, your_nickname, .. } => {
                assert_eq!(your_id, "player123");
                assert_eq!(your_elo, 1000);
                assert!(your_nickname.is_none());
            },
            _ => panic!("Expected HandshakeOk"),
        }
    }

    // ============================================================================
    // ServerMessage - Error Tests
    // ============================================================================

    #[test]
    fn test_error_message_serialization() {
        let msg = ServerMessage::Error {
            code: 401,
            message: "Not authenticated".to_string(),
            hint: Some("Please login first".to_string()),
        };

        let json = serde_json::to_string(&msg).expect("Failed to serialize");
        assert!(json.contains("error"));
        assert!(json.contains("401"));
    }

    #[test]
    fn test_error_message_without_hint() {
        let msg =
            ServerMessage::Error { code: 404, message: "Room not found".to_string(), hint: None };

        let json = serde_json::to_string(&msg).expect("Failed to serialize");
        let parsed: serde_json::Value = serde_json::from_str(&json).expect("Failed to parse");

        assert!(parsed.get("hint").is_none() || parsed["hint"].is_null());
    }

    // ============================================================================
    // ServerMessage - GameState Tests
    // ============================================================================

    #[test]
    fn test_game_state_serialization() {
        let msg = ServerMessage::GameState {
            room_id: "room-123".to_string(),
            status: "in_progress".to_string(),
            board: vec![0u8; 225],
            your_color: "black".to_string(),
            opponent_id: "opponent_456".to_string(),
            opponent_elo: 1100,
            opponent_country: Some("CN".to_string()),
            opponent_nickname: Some("代码之神".to_string()),
            opponent_rank_name: "Novice".to_string(),
            opponent_color: "white".to_string(),
            next_turn: Some("white".to_string()),
            can_move: false,
            move_number: 1,
            move_numbers: vec![0u32; 225],
            time_limit: Some(30),
            remaining_time: Some(25),
            winner: None,
            reason: None,
            winning_line: None,
            ad_bonus_available: Some(true),
            elo_before: Some(1000),
            base_change: Some(10),
            bonus: Some(5),
            elo_after: Some(1015),
        };

        let json = serde_json::to_string(&msg).expect("Failed to serialize");
        assert!(json.contains("game_state"));
        assert!(json.contains("room-123"));
    }

    #[test]
    fn test_game_state_in_progress() {
        let msg = ServerMessage::GameState {
            room_id: "test-room".to_string(),
            status: "in_progress".to_string(),
            board: vec![0u8; 225],
            your_color: "white".to_string(),
            opponent_id: "black_player".to_string(),
            opponent_elo: 1000,
            opponent_country: None,
            opponent_nickname: None,
            opponent_rank_name: "Novice".to_string(),
            opponent_color: "black".to_string(),
            next_turn: Some("black".to_string()),
            can_move: true,
            move_number: 2,
            move_numbers: vec![1, 2],
            time_limit: Some(30),
            remaining_time: Some(30),
            winner: None,
            reason: None,
            winning_line: None,
            ad_bonus_available: None,
            elo_before: None,
            base_change: None,
            bonus: None,
            elo_after: None,
        };

        // Use pattern matching instead of direct field access
        match &msg {
            ServerMessage::GameState { your_color, can_move, status, .. } => {
                assert_eq!(your_color, "white");
                assert!(*can_move);
                assert_eq!(status, "in_progress");
            },
            _ => panic!("Expected GameState"),
        }
    }

    #[test]
    fn test_game_state_game_over() {
        let msg = ServerMessage::GameState {
            room_id: "test-room".to_string(),
            status: "game_over".to_string(),
            board: vec![0u8; 225],
            your_color: "black".to_string(),
            opponent_id: "white_player".to_string(),
            opponent_elo: 1000,
            opponent_country: None,
            opponent_nickname: None,
            opponent_rank_name: "Novice".to_string(),
            opponent_color: "white".to_string(),
            next_turn: None,
            can_move: false,
            move_number: 5,
            move_numbers: vec![1, 2, 3, 4, 5],
            time_limit: None,
            remaining_time: None,
            winner: Some("black".to_string()),
            reason: Some("five_in_a_row".to_string()),
            winning_line: Some(vec![3, 7, 7, 7, 7, 7]),
            ad_bonus_available: Some(true),
            elo_before: Some(1000),
            base_change: Some(15),
            bonus: Some(10),
            elo_after: Some(1025),
        };

        match &msg {
            ServerMessage::GameState { status, winner, can_move, .. } => {
                assert_eq!(status, "game_over");
                assert_eq!(winner, &Some("black".to_string()));
                assert!(!can_move);
            },
            _ => panic!("Expected GameState"),
        }
    }

    #[test]
    fn test_game_state_draw() {
        let msg = ServerMessage::GameState {
            room_id: "draw-room".to_string(),
            status: "game_over".to_string(),
            board: vec![0u8; 225],
            your_color: "black".to_string(),
            opponent_id: "white_player".to_string(),
            opponent_elo: 1000,
            opponent_country: None,
            opponent_nickname: None,
            opponent_rank_name: "Novice".to_string(),
            opponent_color: "white".to_string(),
            next_turn: None,
            can_move: false,
            move_number: 225,
            move_numbers: vec![0u32; 225],
            time_limit: None,
            remaining_time: None,
            winner: None,
            reason: Some("draw".to_string()),
            winning_line: None,
            ad_bonus_available: Some(false),
            elo_before: Some(1000),
            base_change: Some(0),
            bonus: Some(0),
            elo_after: Some(1000),
        };

        match &msg {
            ServerMessage::GameState { winner, reason, .. } => {
                assert!(winner.is_none());
                assert_eq!(reason, &Some("draw".to_string()));
            },
            _ => panic!("Expected GameState"),
        }
    }

    // ============================================================================
    // ServerMessage - MatchFound Tests
    // ============================================================================

    #[test]
    fn test_match_found_serialization() {
        let msg = ServerMessage::MatchFound {
            room_id: "match-123".to_string(),
            player_black: "black_player".to_string(),
            player_black_elo: 1000,
            player_black_country: Some("CN".to_string()),
            player_black_rank_name: "Novice".to_string(),
            player_white: "white_player".to_string(),
            player_white_elo: 1100,
            player_white_country: Some("US".to_string()),
            player_white_rank_name: "Intermediate".to_string(),
            rules: "freestyle".to_string(),
            your_color: "black".to_string(),
        };

        let json = serde_json::to_string(&msg).expect("Failed to serialize");
        assert!(json.contains("match_found"));
    }

    // ============================================================================
    // ClientMessage Tests
    // ============================================================================

    #[test]
    fn test_client_message_make_move() {
        let json = r#"{
            "type": "make_move",
            "room_id": "room-123",
            "x": 7,
            "y": 7
        }"#;

        let msg: ClientMessage = serde_json::from_str(json).expect("Failed to deserialize");
        match msg {
            ClientMessage::MakeMove { room_id, x, y } => {
                assert_eq!(room_id, "room-123");
                assert_eq!(x, 7);
                assert_eq!(y, 7);
            },
            _ => panic!("Expected MakeMove"),
        }
    }

    #[test]
    fn test_client_message_resign() {
        let json = r#"{
            "type": "resign",
            "room_id": "room-456"
        }"#;

        let msg: ClientMessage = serde_json::from_str(json).expect("Failed to deserialize");
        match msg {
            ClientMessage::Resign { room_id } => {
                assert_eq!(room_id, "room-456");
            },
            _ => panic!("Expected Resign"),
        }
    }

    #[test]
    fn test_client_message_quick_match() {
        let json = r#"{
            "type": "quick_match",
            "variant": "freestyle"
        }"#;

        let msg: ClientMessage = serde_json::from_str(json).expect("Failed to deserialize");
        match msg {
            ClientMessage::QuickMatch { variant } => {
                assert_eq!(variant, "freestyle");
            },
            _ => panic!("Expected QuickMatch"),
        }
    }

    // ============================================================================
    // Message Type Discrimination Tests
    // ============================================================================

    #[test]
    fn test_message_type_can_be_extracted() {
        let json = r#"{"type": "error", "code": 500, "message": "test"}"#;
        let value: serde_json::Value = serde_json::from_str(json).expect("Failed to parse");

        let msg_type = value.get("type").and_then(|v| v.as_str());
        assert_eq!(msg_type, Some("error"));
    }
}
