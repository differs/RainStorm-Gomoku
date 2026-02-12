use serde::{Deserialize, Serialize};
use std::time::Duration;

pub const DEFAULT_BOARD_SIZE: u8 = 15;
pub const DEFAULT_MOVE_TIMEOUT_MS: u64 = 5000;
pub const DEFAULT_CHECK_INTERVAL_MS: u64 = 1000;
pub const GAME_OVER_RESTART_DELAY_SECS: u64 = 3;
pub const AD_BONUS_REQUEST_DELAY_SECS: u64 = 29;
pub const GAME_STATE_TIMEOUT_SECS: u64 = 3;
pub const WEBSOCKET_RECEIVE_TIMEOUT_SECS: u64 = 30;
pub const AI_THINK_DELAY_MS: u64 = 50;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BotConfig {
    pub server_url: String,
    pub token: Option<String>,
    pub email: Option<String>,
    pub password: Option<String>,
    pub ai_level: u8,
    pub player_color: PlayerColor,
    pub move_timeout_ms: u64,
    pub verbose: bool,
    // Gomoku-specific fields
    pub variant: String,
    pub board_size: u8,
    pub join_room_id: Option<String>,
    pub create_room: bool,
    pub quick_match: bool,
    pub timeout_ms: u64,
    pub auto_reconnect: bool,
}

impl BotConfig {
    pub fn move_timeout(&self) -> Duration {
        Duration::from_millis(self.move_timeout_ms)
    }

    pub fn check_interval(&self) -> Duration {
        Duration::from_millis(DEFAULT_CHECK_INTERVAL_MS)
    }

    pub fn game_over_restart_delay(&self) -> Duration {
        Duration::from_secs(GAME_OVER_RESTART_DELAY_SECS)
    }

    pub fn ad_bonus_request_delay(&self) -> Duration {
        Duration::from_secs(AD_BONUS_REQUEST_DELAY_SECS)
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize, Default)]
pub enum PlayerColor {
    #[default]
    Black,
    White,
}

impl PlayerColor {
    pub fn opponent(self) -> Self {
        match self {
            PlayerColor::Black => PlayerColor::White,
            PlayerColor::White => PlayerColor::Black,
        }
    }

    pub fn to_player(self) -> gomoku_ai::Player {
        match self {
            PlayerColor::Black => gomoku_ai::Player::Black,
            PlayerColor::White => gomoku_ai::Player::White,
        }
    }

    pub fn as_str(&self) -> &str {
        match self {
            PlayerColor::Black => "black",
            PlayerColor::White => "white",
        }
    }
}

impl std::str::FromStr for PlayerColor {
    type Err = String;

    fn from_str(s: &str) -> Result<Self, Self::Err> {
        match s.to_lowercase().as_str() {
            "black" | "b" => Ok(PlayerColor::Black),
            "white" | "w" => Ok(PlayerColor::White),
            _ => Err(format!("Invalid player color: {}", s)),
        }
    }
}
