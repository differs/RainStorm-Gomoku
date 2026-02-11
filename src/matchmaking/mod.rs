//! Matchmaking module
//!
//! Provides player matchmaking functionality based on ELO ratings.

pub mod service;

pub use service::MatchmakingService;

use crate::game::Ruleset;
use serde::{Deserialize, Serialize};
use std::time::Instant;
use tokio::sync::mpsc;

/// Matchmaking configuration
#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct MatchmakingConfig {
    /// Maximum wait time in seconds
    pub max_wait_seconds: u64,
    /// Maximum ELO difference for matching
    pub max_elo_diff: u32,
    /// Queue check interval in milliseconds
    pub queue_check_interval_ms: u64,
    /// ELO expansion rate per second
    #[serde(default = "default_elo_expansion_rate")]
    pub elo_expansion_rate: i32,
    /// Base ELO difference
    #[serde(default = "default_base_elo_diff")]
    pub base_elo_diff: i32,
}

fn default_elo_expansion_rate() -> i32 {
    10
}

/// Default base ELO difference for matching
fn default_base_elo_diff() -> i32 {
    100
}

impl Default for MatchmakingConfig {
    fn default() -> Self {
        Self {
            max_wait_seconds: 60,
            max_elo_diff: 500,
            queue_check_interval_ms: 500,
            elo_expansion_rate: 10,
            base_elo_diff: 100,
        }
    }
}

impl MatchmakingConfig {
    /// Create new matchmaking configuration with specified values.
    pub fn new(max_wait_seconds: u64, max_elo_diff: u32, queue_check_interval_ms: u64) -> Self {
        Self {
            max_wait_seconds,
            max_elo_diff,
            queue_check_interval_ms,
            elo_expansion_rate: 10,
            base_elo_diff: 100,
        }
    }

    /// Calculate dynamic ELO threshold based on wait time
    pub fn calculate_elo_threshold(&self, wait_seconds: u64) -> i32 {
        let dynamic_diff = self.base_elo_diff + (wait_seconds as i32 * self.elo_expansion_rate);
        dynamic_diff.min(self.max_elo_diff as i32)
    }
}

/// Matchmaking player in queue
#[derive(Debug, Clone)]
pub struct MatchmakingPlayer {
    /// Player ID
    pub player_id: String,
    /// Player public key
    pub public_key: String,
    /// Player ELO rating
    pub elo: i32,
    /// Player country
    pub country: Option<String>,
    /// Player nickname
    pub nickname: Option<String>,
    /// Game rules
    pub rules: Ruleset,
    /// When player joined queue
    pub joined_at: Instant,
    /// WebSocket sender
    pub tx: Option<mpsc::UnboundedSender<ServerMessage>>,
}

impl MatchmakingPlayer {
    /// Create new matchmaking player
    pub fn new(
        player_id: String,
        public_key: String,
        elo: i32,
        country: Option<String>,
        nickname: Option<String>,
        rules: Ruleset,
        tx: Option<mpsc::UnboundedSender<ServerMessage>>,
    ) -> Self {
        Self {
            player_id,
            public_key,
            elo,
            country,
            nickname,
            rules,
            joined_at: Instant::now(),
            tx,
        }
    }
}

impl MatchmakingPlayer {
    /// Get wait time in seconds
    pub fn wait_seconds(&self) -> u64 {
        self.joined_at.elapsed().as_secs()
    }
}

/// Online player info
#[derive(Debug, Clone)]
pub struct OnlinePlayer {
    /// Player ID
    pub player_id: String,
    /// WebSocket sender
    pub tx: Option<mpsc::UnboundedSender<ServerMessage>>,
    /// Current room ID if in game
    pub current_room: Option<String>,
}

/// Matchmaking command enum
#[derive(Debug)]
pub enum MatchmakingCommand {
    /// Join matchmaking queue
    JoinQueue {
        /// Player's unique identifier
        player_id: String,
        /// Player's ELO rating
        elo: i32,
        /// Player's public key for authentication
        public_key: String,
        /// Player's country code
        country: Option<String>,
        /// Player's nickname
        nickname: Option<String>,
        /// Game ruleset to match
        rules: Ruleset,
        /// WebSocket channel for sending messages
        tx: Option<mpsc::UnboundedSender<ServerMessage>>,
    },
    /// Leave matchmaking queue
    LeaveQueue {
        /// Player's unique identifier
        player_id: String,
        /// Game ruleset
        rules: Ruleset,
    },
    /// Set player online status
    SetPlayerOnline {
        /// Player's unique identifier
        player_id: String,
        /// WebSocket channel for sending messages
        tx: Option<mpsc::UnboundedSender<ServerMessage>>,
    },
    /// Set player offline status
    SetPlayerOffline {
        /// Player's unique identifier
        player_id: String,
    },
    /// Subscribe to matchmaking events
    Subscribe {
        /// Player's unique identifier
        player_id: String,
        /// Channel to receive events
        sender: mpsc::UnboundedSender<MatchmakingEvent>,
    },
    /// Unsubscribe from events
    Unsubscribe {
        /// Player's unique identifier
        player_id: String,
    },
    /// Process matchmaking queue
    Process,
    /// Stop service
    Stop,
}

/// Matchmaking event enum
#[derive(Debug, Clone)]
pub enum MatchmakingEvent {
    /// Match found event
    MatchFound {
        /// First player's ID
        player1_id: String,
        /// First player's public key
        player1_public_key: String,
        /// First player's ELO rating
        player1_elo: i32,
        /// First player's country
        player1_country: Option<String>,
        /// First player's nickname
        player1_nickname: Option<String>,
        /// First player's WebSocket channel
        player1_tx: Option<mpsc::UnboundedSender<ServerMessage>>,
        /// Second player's ID
        player2_id: String,
        /// Second player's public key
        player2_public_key: String,
        /// Second player's ELO rating
        player2_elo: i32,
        /// Second player's country
        player2_country: Option<String>,
        /// Second player's nickname
        player2_nickname: Option<String>,
        /// Second player's WebSocket channel
        player2_tx: Option<mpsc::UnboundedSender<ServerMessage>>,
        /// Game ruleset
        rules: String,
        /// Created room ID
        room_id: String,
        /// Room handle for the created room
        room_handle: crate::room::RoomHandle,
    },
}

/// Matchmaking service handle for sending commands from other threads
#[derive(Clone)]
pub struct MatchmakingHandle {
    /// Command sender channel
    pub tx: mpsc::UnboundedSender<MatchmakingCommand>,
}

impl MatchmakingHandle {
    /// Create a new handle with the given command sender.
    pub fn new(tx: mpsc::UnboundedSender<MatchmakingCommand>) -> Self {
        Self { tx }
    }

    /// Send a command to the matchmaking service.
    pub fn send(&self, cmd: MatchmakingCommand) -> Result<(), String> {
        self.tx.send(cmd).map_err(|e| format!("Failed to send command: {}", e))
    }
}

use crate::messages::ServerMessage;
