//! Application state management
//!
//! This module provides the shared application state including:
//! - Player registry with hot data caching
//! - Room and matchmaking handles
//! - Configuration and crypto services
//! - Database and Redis connections
//!
//! Uses sharded hash maps for concurrent player data access.

use crate::config::Config;
use crate::crypto::CryptoService;
use crate::db::PlayerDatabaseArc;
use crate::matchmaking::MatchmakingHandle;
use crate::metrics::SharedMetrics;
use crate::redis::RedisService;
use crate::room::RoomRegistry;
use crate::room_manager::RoomManagerHandle;
use crate::WsSessionTx;
use dashmap::DashMap;
use std::sync::Arc;
use tokio::sync::Mutex as TokioMutex;

/// Number of shards for the player registry.
///
/// Used to reduce lock contention when accessing player data.
pub const SHARD_COUNT: usize = 32;

/// Type alias for the hot player data registry.
///
/// Uses sharded DashMap for concurrent access with minimal contention.
pub type PlayerHotRegistry = Arc<Vec<DashMap<String, PlayerHotData>>>;
/// Type alias for the cold player data registry.
pub type PlayerColdRegistry = Arc<DashMap<String, PlayerColdData>>;

/// Create a new player hot registry with the configured number of shards.
pub fn create_player_hot_registry() -> PlayerHotRegistry {
    Arc::new(vec![DashMap::new(); SHARD_COUNT])
}

fn get_player_shard(key: &str) -> usize {
    let hash = fxhash::hash64(key);
    (hash as usize) & (SHARD_COUNT - 1)
}

/// Player hot data - cached in-memory data for online players.
///
/// Contains frequently accessed player information like ELO, public key,
/// and current WebSocket connection. Stored in a sharded concurrent map.
#[derive(Clone, Debug)]
pub struct PlayerHotData {
    /// Player's unique identifier
    pub id: String,
    /// Player's current ELO rating
    pub elo: i32,
    /// Player's public key for authentication
    pub public_key: String,
    /// Player's country code
    pub country: Option<String>,
    /// Player's nickname
    pub nickname: Option<String>,
    /// Current room ID if in a game
    pub current_room: Option<String>,
    /// Room ID if watching as spectator
    pub spectator_room: Option<String>,
    /// WebSocket sender channel for this player
    pub ws_tx: WsSessionTx,
}

/// Player cold data - persistent player information.
///
/// Contains public player information that doesn't change frequently.
/// Retrieved from the database when needed.
#[derive(Clone, Debug)]
pub struct PlayerColdData {
    /// Player's public key
    pub public_key: String,
    /// Player's country code
    pub country: Option<String>,
}

/// Application state - shared global state for the server.
///
/// Contains all shared resources including registries, handles, services,
/// and configurations. Shared via Arc and accessed by multiple threads.
#[derive(Clone)]
pub struct AppState {
    /// Room registry for all active game rooms
    pub rooms: RoomRegistry,
    /// Hot player data registry with sharded concurrent map
    pub players_hot: PlayerHotRegistry,
    /// Cryptographic service for player authentication
    pub crypto: Arc<CryptoService>,
    /// Database connection for player stats and game records
    pub db: PlayerDatabaseArc,
    /// Redis cache service for game state and outcomes
    pub redis: Option<Arc<TokioMutex<RedisService>>>,
    /// Matchmaking service handle
    pub matchmaking_handle: MatchmakingHandle,
    /// Room manager service handle
    pub room_manager_handle: RoomManagerHandle,
    /// Server configuration
    pub config: Arc<Config>,
    /// Prometheus metrics
    pub metrics: SharedMetrics,
}

impl AppState {
    /// Create a new application state with all required resources.
    #[allow(clippy::too_many_arguments)]
    pub fn new(
        rooms: RoomRegistry,
        players_hot: PlayerHotRegistry,
        crypto: Arc<CryptoService>,
        db: PlayerDatabaseArc,
        redis: Option<Arc<TokioMutex<RedisService>>>,
        matchmaking_handle: MatchmakingHandle,
        room_manager_handle: RoomManagerHandle,
        config: Arc<Config>,
        metrics: SharedMetrics,
    ) -> Self {
        Self {
            rooms,
            players_hot,
            crypto,
            db,
            redis,
            matchmaking_handle,
            room_manager_handle,
            config,
            metrics,
        }
    }

    /// Get a player's hot data by player ID.
    ///
    /// Returns None if the player is not found or not online.
    pub fn get_player_hot(&self, pid: &str) -> Option<PlayerHotData> {
        let shard = get_player_shard(pid);
        self.players_hot[shard].get(pid).map(|r| r.clone())
    }

    /// Get mutable access to a player's hot data.
    ///
    /// Returns None if the player is not found.
    pub fn get_player_hot_mut(
        &self,
        pid: &str,
    ) -> Option<dashmap::mapref::one::RefMut<'_, String, PlayerHotData>> {
        let shard = get_player_shard(pid);
        self.players_hot[shard].get_mut(pid)
    }

    /// Insert or update a player's hot data.
    pub fn insert_player_hot(&self, pid: String, data: PlayerHotData) {
        let shard = get_player_shard(&pid);
        self.players_hot[shard].insert(pid, data);
    }

    /// Remove a player's hot data when they go offline.
    pub fn remove_player_hot(&self, pid: &str) {
        let shard = get_player_shard(pid);
        self.players_hot[shard].remove(pid);
    }

    /// Update a player's nickname in hot data
    pub fn update_player_nickname(&self, pid: &str, nickname: Option<String>) {
        let shard = get_player_shard(pid);
        if let Some(mut data) = self.players_hot[shard].get_mut(pid) {
            data.nickname = nickname;
        }
    }

    /// Check if a player is currently online (in the hot registry).
    pub fn contains_player(&self, pid: &str) -> bool {
        let shard = get_player_shard(pid);
        self.players_hot[shard].contains_key(pid)
    }
}
