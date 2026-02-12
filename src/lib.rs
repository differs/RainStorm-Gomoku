//! Rainstorm Gomoku Server - Core Library
//!
//! This library contains the core business logic for the Gomoku game server,
//! including game rules, room management, matchmaking, ELO calculation,
//! and data persistence.

#![warn(missing_docs)]

// Re-export modules
pub mod config;
pub mod crypto;
pub mod db;
pub mod elo;
pub mod game;
pub mod geo;
pub mod matchmaking;
pub mod messages;
pub mod metrics;
pub mod redis;
pub mod room;
pub mod room_manager;
pub mod state;
pub mod state_machine;

// Loom concurrency tests (only available with loom feature)
#[cfg(feature = "loom")]
pub mod loom_tests;

// Re-export types from modules
pub use self::config::Config;
pub use self::crypto::CryptoService;
pub use self::db::{
    DbGameOutcome, GameHistory, GameResult, PlayerDatabase, PlayerDatabaseArc, PlayerStats,
};
pub use self::elo::EloCalculator;
pub use self::game::{Board, Cell, GameState, InvalidMoveError, Ruleset, Variant, WinningLine};
pub use self::geo::get_country_from_ip;
pub use self::matchmaking::{
    MatchmakingCommand, MatchmakingConfig, MatchmakingEvent, MatchmakingHandle, MatchmakingService,
};
pub use self::messages::{
    ClientMessage, GameHistoryEntry, LeaderboardEntry, PendingGameInfo, ServerMessage,
};
pub use self::redis::{GameOutcome, GameStateSnapshot, RedisConfig, RedisService};
pub use self::room::{RoomCommand, RoomConfig, RoomHandle, RoomRegistry, RoomService, RoomState};
pub use self::room_manager::{RoomManagerHandle, RoomManagerService};
pub use self::state::{
    create_player_hot_registry, AppState, PlayerHotData, PlayerHotRegistry, SHARD_COUNT,
};

// WebSocket session sender type
use tokio::sync::mpsc;

/// Type for sending messages to a WebSocket session
pub type WsSessionTx = mpsc::UnboundedSender<ServerMessage>;

// Version info
/// Current version of the rainstorm server
pub const VERSION: &str = env!("CARGO_PKG_VERSION");
/// Name of the rainstorm server package
pub const NAME: &str = env!("CARGO_PKG_NAME");

#[cfg(test)]
mod library_tests {
    use super::*;

    #[test]
    fn test_version_info() {
        assert!(!VERSION.is_empty());
        // Version should be in format like "0.3.0"
        assert!(VERSION.len() > 0);
        assert!(VERSION.contains('.'));
    }

    #[test]
    fn test_constants_exported() {
        assert_eq!(SHARD_COUNT, 32);
    }
}
