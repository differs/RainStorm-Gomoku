//!
//! This module is auto-generated from shared-schema/game-protocol.json
//! DO NOT EDIT MANUALLY - regenerate with: cargo run --bin generate-protocol
//!

use quick_type_schema::{join_name, PartialType, TypeSchema};
use schemars::JsonSchema;
use serde::{Deserialize, Serialize};

#[derive(Serialize, Deserialize, JsonSchema, Debug, Clone)]
#[serde(tag = "type")]
pub enum ClientMessage {
    #[serde(rename = "handshake")]
    Handshake { public_key: String, timestamp: i64 },
    #[serde(rename = "quick_match")]
    QuickMatch { variant: String },
    #[serde(rename = "cancel_match")]
    CancelMatch,
    #[serde(rename = "make_move")]
    MakeMove { room_id: String, x: u8, y: u8 },
    #[serde(rename = "resign")]
    Resign { room_id: String },
    #[serde(rename = "reconnect")]
    Reconnect { game_id: String },
    #[serde(rename = "list_pending_games")]
    ListPendingGames,
    #[serde(rename = "ping")]
    Ping { timestamp: i64 },
    #[serde(rename = "get_stats")]
    GetStats { player_id: Option<String> },
    #[serde(rename = "get_leaderboard")]
    GetLeaderboard { limit: Option<i32> },
    #[serde(rename = "request_ad_bonus")]
    RequestAdBonus,
}

#[derive(Serialize, Deserialize, JsonSchema, Debug, Clone)]
#[serde(tag = "type")]
pub enum ServerMessage {
    #[serde(rename = "handshake_ok")]
    HandshakeOk {
        server_public_key: String,
        your_id: String,
        your_elo: i32,
        your_nickname: Option<String>,
    },
    #[serde(rename = "match_found")]
    MatchFound {
        room_id: String,
        player_black: String,
        player_black_elo: i32,
        player_black_country: Option<String>,
        player_black_rank_name: String,
        player_white: String,
        player_white_elo: i32,
        player_white_country: Option<String>,
        player_white_rank_name: String,
        rules: String,
        your_color: String,
    },
    #[serde(rename = "matchmaking_update")]
    MatchmakingUpdate { status: String, queue_size: i32, estimated_wait: Option<i32> },
    #[serde(rename = "game_start")]
    GameStart {
        room_id: String,
        board: Vec<u8>,
        your_color: String,
        opponent_id: String,
        opponent_elo: i32,
        opponent_country: Option<String>,
        opponent_nickname: Option<String>,
        opponent_rank_name: String,
        opponent_color: String,
        next_turn: String,
        move_number: u32,
    },
    #[serde(rename = "your_turn")]
    YourTurn {
        room_id: String,
        move_number: u32,
        your_color: String,
        remaining_time: i32,
        time_limit: i32,
    },
    #[serde(rename = "opponent_moved")]
    OpponentMoved {
        room_id: String,
        move_number: u32,
        x: u8,
        y: u8,
        board: Vec<u8>,
        next_turn: String,
        winner: Option<String>,
        move_time: f32,
    },
    #[serde(rename = "game_over")]
    GameOver {
        room_id: String,
        winner: String,
        reason: String,
        final_board: Vec<u8>,
        winning_line: Option<Vec<u8>>,
        ad_bonus_available: bool,
        elo_before: i32,
        base_change: i32,
        bonus: i32,
        elo_after: i32,
    },
    #[serde(rename = "reconnect_response")]
    ReconnectResponse { game_id: String, game_state: Option<serde_json::Value> },
    #[serde(rename = "list_pending_games_response")]
    ListPendingGamesResponse { games: Vec<PendingGameInfo> },
    #[serde(rename = "error")]
    Error { code: i32, message: String, hint: Option<String> },
    #[serde(rename = "move_ok")]
    MoveOk { room_id: String, move_number: u32 },
}

#[derive(Serialize, Deserialize, JsonSchema, Debug, Clone)]
pub struct PendingGameInfo {
    pub game_id: String,
    pub player_black: String,
    pub player_white: String,
    pub move_number: i32,
    pub your_color: String,
    pub opponent_id: String,
    pub opponent_elo: i32,
    pub opponent_rank_name: String,
    #[serde(default)]
    pub opponent_disconnected: bool,
    pub remaining_seconds: Option<i32>,
}
