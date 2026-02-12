use crate::db::PlayerDatabaseArc;
use crate::game::Ruleset;
use crate::metrics::SharedMetrics;
use crate::redis::RedisService;
use crate::room::{RoomConfig, RoomHandle, RoomRegistry, RoomService};
use std::sync::Arc;
use tokio::sync::{mpsc, Mutex as TokioMutex};
use tracing::{info, warn};

/// Commands for controlling the room manager
#[derive(Debug)]
#[allow(clippy::large_enum_variant)]
pub enum RoomManagerCommand {
    /// Create a new game room
    CreateRoom {
        /// Unique room identifier
        room_id: String,
        /// Game ruleset
        rules: Ruleset,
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
        /// Channel to send the result
        respond_to: tokio::sync::oneshot::Sender<Result<RoomHandle, String>>,
    },
    /// Destroy a game room
    DestroyRoom {
        /// Room ID to destroy
        room_id: String,
    },
    /// List all active rooms
    ListRooms {
        /// Channel to send the room list
        respond_to: tokio::sync::oneshot::Sender<Vec<String>>,
    },
    /// Stop the room manager service
    Stop,
}

/// Room manager service - handles lifecycle of game rooms.
///
/// Creates rooms, manages room registry, and handles cleanup of
/// inactive rooms. Runs as an async command processor.
pub struct RoomManagerService {
    /// Database connection for player stats
    db: PlayerDatabaseArc,
    /// Redis cache for game state persistence
    redis: Option<Arc<TokioMutex<RedisService>>>,
    /// Registry of all active rooms
    rooms: RoomRegistry,
    /// Delay before cleaning up closed rooms
    cleanup_delay_seconds: u64,
    /// Command receiver channel
    command_rx: mpsc::UnboundedReceiver<RoomManagerCommand>,
    /// Metrics service
    metrics: Option<SharedMetrics>,
    /// Move timeout in seconds (from game config)
    move_timeout_seconds: u64,
}

impl RoomManagerService {
    /// Create a new room manager service.
    ///
    /// Returns the service instance and a command sender.
    pub fn new(
        db: PlayerDatabaseArc,
        redis: Option<Arc<TokioMutex<RedisService>>>,
        cleanup_delay_seconds: u64,
        metrics: Option<SharedMetrics>,
        move_timeout_seconds: u64,
    ) -> (Self, mpsc::UnboundedSender<RoomManagerCommand>) {
        let (command_tx, command_rx) = mpsc::unbounded_channel();

        let service = Self {
            db,
            redis,
            rooms: Arc::new(dashmap::DashMap::new()),
            cleanup_delay_seconds,
            command_rx,
            metrics,
            move_timeout_seconds,
        };

        (service, command_tx)
    }

    /// Start the room manager command loop.
    ///
    /// Processes commands until Stop is received or channel closes.
    pub async fn run(mut self) {
        info!("RoomManager service started");

        while let Some(cmd) = self.command_rx.recv().await {
            match cmd {
                RoomManagerCommand::CreateRoom {
                    room_id,
                    rules,
                    player1_id,
                    player1_public_key,
                    player1_elo,
                    player1_country,
                    player1_nickname,
                    player2_id,
                    player2_public_key,
                    player2_elo,
                    player2_country,
                    player2_nickname,
                    respond_to,
                } => {
                    let result = self
                        .handle_create_room(
                            room_id,
                            rules,
                            player1_id,
                            player1_public_key,
                            player1_elo,
                            player1_country,
                            player1_nickname,
                            player2_id,
                            player2_public_key,
                            player2_elo,
                            player2_country,
                            player2_nickname,
                        )
                        .await;
                    let _ = respond_to.send(result);
                },
                RoomManagerCommand::DestroyRoom { room_id } => {
                    self.handle_destroy_room(&room_id).await;
                },
                RoomManagerCommand::ListRooms { respond_to } => {
                    let rooms: Vec<String> = self.rooms.iter().map(|r| r.key().clone()).collect();
                    let _ = respond_to.send(rooms);
                },
                RoomManagerCommand::Stop => {
                    info!("RoomManager service received stop command");
                    break;
                },
            }
        }

        info!("RoomManager service stopped");
    }

    /// Handle creating a new game room.
    ///
    /// Creates the room, registers it, and starts the room service.
    #[allow(clippy::too_many_arguments)]
    async fn handle_create_room(
        &self,
        room_id: String,
        rules: Ruleset,
        player1_id: String,
        player1_public_key: String,
        player1_elo: i32,
        player1_country: Option<String>,
        player1_nickname: Option<String>,
        player2_id: String,
        player2_public_key: String,
        player2_elo: i32,
        player2_country: Option<String>,
        player2_nickname: Option<String>,
    ) -> Result<RoomHandle, String> {
        // 检查房间是否已存在
        if self.rooms.contains_key(&room_id) {
            return Err(format!("Room {} already exists", room_id));
        }

        let room_config = RoomConfig {
            room_id: room_id.clone(),
            rules,
            player1_id: player1_id.clone(),
            player1_public_key,
            player1_elo,
            player1_country,
            player1_nickname,
            player2_id: player2_id.clone(),
            player2_public_key,
            player2_elo,
            player2_country,
            player2_nickname,
        };

        // 创建房间服务
        let (room_service, room_tx) = RoomService::new(
            room_config,
            self.db.clone(),
            self.rooms.clone(),
            self.redis.clone(),
            self.cleanup_delay_seconds,
            self.metrics.clone(),
            self.move_timeout_seconds,
        );

        let room_handle = RoomHandle::new(room_tx, room_id.clone());

        // 注册房间
        self.rooms.insert(room_id.clone(), room_handle.clone());

        // 启动房间服务
        tokio::spawn(room_service.run());

        info!("Room {} created with players {} vs {}", room_id, player1_id, player2_id);

        Ok(room_handle)
    }

    /// Handle destroying a game room.
    ///
    /// Sends stop command to the room and removes it from registry.
    async fn handle_destroy_room(&self, room_id: &str) {
        if let Some((_, room_handle)) = self.rooms.remove(room_id) {
            let _ = room_handle.send(crate::room::RoomCommand::Stop);
            info!("Room {} destroyed", room_id);
        } else {
            warn!("Room {} not found for destruction", room_id);
        }
    }

    /// Get a clone of the rooms registry.
    pub fn get_rooms(&self) -> RoomRegistry {
        self.rooms.clone()
    }
}

/// Handle for sending commands to the room manager.
#[derive(Clone)]
pub struct RoomManagerHandle {
    /// Command sender channel
    pub tx: mpsc::UnboundedSender<RoomManagerCommand>,
}

impl RoomManagerHandle {
    /// Create a new room manager handle.
    pub fn new(tx: mpsc::UnboundedSender<RoomManagerCommand>) -> Self {
        Self { tx }
    }

    /// Send a command to the room manager.
    pub fn send(&self, cmd: RoomManagerCommand) -> Result<(), String> {
        self.tx.send(cmd).map_err(|e| format!("Failed to send room manager command: {}", e))
    }

    /// Create a room and wait for the result.
    #[allow(clippy::too_many_arguments)]
    pub async fn create_room(
        &self,
        room_id: String,
        rules: Ruleset,
        player1_id: String,
        player1_public_key: String,
        player1_elo: i32,
        player1_country: Option<String>,
        player1_nickname: Option<String>,
        player2_id: String,
        player2_public_key: String,
        player2_elo: i32,
        player2_country: Option<String>,
        player2_nickname: Option<String>,
    ) -> Result<RoomHandle, String> {
        let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();

        self.send(RoomManagerCommand::CreateRoom {
            room_id,
            rules,
            player1_id,
            player1_public_key,
            player1_elo,
            player1_country,
            player1_nickname,
            player2_id,
            player2_public_key,
            player2_elo,
            player2_country,
            player2_nickname,
            respond_to: respond_tx,
        })?;

        respond_rx.await.map_err(|_| "Failed to receive room creation result".to_string())?
    }

    /// Destroy a room by ID.
    pub fn destroy_room(&self, room_id: String) -> Result<(), String> {
        self.send(RoomManagerCommand::DestroyRoom { room_id })
    }

    /// Get a list of all active room IDs.
    pub async fn list_rooms(&self) -> Result<Vec<String>, String> {
        let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();

        self.send(RoomManagerCommand::ListRooms { respond_to: respond_tx })?;

        respond_rx.await.map_err(|_| "Failed to receive room list".to_string())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_room_manager_handle_new() {
        let (tx, _rx) = mpsc::unbounded_channel();
        let handle = RoomManagerHandle::new(tx);
        assert!(handle.tx.is_closed() == false);
    }
}
