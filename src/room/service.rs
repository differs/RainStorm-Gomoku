use crate::db::PlayerDatabaseArc;
use crate::elo::EloCalculator;
use crate::game::{Board, Ruleset};
use crate::metrics::SharedMetrics;
use crate::redis::{GameOutcome, RedisService};
use crate::{ServerMessage, WsSessionTx};
use dashmap::DashMap;
use std::sync::Arc;
use tokio::sync::{mpsc, Mutex as TokioMutex, RwLock};
use tracing::{debug, info, warn};

/// Commands for controlling a game room
#[derive(Debug)]
pub enum RoomCommand {
    /// Try to add a player to the room (returns result via channel)
    TryAddPlayer {
        /// Player's unique identifier
        player_id: String,
        /// Player's public key
        public_key: String,
        /// Player's ELO rating
        elo: i32,
        /// WebSocket channel for sending messages
        tx: WsSessionTx,
        /// Channel to send result back
        respond_to: tokio::sync::oneshot::Sender<Result<(), String>>,
    },
    /// Add a player to the room (fire and forget)
    AddPlayer {
        /// Player's unique identifier
        player_id: String,
        /// Player's public key
        public_key: String,
        /// Player's ELO rating
        elo: i32,
        /// WebSocket channel for sending messages
        tx: WsSessionTx,
    },
    /// Add a spectator to watch the game
    AddSpectator {
        /// Spectator's player ID
        spectator_id: String,
        /// WebSocket channel for sending messages
        tx: WsSessionTx,
    },
    /// Remove a spectator from the room (disconnect)
    RemoveSpectator {
        /// Spectator's player ID
        spectator_id: String,
    },
    /// Query room info for listing (used by rooms_list API)
    QueryRoomInfo {
        /// Channel to send response
        respond_to: tokio::sync::oneshot::Sender<Option<RoomListInfo>>,
    },
    /// Start the game (send game_start to both players)
    StartGame,
    /// Get full game state for reconnect (returns game_start format)
    GetFullState {
        /// Player requesting state
        player_id: String,
        /// Channel to send response
        respond_to: tokio::sync::oneshot::Sender<ServerMessage>,
    },
    /// Make a move on the board
    MakeMove {
        /// Player making the move
        player_id: String,
        /// X coordinate (0-14)
        x: u8,
        /// Y coordinate (0-14)
        y: u8,
    },
    /// Resign from the game
    Resign {
        /// Player resigning
        player_id: String,
    },
    /// Get current game state
    GetState {
        /// Player requesting state
        player_id: String,
    },
    /// Query whose turn it is
    QueryTurn {
        /// Player querying
        player_id: String,
        /// Channel to send response
        respond_to: tokio::sync::oneshot::Sender<ServerMessage>,
    },
    /// Query room details for API
    QueryRoomDetail {
        /// Channel to send response
        respond_to: tokio::sync::oneshot::Sender<Option<RoomDetailInfo>>,
    },
    /// Stop the room service
    Stop,
    /// Reconnect a player (update their WebSocket sender)
    Reconnect {
        /// Player reconnecting
        player_id: String,
        /// New WebSocket sender
        tx: mpsc::UnboundedSender<ServerMessage>,
    },
    /// Update a player's nickname in the room
    UpdatePlayerNickname {
        /// Player ID to update
        player_id: String,
        /// New nickname
        nickname: String,
    },
}

/// Room info for listing (used by rooms_list API)
#[derive(Debug, Clone)]
pub struct RoomListInfo {
    /// Unique room identifier
    pub room_id: String,
    /// Black player's ID
    pub player_black: String,
    /// White player's ID
    pub player_white: String,
    /// Black player's ELO rating
    pub elo_black: i32,
    /// White player's ELO rating
    pub elo_white: i32,
    /// Current move number
    pub move_number: u32,
    /// Whether the game is over
    pub game_over: bool,
    /// Number of spectators watching
    pub spectator_count: usize,
}

/// Room detail info for room detail API
#[derive(Debug, Clone, serde::Serialize)]
pub struct RoomDetailInfo {
    /// Unique room identifier
    pub room_id: String,
    /// Game rules (e.g., "freestyle" or "renju")
    pub rules: String,
    /// Black player's ID
    pub player_black: String,
    /// White player's ID
    pub player_white: String,
    /// Black player's ELO rating
    pub elo_black: i32,
    /// White player's ELO rating
    pub elo_white: i32,
    /// Player whose turn it is ("black" or "white")
    pub next_turn: String,
    /// Current move number
    pub move_number: u32,
    /// Whether the game is over
    pub game_over: bool,
    /// Winner player ID if game is over
    pub winner: Option<String>,
    /// Board state as flattened 15x15 array
    pub board: Vec<u8>,
    /// Coordinates of the last move
    pub last_move: Option<(u8, u8)>,
    /// Number of spectators watching
    pub spectator_count: usize,
    /// Room creation timestamp
    pub created_at: String,
}

/// Room state - tracks the current game state
#[derive(Debug, Clone)]
pub struct RoomState {
    /// Unique room identifier
    pub id: String,
    /// Game ruleset (reserved for future Renju forbidden moves)
    pub _rules: Ruleset,
    /// Board cells (225 bytes, 0=empty, 1=black, 2=white)
    pub board: Vec<u8>,
    /// Move numbers for each cell (0 if not played, up to 225)
    pub move_numbers: Vec<u16>,
    /// Next player to move (1=black, 2=white)
    pub next_player: u8,
    /// Total number of moves made
    pub move_number: u32,
    /// Last move coordinates or None
    pub last_move: Option<(u8, u8)>,
    /// Black player's ID or None
    pub black_player: Option<String>,
    /// White player's ID or None
    pub white_player: Option<String>,
    /// Black player's public key
    pub black_public_key: Option<String>,
    /// White player's public key
    pub white_public_key: Option<String>,
    /// Black player's ELO rating
    pub black_elo: i32,
    /// White player's ELO rating
    pub white_elo: i32,
    /// Black player's country code
    pub black_country: Option<String>,
    /// White player's country code
    pub white_country: Option<String>,
    /// Black player's nickname
    pub black_nickname: Option<String>,
    /// White player's nickname
    pub white_nickname: Option<String>,
    /// Whether the game has ended
    pub game_over: bool,
    /// Winner player ID or None
    pub winner: Option<String>,
    /// Timestamp (Unix millis) when the current player's turn started, 0 if game hasn't started
    pub turn_started_at: i64,
    /// Time each player spent on their move (in seconds), indexed by move order
    pub move_times: Vec<f32>,
    /// Whether the game has actually started (both players connected, game_start sent)
    pub game_started: bool,
}

impl RoomState {
    /// Create a new room state with the given ID and rules.
    pub fn new(id: String, rules: Ruleset) -> Self {
        Self {
            id,
            _rules: rules,
            board: vec![0u8; 225],
            move_numbers: vec![0u16; 225],
            next_player: 1,
            move_number: 0,
            last_move: None,
            black_player: None,
            white_player: None,
            black_public_key: None,
            white_public_key: None,
            black_elo: 0,
            white_elo: 0,
            black_country: None,
            white_country: None,
            black_nickname: None,
            white_nickname: None,
            game_over: false,
            winner: None,
            turn_started_at: 0,
            move_times: Vec::new(),
            game_started: false,
        }
    }

    fn check_winner(&self) -> Option<u8> {
        let last_move = self.last_move?;
        let player = self.board[(last_move.1 as usize) * 15 + last_move.0 as usize];
        if player == 0 {
            return None;
        }

        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];
        for (dx, dy) in directions {
            let mut count = 1;
            for dir in [-1, 1] {
                let mut nx = last_move.0 as i32 + dx * dir;
                let mut ny = last_move.1 as i32 + dy * dir;
                while (0..15).contains(&nx) && (0..15).contains(&ny) {
                    if self.board[(ny as usize) * 15 + nx as usize] == player {
                        count += 1;
                    } else {
                        break;
                    }
                    nx += dx * dir;
                    ny += dy * dir;
                }
            }
            if count >= 5 {
                return Some(player);
            }
        }
        None
    }
}

/// Room configuration
#[derive(Debug, Clone)]
pub struct RoomConfig {
    /// Unique room identifier
    pub room_id: String,
    /// Game ruleset
    pub rules: Ruleset,
    /// First player's ID
    pub player1_id: String,
    /// First player's public key
    pub player1_public_key: String,
    /// First player's ELO rating
    pub player1_elo: i32,
    /// First player's country code
    pub player1_country: Option<String>,
    /// First player's nickname
    pub player1_nickname: Option<String>,
    /// Second player's ID
    pub player2_id: String,
    /// Second player's public key
    pub player2_public_key: String,
    /// Second player's ELO rating
    pub player2_elo: i32,
    /// Second player's country code
    pub player2_country: Option<String>,
    /// Second player's nickname
    pub player2_nickname: Option<String>,
}

/// Room Service - handles game room logic asynchronously
pub struct RoomService {
    /// Current game state
    state: Arc<RwLock<RoomState>>,
    /// Black player's WebSocket channel
    black_tx: Arc<RwLock<Option<WsSessionTx>>>,
    /// White player's WebSocket channel
    white_tx: Arc<RwLock<Option<WsSessionTx>>>,
    /// Spectators watching the game
    spectators: Arc<RwLock<Vec<(String, WsSessionTx)>>>,
    /// Database connection
    db: PlayerDatabaseArc,
    /// Redis cache connection
    redis: Option<Arc<TokioMutex<RedisService>>>,
    /// Room registry for cleanup
    rooms: RoomRegistry,
    /// Delay before cleanup after game ends
    cleanup_delay_seconds: u64,
    /// Command receiver channel
    command_rx: mpsc::UnboundedReceiver<RoomCommand>,
    /// Metrics service
    metrics: Option<SharedMetrics>,
    /// Move timeout in seconds (from config, e.g. 60)
    move_timeout_seconds: u64,
}

impl RoomService {
    /// Create a new room service with the given configuration.
    ///
    /// Returns the service instance and a command sender for sending commands.
    pub fn new(
        config: RoomConfig,
        db: PlayerDatabaseArc,
        rooms: RoomRegistry,
        redis: Option<Arc<TokioMutex<RedisService>>>,
        cleanup_delay_seconds: u64,
        metrics: Option<SharedMetrics>,
        move_timeout_seconds: u64,
    ) -> (Self, mpsc::UnboundedSender<RoomCommand>) {
        let (command_tx, command_rx) = mpsc::unbounded_channel();

        let mut state = RoomState::new(config.room_id, config.rules);
        state.black_player = Some(config.player1_id);
        state.black_country = config.player1_country;
        // Try to get nickname from PlayerHotData, fallback to config
        state.black_nickname = config.player1_nickname.or(None);
        if !config.player2_id.is_empty() {
            state.white_player = Some(config.player2_id);
            state.white_public_key = Some(config.player2_public_key);
            state.white_elo = config.player2_elo;
            state.white_country = config.player2_country;
            state.white_nickname = config.player2_nickname;
        }
        state.black_public_key = Some(config.player1_public_key);
        state.black_elo = config.player1_elo;
        state.white_elo = config.player2_elo;

        let service = Self {
            state: Arc::new(RwLock::new(state)),
            black_tx: Arc::new(RwLock::new(None)),
            white_tx: Arc::new(RwLock::new(None)),
            spectators: Arc::new(RwLock::new(Vec::new())),
            db,
            redis,
            rooms,
            cleanup_delay_seconds,
            command_rx,
            metrics,
            move_timeout_seconds,
        };

        (service, command_tx)
    }

    /// Start the room service command loop.
    ///
    /// This method runs asynchronously and processes commands until
    /// a Stop command is received or the channel is closed.
    pub async fn run(mut self) {
        let mut both_players_connected = false;

        // Timeout check interval (500ms for responsive timeout detection)
        let timeout_check_interval = tokio::time::Duration::from_millis(500);

        // Command processing loop with timeout checking
        loop {
            tokio::select! {
                cmd = self.command_rx.recv() => {
                    let Some(cmd) = cmd else {
                        // Channel closed, exit
                        break;
                    };
                    match cmd {
                        RoomCommand::TryAddPlayer { player_id, public_key, elo, tx, respond_to } => {
                            let result = self.handle_try_add_player(player_id, public_key, elo, tx).await;
                            let _ = respond_to.send(result);
                        },
                        RoomCommand::AddPlayer { player_id, public_key: _, elo, tx } => {
                            self.handle_add_player(player_id, elo, tx).await;

                            // Check if both players are connected, auto-start game
                            let black_tx = self.black_tx.read().await.is_some();
                            let white_tx = self.white_tx.read().await.is_some();
                            if black_tx && white_tx && !both_players_connected {
                                both_players_connected = true;
                                info!("Both players connected, auto-starting game...");
                                self.handle_start_game().await;
                            }
                        },
                        RoomCommand::StartGame => {
                            self.handle_start_game().await;
                        },
                        RoomCommand::GetFullState { player_id, respond_to } => {
                            let response = self.handle_get_full_state(&player_id).await;
                            let _ = respond_to.send(response);
                        },
                        RoomCommand::AddSpectator { spectator_id, tx } => {
                            self.handle_add_spectator(spectator_id, tx).await;
                        },
                        RoomCommand::RemoveSpectator { spectator_id } => {
                            self.handle_remove_spectator(&spectator_id).await;
                        },
                        RoomCommand::MakeMove { player_id, x, y } => {
                            self.handle_make_move(player_id, x, y).await;
                        },
                        RoomCommand::Resign { player_id } => {
                            self.handle_resign(player_id).await;
                        },
                        RoomCommand::GetState { player_id: _ } => {
                            self.broadcast_game_state().await;
                        },
                        RoomCommand::QueryTurn { player_id, respond_to } => {
                            let response = self.handle_query_turn(player_id).await;
                            let _ = respond_to.send(response);
                        },
                        RoomCommand::QueryRoomInfo { respond_to } => {
                            let info = self.handle_query_room_info().await;
                            let _ = respond_to.send(info);
                        },
                        RoomCommand::QueryRoomDetail { respond_to } => {
                            let detail = self.handle_query_room_detail().await;
                            let _ = respond_to.send(detail);
                        },
                        RoomCommand::Reconnect { player_id, tx } => {
                            info!("[Reconnect] Player {} reconnecting", player_id);
                            let state = self.state.write().await;

                            // Check if player is black or white
                            if state.black_player.as_ref() == Some(&player_id) {
                                *self.black_tx.write().await = Some(tx);
                                info!("[Reconnect] Updated black player's WebSocket sender");
                            } else if state.white_player.as_ref() == Some(&player_id) {
                                *self.white_tx.write().await = Some(tx);
                                info!("[Reconnect] Updated white player's WebSocket sender");
                            } else {
                                warn!("[Reconnect] Player {} not found in room", player_id);
                            }
                        },
                        RoomCommand::UpdatePlayerNickname { player_id, nickname } => {
                            let mut state = self.state.write().await;
                            if state.black_player.as_ref() == Some(&player_id) {
                                state.black_nickname = Some(nickname.clone());
                                info!("[UpdatePlayerNickname] Updated black player {} nickname to {}", player_id, nickname);
                            }
                            if state.white_player.as_ref() == Some(&player_id) {
                                state.white_nickname = Some(nickname.clone());
                                info!("[UpdatePlayerNickname] Updated white player {} nickname to {}", player_id, nickname);
                            }
                        },
                        RoomCommand::Stop => {
                            info!("Room {} received stop command", self.state.read().await.id);
                            self.cleanup().await;
                            break;
                        },
                    }
                }
                _ = tokio::time::sleep(timeout_check_interval) => {
                    // Periodically check if the current player has timed out
                    self.check_move_timeout().await;
                }
            }
        }

        info!("Room {} service stopped", self.state.read().await.id);
    }

    /// Handle a player joining the room.
    ///
    /// Matches the player to their color (black or white) and sets up
    /// their WebSocket channel for receiving game updates.
    /// Returns true if player was added successfully, false if room is full.
    async fn handle_add_player(&self, player_id: String, _elo: i32, tx: WsSessionTx) -> bool {
        // 检查房间是否已满（2个玩家）
        let black_tx_set = self.black_tx.read().await.is_some();
        let white_tx_set = self.white_tx.read().await.is_some();

        if black_tx_set && white_tx_set {
            warn!("[AddPlayer] Room is full, rejecting player {}", player_id);
            // 发送错误消息给尝试加入的玩家
            let _ = tx.send(ServerMessage::Error {
                code: 403,
                message: "Room is full (maximum 2 players)".to_string(),
                hint: Some("This room already has 2 players".to_string()),
            });
            return false;
        }

        // 根据 player_id 匹配角色并设置 tx
        let state = self.state.read().await;
        let player_black = state.black_player.clone().unwrap_or_default();
        let player_white = state.white_player.clone().unwrap_or_default();
        drop(state);

        let is_black = player_id == player_black;
        let is_white = player_id == player_white;

        info!("[AddPlayer] Player: {}, is_black: {}, is_white: {}, black_tx_set: {}, white_tx_set: {}",
              player_id, is_black, is_white, black_tx_set, white_tx_set);

        if is_black && !black_tx_set {
            *self.black_tx.write().await = Some(tx);
            info!("[AddPlayer] Black player {} connected (tx set)", player_id);
            true
        } else if is_white && !white_tx_set {
            *self.white_tx.write().await = Some(tx);
            info!("[AddPlayer] White player {} connected (tx set)", player_id);
            true
        } else if is_black && black_tx_set {
            info!("[AddPlayer] Black player {} already connected, skipping", player_id);
            true
        } else if is_white && white_tx_set {
            info!("[AddPlayer] White player {} already connected, skipping", player_id);
            true
        } else {
            warn!(
                "[AddPlayer] Player {} not found in room (black: {}, white: {})",
                player_id, player_black, player_white
            );
            // 发送错误消息给未找到的玩家
            let _ = tx.send(ServerMessage::Error {
                code: 403,
                message: "You are not a player in this room".to_string(),
                hint: Some("You can only join as a spectator using watch_room".to_string()),
            });
            false
        }
    }

    /// Try to add a player to the room and return the result.
    /// Returns Ok(()) if successful, Err(message) if failed.
    async fn handle_try_add_player(
        &self,
        player_id: String,
        public_key: String,
        _elo: i32,
        tx: WsSessionTx,
    ) -> Result<(), String> {
        // 检查房间是否已满（2个玩家）
        let black_tx_set = self.black_tx.read().await.is_some();
        let white_tx_set = self.white_tx.read().await.is_some();

        if black_tx_set && white_tx_set {
            warn!("[TryAddPlayer] Room is full, rejecting player {}", player_id);
            // 发送错误消息给尝试加入的玩家
            let _ = tx.send(ServerMessage::Error {
                code: 403,
                message: "Room is full (maximum 2 players)".to_string(),
                hint: Some("This room already has 2 players".to_string()),
            });
            return Err("Room is full".to_string());
        }

        // 获取当前房间状态
        let mut state = self.state.write().await;
        let current_black = state.black_player.clone();
        let current_white = state.white_player.clone();

        // 检查玩家是否已经是房间的参与者
        let is_black = current_black.as_ref() == Some(&player_id);
        let is_white = current_white.as_ref() == Some(&player_id);

        // 如果玩家是房间的创建者（black），直接连接
        if is_black {
            *self.black_tx.write().await = Some(tx);
            info!("[TryAddPlayer] Black player {} connected", player_id);

            // 更新 public_key（可能已变化）
            state.black_public_key = Some(public_key);
            return Ok(());
        }

        // 如果玩家是预定的白方，直接连接
        if is_white {
            *self.white_tx.write().await = Some(tx);
            info!("[TryAddPlayer] White player {} connected", player_id);

            // 更新 public_key
            state.white_public_key = Some(public_key);
            return Ok(());
        }

        // 玩家不在房间中，但房间有位置 - 自动分配白色角色给加入者
        // 这是 create_room -> join_room 流程的处理方式
        if current_black.is_some() && current_white.is_none() {
            // 将玩家设置为白方
            state.white_player = Some(player_id.clone());
            state.white_public_key = Some(public_key);
            *self.white_tx.write().await = Some(tx);
            info!("[TryAddPlayer] Player {} assigned as WHITE (joined via JoinRoom)", player_id);
            return Ok(());
        }

        // 如果有位置但不是上述情况，返回错误
        warn!(
            "[TryAddPlayer] Player {} cannot join room: black={:?}, white={:?}",
            player_id, current_black, current_white
        );
        let _ = tx.send(ServerMessage::Error {
            code: 403,
            message: "Cannot join this room".to_string(),
            hint: Some("You are not invited to this room".to_string()),
        });
        Err("Cannot join room".to_string())
    }

    /// Handle game start - send game_start to both players and notify whose turn it is.
    async fn handle_start_game(&self) {
        // Set game_started and turn_started_at
        {
            let mut state = self.state.write().await;
            state.game_started = true;
            state.turn_started_at = chrono::Utc::now().timestamp_millis();
        }

        let state = self.state.read().await;

        let black_player = state.black_player.clone().unwrap_or_default();
        let white_player = state.white_player.clone().unwrap_or_default();
        let black_elo = state.black_elo;
        let white_elo = state.white_elo;
        let black_country = state.black_country.clone();
        let white_country = state.white_country.clone();
        let board = state.board.clone();
        let room_id = state.id.clone();

        let next_turn = if state.next_player == 1 { "black" } else { "white" };

        // Get rank names
        let black_rank = EloCalculator::get_rank(black_elo);
        let white_rank = EloCalculator::get_rank(white_elo);

        // Get nicknames from database if not in state
        let black_nickname = if let Some(nick) = &state.black_nickname {
            Some(nick.clone())
        } else {
            // Query database for nickname
            match self.db.get_nickname(&black_player).await {
                Ok(Some(nick)) => Some(nick),
                _ => None,
            }
        };
        let white_nickname = if let Some(nick) = &state.white_nickname {
            Some(nick.clone())
        } else {
            // Query database for nickname
            match self.db.get_nickname(&white_player).await {
                Ok(Some(nick)) => Some(nick),
                _ => None,
            }
        };

        let black_tx_available = self.black_tx.read().await.is_some();
        let white_tx_available = self.white_tx.read().await.is_some();

        info!(
            "[StartGame] Room {}: black_tx: {}, white_tx: {}",
            room_id, black_tx_available, white_tx_available
        );

        let move_number = board.iter().filter(|&&c| c != 0).count() as u32;
        let move_numbers: Vec<u32> = state.move_numbers.iter().map(|&n| n as u32).collect();

        // Send game_state to black player
        if let Some(black_tx) = &*self.black_tx.read().await {
            info!(
                "[StartGame] Sending to BLACK: room={}, black_player={}, white_player={}, opponent_id={}",
                room_id, black_player, white_player, white_player
            );
            let msg = ServerMessage::GameState {
                room_id: room_id.clone(),
                status: "in_progress".to_string(),
                board: board.clone(),
                your_color: "black".to_string(),
                opponent_id: white_player.clone(),
                opponent_elo: white_elo,
                opponent_country: white_country.clone(),
                opponent_nickname: white_nickname.clone(),
                opponent_rank_name: white_rank.name.to_string(),
                opponent_color: "white".to_string(),
                next_turn: Some(next_turn.to_string()),
                can_move: next_turn == "black",
                move_number,
                move_numbers: move_numbers.clone(),
                time_limit: Some(self.move_timeout_seconds as i32),
                remaining_time: Some(self.move_timeout_seconds as i32),
                winner: None,
                reason: None,
                winning_line: None,
                ad_bonus_available: Some(true),
                elo_before: None,
                base_change: None,
                bonus: None,
                elo_after: None,
            };
            let _ = black_tx.send(msg);
            info!("[StartGame] Sent game_state to black player");
        } else {
            warn!("[StartGame] No black_tx available!");
        }

        // Send game_state to white player
        if let Some(white_tx) = &*self.white_tx.read().await {
            info!(
                "[StartGame] Sending to WHITE: room={}, black_player={}, white_player={}, opponent_id={}",
                room_id, black_player, white_player, black_player
            );
            let msg = ServerMessage::GameState {
                room_id: room_id.clone(),
                status: "in_progress".to_string(),
                board: board.clone(),
                your_color: "white".to_string(),
                opponent_id: black_player.clone(),
                opponent_elo: black_elo,
                opponent_country: black_country.clone(),
                opponent_nickname: black_nickname.clone(),
                opponent_rank_name: black_rank.name.to_string(),
                opponent_color: "black".to_string(),
                next_turn: Some(next_turn.to_string()),
                can_move: next_turn == "white",
                move_number,
                move_numbers: move_numbers.clone(),
                time_limit: Some(self.move_timeout_seconds as i32),
                remaining_time: Some(self.move_timeout_seconds as i32),
                winner: None,
                reason: None,
                winning_line: None,
                ad_bonus_available: Some(true),
                elo_before: None,
                base_change: None,
                bonus: None,
                elo_after: None,
            };
            let _ = white_tx.send(msg);
            info!("[StartGame] Sent game_state to white player");
        } else {
            warn!("[StartGame] No white_tx available!");
        }

        // Notify the player whose turn it is
        if state.next_player == 1 {
            self.notify_your_turn(&state, &black_player).await;
        } else {
            self.notify_your_turn(&state, &white_player).await;
        }

        info!(
            "Game started in room {}: black={} (ELO {}), white={} (ELO {}), first turn={}",
            room_id, black_player, black_elo, white_player, white_elo, next_turn
        );

        if let Some(ref metrics) = self.metrics {
            metrics.inc_active_games().await;
            metrics.record_elo("black", black_elo).await;
            metrics.record_elo("white", white_elo).await;
        }
    }

    /// Notify a player that it's their turn.
    async fn notify_your_turn(&self, state: &crate::room::RoomState, player_id: &str) {
        let next_turn_str = if state.next_player == 1 { "black" } else { "white" };
        let your_color =
            if player_id == state.black_player.as_ref().unwrap_or(&String::new()).as_str() {
                "black"
            } else {
                "white"
            };

        // Calculate remaining time from turn_started_at
        let time_limit = self.move_timeout_seconds as i32;
        let remaining_time = if state.turn_started_at > 0 {
            let elapsed_ms = chrono::Utc::now().timestamp_millis() - state.turn_started_at;
            let elapsed_secs = elapsed_ms as f32 / 1000.0;
            (time_limit as f32 - elapsed_secs).max(0.0) as i32
        } else {
            time_limit
        };

        let move_numbers: Vec<u32> = state.move_numbers.iter().map(|&n| n as u32).collect();

        // Get player IDs for potential nickname lookup
        let black_player_id = state.black_player.clone().unwrap_or_default();
        let white_player_id = state.white_player.clone().unwrap_or_default();

        // Get opponent info
        let (opponent_id, opponent_elo, opponent_country, opponent_nickname, opponent_rank) =
            if your_color == "black" {
                (
                    white_player_id.clone(),
                    state.white_elo,
                    state.white_country.clone(),
                    state.white_nickname.clone(),
                    EloCalculator::get_rank(state.white_elo),
                )
            } else {
                (
                    black_player_id.clone(),
                    state.black_elo,
                    state.black_country.clone(),
                    state.black_nickname.clone(),
                    EloCalculator::get_rank(state.black_elo),
                )
            };

        // If nickname is None in state, try to get from database
        let opponent_nickname = if opponent_nickname.is_none() {
            info!(
                "[NotifyTurn] Nickname not in state, querying DB for opponent_id={}",
                opponent_id
            );
            match self.db.get_nickname(&opponent_id).await {
                Ok(Some(nick)) => {
                    info!("[NotifyTurn] Found nickname in DB: {} for player {}", nick, opponent_id);
                    Some(nick)
                },
                Ok(None) => {
                    info!("[NotifyTurn] No nickname in DB for player {}", opponent_id);
                    None
                },
                Err(e) => {
                    info!("[NotifyTurn] Error getting nickname: {:?}", e);
                    None
                },
            }
        } else {
            info!("[NotifyTurn] Nickname found in state: {:?}", opponent_nickname);
            opponent_nickname
        };

        let msg = ServerMessage::GameState {
            room_id: state.id.clone(),
            status: "in_progress".to_string(),
            board: state.board.clone(),
            your_color: your_color.to_string(),
            opponent_id,
            opponent_elo,
            opponent_country,
            opponent_nickname,
            opponent_rank_name: opponent_rank.name.to_string(),
            opponent_color: if your_color == "black" {
                "white".to_string()
            } else {
                "black".to_string()
            },
            next_turn: Some(next_turn_str.to_string()),
            can_move: true,
            move_number: state.move_number,
            move_numbers: move_numbers.clone(),
            time_limit: Some(time_limit),
            remaining_time: Some(remaining_time),
            winner: None,
            reason: None,
            winning_line: None,
            ad_bonus_available: Some(true),
            elo_before: None,
            base_change: None,
            bonus: None,
            elo_after: None,
        };

        if next_turn_str == "black" {
            if let Some(tx) = &*self.black_tx.read().await {
                let _ = tx.send(msg);
                info!(
                    "Notified black player it's their turn (time_limit={}s, remaining={}s)",
                    time_limit, remaining_time
                );
            } else if let Some(tx) = &*self.white_tx.read().await {
                let _ = tx.send(msg);
                info!(
                    "Notified white player it's their turn (time_limit={}s, remaining={}s)",
                    time_limit, remaining_time
                );
            }
        }
    }

    /// Handle get full game state request (for reconnect/resume).
    async fn handle_get_full_state(&self, player_id: &str) -> ServerMessage {
        let state = self.state.read().await;

        // Determine player's color and ELO
        let (your_color, your_elo, opponent_id, opponent_elo, opponent_country, opponent_nickname) =
            if Some(&player_id.to_string()) == state.black_player.as_ref() {
                (
                    "black".to_string(),
                    state.black_elo,
                    state.white_player.clone().unwrap_or_default(),
                    state.white_elo,
                    state.white_country.clone(),
                    state.white_nickname.clone(),
                )
            } else if Some(&player_id.to_string()) == state.white_player.as_ref() {
                (
                    "white".to_string(),
                    state.white_elo,
                    state.black_player.clone().unwrap_or_default(),
                    state.black_elo,
                    state.black_country.clone(),
                    state.black_nickname.clone(),
                )
            } else {
                // Player not found in this room
                return ServerMessage::Error {
                    code: 403,
                    message: "You are not in this room".to_string(),
                    hint: None,
                };
            };

        let move_numbers: Vec<u32> = state.move_numbers.iter().map(|&n| n as u32).collect();
        let opponent_rank = EloCalculator::get_rank(opponent_elo);

        // Get opponent nickname from DB if not in state
        let opponent_nickname = if opponent_nickname.is_none() {
            match self.db.get_nickname(&opponent_id).await {
                Ok(Some(nick)) => Some(nick),
                _ => None,
            }
        } else {
            opponent_nickname
        };

        // Check if game is over
        if state.game_over {
            let winner_str = state.winner.clone().unwrap_or_else(|| "draw".to_string());

            return ServerMessage::GameState {
                room_id: state.id.clone(),
                status: "game_over".to_string(),
                board: state.board.clone(),
                your_color: your_color.clone(),
                opponent_id,
                opponent_elo,
                opponent_country,
                opponent_nickname,
                opponent_rank_name: opponent_rank.name.to_string(),
                opponent_color: if your_color == "black" {
                    "white".to_string()
                } else {
                    "black".to_string()
                },
                next_turn: None,
                can_move: false,
                move_number: state.move_number,
                move_numbers,
                time_limit: None,
                remaining_time: None,
                winner: Some(winner_str),
                reason: Some("five_in_a_row".to_string()),
                winning_line: None,
                ad_bonus_available: Some(false),
                elo_before: Some(your_elo),
                base_change: Some(0),
                bonus: Some(0),
                elo_after: Some(your_elo),
            };
        }

        let next_turn = if state.next_player == 1 { "black" } else { "white" };
        let next_turn_str = next_turn.to_string();

        // Return unified game_state format for seamless resume
        ServerMessage::GameState {
            room_id: state.id.clone(),
            status: "in_progress".to_string(),
            board: state.board.clone(),
            your_color,
            opponent_id,
            opponent_elo,
            opponent_country,
            opponent_nickname,
            opponent_rank_name: opponent_rank.name.to_string(),
            opponent_color: if next_turn == "black" {
                "white".to_string()
            } else {
                "black".to_string()
            },
            next_turn: Some(next_turn_str),
            can_move: next_turn == "black" || next_turn == "white",
            move_number: state.move_number,
            move_numbers,
            time_limit: Some(self.move_timeout_seconds as i32),
            remaining_time: Some(self.move_timeout_seconds as i32),
            winner: None,
            reason: None,
            winning_line: None,
            ad_bonus_available: Some(true),
            elo_before: None,
            base_change: None,
            bonus: None,
            elo_after: None,
        }
    }

    /// Handle a spectator joining to watch the game.
    ///
    /// Sends the current game state to the spectator and adds them
    /// to the spectator list for future updates.
    async fn handle_add_spectator(&self, spectator_id: String, tx: WsSessionTx) {
        let state = self.state.read().await;

        let game_start_msg = ServerMessage::SpectatorGameStart {
            room_id: state.id.clone(),
            board: state.board.clone(),
            player_black: state.black_player.clone().unwrap_or_default(),
            player_white: state.white_player.clone().unwrap_or_default(),
            elo_black: state.black_elo,
            elo_white: state.white_elo,
            next_turn: if state.next_player == 1 {
                "black".to_string()
            } else {
                "white".to_string()
            },
            move_number: state.move_number,
            game_over: state.game_over,
            winner: state.winner.clone(),
        };
        drop(state);

        let _ = tx.send(game_start_msg);

        // 添加观战者
        let mut spectators = self.spectators.write().await;
        spectators.push((spectator_id.clone(), tx));
        let spectator_count = spectators.len();
        drop(spectators);

        info!("Spectator {} joined room {}", spectator_id, self.state.read().await.id);

        // 广播观战者加入消息
        let notify_msg = ServerMessage::SpectatorJoined {
            room_id: self.state.read().await.id.clone(),
            spectator_id,
            spectator_count,
        };
        self.broadcast_to_players_and_spectators(&notify_msg).await;
    }

    /// Handle a spectator disconnecting from the room.
    async fn handle_remove_spectator(&self, spectator_id: &str) {
        let mut spectators = self.spectators.write().await;
        let original_count = spectators.len();
        spectators.retain(|(id, _)| id != spectator_id);
        let new_count = spectators.len();
        drop(spectators);

        if new_count < original_count {
            info!("Spectator {} left room {}", spectator_id, self.state.read().await.id);

            let notify_msg = ServerMessage::SpectatorJoined {
                room_id: self.state.read().await.id.clone(),
                spectator_id: spectator_id.to_string(),
                spectator_count: new_count,
            };
            self.broadcast_to_players_and_spectators(&notify_msg).await;
        }
    }

    /// Handle a player making a move.
    ///
    /// Validates the move and updates the board if valid.
    /// Sends appropriate error messages if the move is invalid.
    async fn handle_make_move(&self, player_id: String, x: u8, y: u8) {
        let state = self.state.read().await;
        info!(
            "handle_make_move: player_id={}, x={}, y={}, next_player={}",
            player_id, x, y, state.next_player
        );

        // Determine which tx to use for sending error back
        let is_black = state.black_player.as_deref() == Some(player_id.as_str());
        let player_tx = if is_black {
            self.black_tx.read().await.clone()
        } else {
            self.white_tx.read().await.clone()
        };

        if state.game_over {
            let now = chrono::Utc::now().timestamp_millis();
            warn!(
                "[{}] Game {} is already over, rejecting move from {} (is_black={})",
                now, state.id, player_id, is_black
            );
            if let Some(tx) = player_tx {
                let _ = tx.send(ServerMessage::Error {
                    code: 403,
                    message: "Game is already over".to_string(),
                    hint: Some("The game has ended".to_string()),
                });
                info!(
                    "[{}] Sent 403 error via {} tx for player {}",
                    now,
                    if is_black { "black" } else { "white" },
                    player_id
                );
            } else {
                warn!(
                    "No tx available for player {} after game over (is_black={})",
                    player_id, is_black
                );
            }
            return;
        }

        let expected_player =
            if state.next_player == 1 { &state.black_player } else { &state.white_player };

        if expected_player.as_ref().map(|s| s.as_str()) != Some(player_id.as_str()) {
            warn!(
                "Player {} attempted to move out of turn (expected: {:?})",
                player_id, expected_player
            );
            if let Some(tx) = player_tx {
                let _ = tx.send(ServerMessage::Error {
                    code: 403,
                    message: "Not your turn".to_string(),
                    hint: Some("Wait for your opponent to move".to_string()),
                });
            }
            return;
        }

        // Check if this move arrived after the timeout (with 2s network buffer)
        let now_ms = chrono::Utc::now().timestamp_millis();
        let move_time_secs = if state.turn_started_at > 0 {
            (now_ms - state.turn_started_at) as f32 / 1000.0
        } else {
            0.0
        };
        let timeout_with_buffer = self.move_timeout_seconds as f32 + 2.0; // 2s network buffer
        if state.turn_started_at > 0 && move_time_secs > timeout_with_buffer {
            warn!(
                "Player {} move arrived {:.1}s after turn start, timeout is {}s (+2s buffer). Rejecting.",
                player_id, move_time_secs, self.move_timeout_seconds
            );
            // Don't reject here - the timeout checker will handle game over.
            // Just log it. The check_move_timeout will fire and end the game.
            if let Some(tx) = player_tx {
                let _ = tx.send(ServerMessage::Error {
                    code: 408,
                    message: "Move timeout - your time has expired".to_string(),
                    hint: Some("You ran out of time for this move".to_string()),
                });
            }
            return;
        }

        if x >= 15 || y >= 15 {
            warn!("Player {} made invalid move at {}, {}", player_id, x, y);
            if let Some(tx) = player_tx {
                let _ = tx.send(ServerMessage::Error {
                    code: 400,
                    message: format!("Invalid move coordinates: ({}, {})", x, y),
                    hint: Some("Coordinates must be between 0 and 14".to_string()),
                });
            }
            return;
        }

        let idx = (y as usize) * 15 + (x as usize);
        if state.board[idx] != 0 {
            warn!("Player {} attempted to move to occupied position", player_id);
            if let Some(tx) = player_tx {
                let _ = tx.send(ServerMessage::Error {
                    code: 400,
                    message: "Position is occupied".to_string(),
                    hint: Some("Choose an empty position".to_string()),
                });
            }
            return;
        }

        // 释放读锁，获取写锁
        // 注意：这里存在 TOCTOU 风险，需要在获取写锁后重新检查
        drop(state);
        let mut state = self.state.write().await;

        // 重新检查游戏是否已结束（防止 TOCTOU 竞态）
        if state.game_over {
            let now = chrono::Utc::now().timestamp_millis();
            warn!(
                "[{}] Game {} ended while player {} was attempting to move",
                now, state.id, player_id
            );
            // 获取 tx 发送错误（需要重新获取，因为锁已变化）
            let player_tx = if is_black {
                self.black_tx.read().await.clone()
            } else {
                self.white_tx.read().await.clone()
            };
            if let Some(tx) = player_tx {
                let _ = tx.send(ServerMessage::Error {
                    code: 403,
                    message: "Game is already over".to_string(),
                    hint: Some("The game has ended".to_string()),
                });
            }
            return;
        }

        // 重新检查是否轮到该玩家（防止对手超时后抢先落子）
        let expected_player =
            if state.next_player == 1 { &state.black_player } else { &state.white_player };
        if expected_player.as_ref().map(|s| s.as_str()) != Some(player_id.as_str()) {
            warn!("Player {} attempted to move out of turn after lock acquisition", player_id);
            let player_tx = if is_black {
                self.black_tx.read().await.clone()
            } else {
                self.white_tx.read().await.clone()
            };
            if let Some(tx) = player_tx {
                let _ = tx.send(ServerMessage::Error {
                    code: 403,
                    message: "Not your turn".to_string(),
                    hint: Some("Wait for your opponent to move".to_string()),
                });
            }
            return;
        }

        let mover_color = if is_black { "black" } else { "white" };
        let mover_id =
            if is_black { state.black_player.clone() } else { state.white_player.clone() };

        // Record move time and reset timer for next player
        state.move_times.push(move_time_secs);
        state.turn_started_at = chrono::Utc::now().timestamp_millis();

        state.board[idx] = state.next_player;
        state.move_numbers[idx] = state.move_number as u16 + 1;
        state.move_number += 1;
        state.last_move = Some((x, y));
        state.next_player = if state.next_player == 1 { 2 } else { 1 };
        let is_draw = state.move_number >= 225;
        let winner = state.check_winner();

        let mover_color_str = if is_black { "black" } else { "white" };
        let mover_id_str = if is_black {
            state.black_player.clone().unwrap_or_default()
        } else {
            state.white_player.clone().unwrap_or_default()
        };

        let board = state.board.clone();
        let move_number = state.move_number;
        let room_id = state.id.clone();
        let next_turn = if state.next_player == 1 { "black" } else { "white" };
        let _next_turn_for_check = next_turn.to_string();
        let time_limit = self.move_timeout_seconds as u32;
        let move_numbers: Vec<u32> = state.move_numbers.iter().map(|&n| n as u32).collect();

        // Get opponent info for game_state
        let (opponent_id, opponent_elo, opponent_country, opponent_nickname, opponent_rank) =
            if is_black {
                (
                    state.white_player.clone().unwrap_or_default(),
                    state.white_elo,
                    state.white_country.clone(),
                    state.white_nickname.clone(),
                    EloCalculator::get_rank(state.white_elo),
                )
            } else {
                (
                    state.black_player.clone().unwrap_or_default(),
                    state.black_elo,
                    state.black_country.clone(),
                    state.black_nickname.clone(),
                    EloCalculator::get_rank(state.black_elo),
                )
            };

        // Store opponent_id for potential nickname lookup after state is dropped
        let opponent_id_for_nickname = opponent_id.clone();

        drop(state);

        // If nickname is None in state, try to get from database
        let opponent_nickname = if opponent_nickname.is_none() {
            info!(
                "[MakeMove] Nickname not in state, querying DB for opponent_id={}",
                opponent_id_for_nickname
            );
            match self.db.get_nickname(&opponent_id_for_nickname).await {
                Ok(Some(nick)) => {
                    info!(
                        "[MakeMove] Found nickname in DB: {} for player {}",
                        nick, opponent_id_for_nickname
                    );
                    Some(nick)
                },
                Ok(None) => {
                    info!("[MakeMove] No nickname in DB for player {}", opponent_id_for_nickname);
                    None
                },
                Err(e) => {
                    info!("[MakeMove] Error getting nickname: {:?}", e);
                    None
                },
            }
        } else {
            info!("[MakeMove] Nickname found in state: {:?}", opponent_nickname);
            opponent_nickname
        };

        info!(
            "[MakeMove] Player {} ({}) moved to ({}, {}), move_time={:.1}s, next_turn: {}",
            mover_id_str, mover_color_str, x, y, move_time_secs, next_turn
        );

        let time_limit_i32 = time_limit as i32;
        let winner_str =
            winner.map(|w| if w == 1 { "black".to_string() } else { "white".to_string() });

        // Save opponent_id for logging before moving into message
        let opponent_id_for_log = opponent_id.clone();

        // ========== UNIFIED GAME STATE PROTOCOL ==========
        // Send game_state to the opponent
        let opponent_msg = ServerMessage::GameState {
            room_id: room_id.clone(),
            status: winner
                .map(|_| "game_over".to_string())
                .unwrap_or_else(|| "in_progress".to_string()),
            board: board.clone(),
            your_color: if is_black { "white".to_string() } else { "black".to_string() },
            opponent_id,
            opponent_elo,
            opponent_country,
            opponent_nickname,
            opponent_rank_name: opponent_rank.name.to_string(),
            opponent_color: mover_color_str.to_string(),
            next_turn: winner.map(|_| None).unwrap_or_else(|| Some(next_turn.to_string())),
            can_move: winner.is_none(),
            move_number,
            move_numbers: move_numbers.clone(),
            time_limit: Some(time_limit_i32),
            remaining_time: if winner.is_none() { Some(time_limit_i32) } else { None },
            winner: winner_str,
            reason: winner.map(|_| "five_in_a_row".to_string()),
            winning_line: None,
            ad_bonus_available: Some(true),
            elo_before: None,
            base_change: None,
            bonus: None,
            elo_after: None,
        };

        let white_tx_available = self.white_tx.read().await.is_some();
        let black_tx_available = self.black_tx.read().await.is_some();

        info!("[MakeMove] black_tx: {}, white_tx: {}", black_tx_available, white_tx_available);
        if is_black {
            // Black moved, send to white
            info!(
                "[MakeMove] BLACK moved, sending to WHITE: room={}, mover=black, opponent_id={}",
                room_id, opponent_id_for_log
            );
            if let Some(white_tx) = &*self.white_tx.read().await {
                let _ = white_tx.send(opponent_msg.clone());
                info!("[MakeMove] Sent game_state to white");
            } else {
                warn!("[MakeMove] No white_tx to send game_state!");
            }
        } else {
            // White moved, send to black
            info!(
                "[MakeMove] WHITE moved, sending to BLACK: room={}, mover=white, opponent_id={}",
                room_id, opponent_id_for_log
            );
            if let Some(black_tx) = &*self.black_tx.read().await {
                let _ = black_tx.send(opponent_msg.clone());
                info!("[MakeMove] Sent game_state to black");
            } else {
                warn!("[MakeMove] No black_tx to send game_state!");
            }
        }

        // Handle game over or notify next player
        if let Some(w) = winner {
            let mut state = self.state.write().await;
            state.game_over = true;
            let winner_id =
                if w == 1 { state.black_player.clone() } else { state.white_player.clone() };
            let winner_id = winner_id.unwrap_or_else(|| {
                warn!("No winner player set when game ends");
                String::new()
            });
            drop(state);
            self.handle_game_over(winner_id, "five_in_a_row".to_string()).await;
        } else if is_draw {
            let mut state = self.state.write().await;
            state.game_over = true;
            drop(state);
            self.handle_game_over(String::new(), "draw".to_string()).await;
        } else {
            // Notify the next player it's their turn (with time_limit and remaining_time)
            let remaining_time = time_limit_i32; // Fresh turn, full time
            let next_player_is_black = next_turn == "black";

            // Acquire state for the else block
            let state = self.state.read().await;

            // Get opponent info for next player
            let (opponent_id, opponent_elo, opponent_country, opponent_nickname, opponent_rank) =
                if next_player_is_black {
                    // 下一个是黑方，对手是白方
                    (
                        state.white_player.clone().unwrap_or_default(),
                        state.white_elo,
                        state.white_country.clone(),
                        state.white_nickname.clone(),
                        EloCalculator::get_rank(state.white_elo),
                    )
                } else {
                    // 下一个是白方，对手是黑方
                    (
                        state.black_player.clone().unwrap_or_default(),
                        state.black_elo,
                        state.black_country.clone(),
                        state.black_nickname.clone(),
                        EloCalculator::get_rank(state.black_elo),
                    )
                };

            // Save for logging before moving into message
            let opponent_id_for_log = opponent_id.clone();

            let your_turn_msg = ServerMessage::GameState {
                room_id: room_id.clone(),
                status: "in_progress".to_string(),
                board: board.clone(),
                your_color: if next_player_is_black {
                    "black".to_string()
                } else {
                    "white".to_string()
                },
                opponent_id,
                opponent_elo,
                opponent_country,
                opponent_nickname,
                opponent_rank_name: opponent_rank.name.to_string(),
                opponent_color: if next_player_is_black {
                    "white".to_string()
                } else {
                    "black".to_string()
                },
                next_turn: Some(next_turn.to_string()),
                can_move: true,
                move_number,
                move_numbers: move_numbers.clone(),
                time_limit: Some(time_limit_i32),
                remaining_time: Some(remaining_time),
                winner: None,
                reason: None,
                winning_line: None,
                ad_bonus_available: Some(true),
                elo_before: None,
                base_change: None,
                bonus: None,
                elo_after: None,
            };

            if next_player_is_black {
                info!(
                    "[NotifyTurn] Sending to BLACK: room={}, next_player=black, opponent_id={}",
                    room_id, opponent_id_for_log
                );
                if let Some(black_tx) = &*self.black_tx.read().await {
                    let _ = black_tx.send(your_turn_msg);
                }
            } else if let Some(white_tx) = &*self.white_tx.read().await {
                info!(
                    "[NotifyTurn] Sending to WHITE: room={}, next_player=white, opponent_id={}",
                    room_id, opponent_id_for_log
                );
                let _ = white_tx.send(your_turn_msg);
            }
        }

        info!(
            "Player {} ({}) made move {} at ({}, {}), took {:.1}s",
            mover_id.unwrap_or_default(),
            mover_color,
            move_number,
            x,
            y,
            move_time_secs
        );
    }

    /// Handle a player resigning from the game.
    ///
    /// The other player is declared the winner.
    async fn handle_resign(&self, player_id: String) {
        let state = self.state.read().await;

        if state.game_over {
            return;
        }

        let winner = if Some(&player_id) == state.black_player.as_ref() {
            state.white_player.clone()
        } else if Some(&player_id) == state.white_player.as_ref() {
            state.black_player.clone()
        } else {
            warn!("Player {} attempted to resign but is not in room", player_id);
            return;
        };

        drop(state);
        let mut state = self.state.write().await;
        state.game_over = true;
        let winner_id = winner.unwrap_or_else(|| {
            warn!("No opponent found when player resigns");
            String::new()
        });
        state.winner = Some(winner_id.clone());
        drop(state);

        self.handle_game_over(winner_id, "resignation".to_string()).await;
    }

    /// Query whose turn it is.
    ///
    /// Returns a TurnInfo message indicating the next player and
    /// whether the requesting player can move.
    async fn handle_query_turn(&self, player_id: String) -> ServerMessage {
        let state = self.state.read().await;

        let is_my_turn = match state.next_player {
            1 => Some(&player_id) == state.black_player.as_ref(),
            2 => Some(&player_id) == state.white_player.as_ref(),
            _ => false,
        };

        ServerMessage::TurnInfo {
            room_id: state.id.clone(),
            next_player: if state.next_player == 1 { "black".into() } else { "white".into() },
            can_move: is_my_turn && !state.game_over,
        }
    }

    /// Handle query for room info (used by rooms_list API)
    async fn handle_query_room_info(&self) -> Option<RoomListInfo> {
        let state = self.state.read().await;
        if state.game_over {
            return None;
        }

        Some(RoomListInfo {
            room_id: state.id.clone(),
            player_black: state.black_player.clone().unwrap_or_default(),
            player_white: state.white_player.clone().unwrap_or_default(),
            elo_black: state.black_elo,
            elo_white: state.white_elo,
            move_number: state.move_number,
            game_over: state.game_over,
            spectator_count: self.spectators.read().await.len(),
        })
    }

    /// Handle query for room details (used by room detail API)
    async fn handle_query_room_detail(&self) -> Option<RoomDetailInfo> {
        let state = self.state.read().await;

        Some(RoomDetailInfo {
            room_id: state.id.clone(),
            rules: state._rules.name.clone(),
            player_black: state.black_player.clone().unwrap_or_default(),
            player_white: state.white_player.clone().unwrap_or_default(),
            elo_black: state.black_elo,
            elo_white: state.white_elo,
            next_turn: if state.next_player == 1 {
                "black".to_string()
            } else {
                "white".to_string()
            },
            move_number: state.move_number,
            game_over: state.game_over,
            winner: state.winner.clone(),
            board: state.board.clone(),
            last_move: state.last_move,
            spectator_count: self.spectators.read().await.len(),
            created_at: chrono::Utc::now().to_rfc3339(),
        })
    }

    /// Handle game over - calculate ELO changes and persist results.
    ///
    /// Updates player statistics in the database, saves game records,
    /// and broadcasts the game over message to all participants.
    async fn handle_game_over(&self, winner: String, reason: String) {
        let start_time = std::time::Instant::now();
        let state = self.state.read().await;

        let (white_elo_change, black_elo_change) = if winner.is_empty() {
            (0, 0)
        } else {
            let winner_is_white = Some(&winner) == state.white_player.as_ref();
            if winner_is_white {
                let (w_change, l_change) = EloCalculator::calculate_new_ratings(
                    state.white_elo as f64,
                    state.black_elo as f64,
                    1.0,
                    0.0,
                );
                (w_change, l_change)
            } else {
                let (w_change, l_change) = EloCalculator::calculate_new_ratings(
                    state.black_elo as f64,
                    state.white_elo as f64,
                    1.0,
                    0.0,
                );
                (l_change, w_change) // 修正：黑方赢，所以 w_change 给 black_elo_change，l_change 给 white_elo_change
            }
        };

        let new_white_elo = state.white_elo + white_elo_change;
        let new_black_elo = state.black_elo + black_elo_change;
        let black_player = state.black_player.clone();
        let white_player = state.white_player.clone();
        let room_id = state.id.clone();
        let winner_clone = winner.clone();
        let outcome = if winner.is_empty() { "draw".to_string() } else { "win".to_string() };
        let db = self.db.clone();
        // 在 drop(state) 之前获取需要的数据
        let rules_str = state._rules.as_str().to_string();
        let move_count = state.move_number;
        let board_clone = state.board.clone();
        let last_move_clone = state.last_move;
        let white_elo = state.white_elo;
        let black_elo = state.black_elo;
        drop(state);

        // 保存游戏结果到 Redis (同步等待完成，确保玩家可以立即领取广告奖励)
        let outcome_for_redis = GameOutcome {
            player_black: black_player.clone().unwrap_or_default(),
            player_white: white_player.clone().unwrap_or_default(),
            winner: if winner.is_empty() { None } else { Some(winner.clone()) },
            outcome: outcome.clone(),
            elo_change_black: black_elo_change,
            elo_change_white: white_elo_change,
            ad_bonus_claimed_by: vec![],
        };

        self.save_game_to_redis_sync(&outcome_for_redis, &room_id, &black_player, &white_player)
            .await;

        // 更新数据库
        let db_clone = db.clone();
        let room_id_for_record = room_id.clone();
        let rules_str_for_record = rules_str;
        let move_count_for_record = move_count;
        let outcome_for_record = outcome;
        let winner_clone_for_record = winner_clone;
        let black_player_id = black_player.clone().unwrap_or_default();
        let white_player_id = white_player.clone().unwrap_or_default();
        let white_player_ref = white_player.clone();
        tokio::spawn(async move {
            if !winner_clone_for_record.is_empty() {
                // 确保玩家ID有效才更新数据库
                let black_id =
                    if black_player_id.is_empty() { None } else { Some(black_player_id.as_str()) };
                let white_id =
                    if white_player_id.is_empty() { None } else { Some(white_player_id.as_str()) };

                if let (Some(black_id), Some(white_id)) = (black_id, white_id) {
                    let winner_is_white =
                        Some(&winner_clone_for_record) == white_player_ref.as_ref();
                    if winner_is_white {
                        let _ = db_clone
                            .update_stats(white_id, crate::db::GameResult::Win, white_elo_change)
                            .await;
                        let _ = db_clone
                            .update_stats(black_id, crate::db::GameResult::Loss, black_elo_change)
                            .await;
                    } else {
                        let _ = db_clone
                            .update_stats(black_id, crate::db::GameResult::Win, black_elo_change)
                            .await;
                        let _ = db_clone
                            .update_stats(white_id, crate::db::GameResult::Loss, white_elo_change)
                            .await;
                    }
                } else {
                    warn!(
                        "Cannot update stats: player IDs not set (black={}, white={})",
                        black_player_id, white_player_id
                    );
                }
            }
            // 持久化游戏记录到数据库
            let _ = db_clone
                .save_game_record(
                    &room_id_for_record,
                    &black_player_id,
                    &white_player_id,
                    if winner_clone_for_record.is_empty() {
                        None
                    } else {
                        Some(winner_clone_for_record.as_str())
                    },
                    &outcome_for_record,
                    black_elo_change,
                    white_elo_change,
                    &rules_str_for_record,
                    move_count_for_record as i32,
                    &[],
                )
                .await;
        });

        // 准备游戏结束消息的公共字段
        let winner_str = if winner.is_empty() { "draw".to_string() } else { winner.clone() };
        let ad_bonus_available = !winner.is_empty();

        // 分别向黑白双方发送游戏结束消息（使用统一的 GameState）
        // 获取 move_numbers
        let move_numbers: Vec<u32> =
            self.state.read().await.move_numbers.iter().map(|&n| n as u32).collect();
        let move_number = move_numbers.iter().filter(|&&n| n != 0).count() as u32;

        // 获取胜利连线坐标
        let winning_line_coords = if winner.is_empty() {
            None
        } else {
            last_move_clone.and_then(|(lx, ly)| {
                let player = board_clone[(ly as usize) * 15 + (lx as usize)];
                if player == 0 {
                    None
                } else {
                    Board::find_winning_line_from_board(&board_clone, lx, ly, player)
                        .map(|wl| vec![wl.start.0, wl.start.1, wl.end.0, wl.end.1])
                }
            })
        };

        // Get opponent nicknames from DB
        let white_nickname =
            match self.db.get_nickname(&white_player.clone().unwrap_or_default()).await {
                Ok(Some(nick)) => Some(nick),
                _ => None,
            };
        let black_nickname =
            match self.db.get_nickname(&black_player.clone().unwrap_or_default()).await {
                Ok(Some(nick)) => Some(nick),
                _ => None,
            };

        // 黑方消息
        if let Some(black_tx) = &*self.black_tx.read().await {
            let black_msg = ServerMessage::GameState {
                room_id: room_id.clone(),
                status: "game_over".to_string(),
                board: board_clone.clone(),
                your_color: "black".to_string(),
                opponent_id: white_player.clone().unwrap_or_default(),
                opponent_elo: white_elo as i32,
                opponent_country: None,
                opponent_nickname: white_nickname.clone(),
                opponent_rank_name: EloCalculator::get_rank(white_elo as i32).name.to_string(),
                opponent_color: "white".to_string(),
                next_turn: None,
                can_move: false,
                move_number,
                move_numbers: move_numbers.clone(),
                time_limit: None,
                remaining_time: None,
                winner: Some(winner_str.clone()),
                reason: Some(reason.clone()),
                winning_line: winning_line_coords.clone(),
                ad_bonus_available: Some(ad_bonus_available),
                elo_before: Some(black_elo),
                base_change: Some(black_elo_change),
                bonus: Some(0),
                elo_after: Some(new_black_elo),
            };
            let _ = black_tx.send(black_msg);
        }
        // 白方消息
        if let Some(white_tx) = &*self.white_tx.read().await {
            let white_msg = ServerMessage::GameState {
                room_id: room_id.clone(),
                status: "game_over".to_string(),
                board: board_clone.clone(),
                your_color: "white".to_string(),
                opponent_id: black_player.clone().unwrap_or_default(),
                opponent_elo: black_elo,
                opponent_country: None,
                opponent_nickname: black_nickname.clone(),
                opponent_rank_name: EloCalculator::get_rank(black_elo).name.to_string(),
                opponent_color: "black".to_string(),
                next_turn: None,
                can_move: false,
                move_number,
                move_numbers: move_numbers.clone(),
                time_limit: None,
                remaining_time: None,
                winner: Some(winner_str.clone()),
                reason: Some(reason.clone()),
                winning_line: winning_line_coords,
                ad_bonus_available: Some(ad_bonus_available),
                elo_before: Some(white_elo),
                base_change: Some(white_elo_change),
                bonus: Some(0),
                elo_after: Some(new_white_elo),
            };
            let _ = white_tx.send(white_msg);
        }

        // 分别向黑白双方发送游戏结束消息（使用统一的 GameState）
        // 获取 move_numbers
        let move_numbers: Vec<u32> =
            self.state.read().await.move_numbers.iter().map(|&n| n as u32).collect();

        // Get opponent nicknames from DB
        let white_nickname2 =
            match self.db.get_nickname(&white_player.clone().unwrap_or_default()).await {
                Ok(Some(nick)) => Some(nick),
                _ => None,
            };
        let black_nickname2 =
            match self.db.get_nickname(&black_player.clone().unwrap_or_default()).await {
                Ok(Some(nick)) => Some(nick),
                _ => None,
            };

        // 获取胜利连线坐标
        let winning_line_coords = if winner.is_empty() {
            None
        } else {
            last_move_clone.and_then(|(lx, ly)| {
                let player = board_clone[(ly as usize) * 15 + (lx as usize)];
                if player == 0 {
                    None
                } else {
                    Board::find_winning_line_from_board(&board_clone, lx, ly, player)
                        .map(|wl| vec![wl.start.0, wl.start.1, wl.end.0, wl.end.1])
                }
            })
        };

        // 黑方消息
        if let Some(black_tx) = &*self.black_tx.read().await {
            let black_msg = ServerMessage::GameState {
                room_id: room_id.clone(),
                status: "game_over".to_string(),
                board: board_clone.clone(),
                your_color: "black".to_string(),
                opponent_id: white_player.clone().unwrap_or_default(),
                opponent_elo: white_elo as i32,
                opponent_country: None,
                opponent_nickname: white_nickname2.clone(),
                opponent_rank_name: EloCalculator::get_rank(white_elo as i32).name.to_string(),
                opponent_color: "white".to_string(),
                next_turn: None,
                can_move: false,
                move_number,
                move_numbers: move_numbers.clone(),
                time_limit: None,
                remaining_time: None,
                winner: Some(winner_str.clone()),
                reason: Some(reason.clone()),
                winning_line: winning_line_coords.clone(),
                ad_bonus_available: Some(ad_bonus_available),
                elo_before: Some(black_elo),
                base_change: Some(black_elo_change),
                bonus: Some(0),
                elo_after: Some(new_black_elo),
            };
            let _ = black_tx.send(black_msg);
        }
        // 白方消息
        if let Some(white_tx) = &*self.white_tx.read().await {
            let white_msg = ServerMessage::GameState {
                room_id: room_id.clone(),
                status: "game_over".to_string(),
                board: board_clone.clone(),
                your_color: "white".to_string(),
                opponent_id: black_player.clone().unwrap_or_default(),
                opponent_elo: black_elo,
                opponent_country: None,
                opponent_nickname: black_nickname2.clone(),
                opponent_rank_name: EloCalculator::get_rank(black_elo).name.to_string(),
                opponent_color: "black".to_string(),
                next_turn: None,
                can_move: false,
                move_number,
                move_numbers: move_numbers.clone(),
                time_limit: None,
                remaining_time: None,
                winner: Some(winner_str.clone()),
                reason: Some(reason.clone()),
                winning_line: winning_line_coords,
                ad_bonus_available: Some(ad_bonus_available),
                elo_before: Some(white_elo),
                base_change: Some(white_elo_change),
                bonus: Some(0),
                elo_after: Some(new_white_elo),
            };
            let _ = white_tx.send(white_msg);
        }

        self.broadcast_spectator_game_over(
            &winner_str,
            &reason,
            new_black_elo,
            new_white_elo,
            &board_clone,
            last_move_clone,
        )
        .await;

        info!(
            "Game {} ended, winner: {}, cleanup in {}s",
            room_id, winner, self.cleanup_delay_seconds
        );

        if let Some(ref metrics) = self.metrics {
            metrics.dec_active_games().await;
            metrics.inc_completed_games(&winner_str).await;

            let duration = start_time.elapsed().as_secs_f64();
            let move_count = self.state.read().await.move_number;
            metrics.record_game_completed(duration, move_count).await;
        }

        // 延迟清理房间（玩家有时间为广告奖励做准备）
        // 注意：Redis 中的游戏结果（gomoku:outcome:*）会被保留用于广告奖励
        // 但游戏状态（gomoku:game:*）会被清理
        let rooms = self.rooms.clone();
        let redis = self.redis.clone();
        let room_id_for_cleanup = room_id.clone();
        let cleanup_delay = self.cleanup_delay_seconds;
        tokio::spawn(async move {
            tokio::time::sleep(tokio::time::Duration::from_secs(cleanup_delay)).await;
            rooms.remove(&room_id_for_cleanup);

            if let Some(ref redis_svc) = redis {
                if let Err(e) = redis_svc.lock().await.delete_game_state(&room_id_for_cleanup).await
                {
                    warn!(
                        "Failed to delete game state from Redis for room {}: {}",
                        room_id_for_cleanup, e
                    );
                } else {
                    info!("Cleaned up Redis game state for room {}", room_id_for_cleanup);
                }
            }

            info!(
                "Room {} removed from registry (game outcome preserved in Redis for ad bonus)",
                room_id_for_cleanup
            );
        });
    }

    /// Broadcast the current game state to all participants.
    ///
    /// Sends the GameState message to black player, white player, and all spectators.
    async fn broadcast_game_state(&self) {
        let state = self.state.read().await;

        // Determine game status based on game_over flag
        let status = if state.game_over {
            "game_over".to_string()
        } else if state.black_player.is_some() && state.white_player.is_some() {
            "in_progress".to_string()
        } else {
            "waiting".to_string()
        };

        // Get move numbers
        let move_numbers: Vec<u32> = state.move_numbers.iter().map(|&n| n as u32).collect();
        let move_number = move_numbers.iter().filter(|&&n| n != 0).count() as u32;

        // Get opponent info for black player
        let black_opponent_id = state.white_player.clone().unwrap_or_default();
        let black_opponent_elo = state.white_elo as i32;
        let black_rank_name = EloCalculator::get_rank(state.white_elo as i32).name.to_string();

        // Get opponent info for white player
        let white_opponent_id = state.black_player.clone().unwrap_or_default();
        let white_opponent_elo = state.black_elo as i32;
        let white_rank_name = EloCalculator::get_rank(state.black_elo as i32).name.to_string();

        // Get opponent nicknames from DB
        let black_opponent_nickname = match self.db.get_nickname(&black_opponent_id).await {
            Ok(Some(nick)) => Some(nick),
            _ => None,
        };
        let white_opponent_nickname = match self.db.get_nickname(&white_opponent_id).await {
            Ok(Some(nick)) => Some(nick),
            _ => None,
        };

        // Determine next turn and can_move for black player
        let next_turn_for_black = if state.game_over {
            None
        } else {
            Some(match state.next_player {
                1 => "black".to_string(),
                2 => "white".to_string(),
                _ => "black".to_string(),
            })
        };
        let can_move_for_black = !state.game_over && state.next_player == 1;

        // Determine next turn and can_move for white player
        let next_turn_for_white = if state.game_over {
            None
        } else {
            Some(match state.next_player {
                1 => "black".to_string(),
                2 => "white".to_string(),
                _ => "black".to_string(),
            })
        };
        let can_move_for_white = !state.game_over && state.next_player == 2;

        // Get winner string for ad_bonus_available check
        let winner_str = state.winner.as_deref().unwrap_or_default();

        // Get last move for winning line calculation
        let winning_line_coords = state.last_move.and_then(|(lx, ly)| {
            let player = state.board[(ly as usize) * 15 + (lx as usize)];
            if player == 0 {
                None
            } else {
                Board::find_winning_line_from_board(&state.board, lx, ly, player)
                    .map(|wl| vec![wl.start.0, wl.start.1, wl.end.0, wl.end.1])
            }
        });

        // Create message for black player
        let black_msg = ServerMessage::GameState {
            room_id: state.id.clone(),
            status: status.clone(),
            board: state.board.clone(),
            your_color: "black".to_string(),
            opponent_id: black_opponent_id,
            opponent_elo: black_opponent_elo,
            opponent_country: None,
            opponent_nickname: black_opponent_nickname,
            opponent_rank_name: black_rank_name,
            opponent_color: "white".to_string(),
            next_turn: next_turn_for_black,
            can_move: can_move_for_black,
            move_number,
            move_numbers: move_numbers.clone(),
            time_limit: None,
            remaining_time: None,
            winner: state.winner.clone(),
            reason: None,
            winning_line: winning_line_coords.clone(),
            ad_bonus_available: Some(!winner_str.is_empty()),
            elo_before: None,
            base_change: None,
            bonus: None,
            elo_after: None,
        };

        // Create message for white player
        let white_msg = ServerMessage::GameState {
            room_id: state.id.clone(),
            status: status.clone(),
            board: state.board.clone(),
            your_color: "white".to_string(),
            opponent_id: white_opponent_id,
            opponent_elo: white_opponent_elo,
            opponent_country: None,
            opponent_nickname: white_opponent_nickname,
            opponent_rank_name: white_rank_name,
            opponent_color: "black".to_string(),
            next_turn: next_turn_for_white,
            can_move: can_move_for_white,
            move_number,
            move_numbers: move_numbers.clone(),
            time_limit: None,
            remaining_time: None,
            winner: state.winner.clone(),
            reason: None,
            winning_line: winning_line_coords.clone(),
            ad_bonus_available: Some(!winner_str.is_empty()),
            elo_before: None,
            base_change: None,
            bonus: None,
            elo_after: None,
        };

        let black_player = state.black_player.clone();
        let white_player = state.white_player.clone();
        drop(state);

        debug!("Broadcasting game_state: black={:?}, white={:?}", black_player, white_player);

        // Clone messages for spectators before sending to players
        let black_msg_for_spectators = black_msg.clone();
        let _white_msg_for_spectators = white_msg.clone();

        // 发送给黑方
        if let Some(black_tx) = &*self.black_tx.read().await {
            let _ = black_tx.send(black_msg);
        }

        // 发送给白方
        if let Some(white_tx) = &*self.white_tx.read().await {
            let _ = white_tx.send(white_msg);
        }

        // 发送给观战者 - black player view
        let spectators = self.spectators.read().await;
        for (_, tx) in spectators.iter() {
            let _ = tx.send(black_msg_for_spectators.clone());
        }
    }

    /// Broadcast a message to all players and spectators.
    ///
    /// Logs the broadcast operation and handles send failures gracefully.
    async fn broadcast_to_players_and_spectators(&self, msg: &ServerMessage) {
        let msg_type = match msg {
            ServerMessage::MoveOk { .. } => "MoveOk",
            ServerMessage::GameState { status, .. } => status.as_str(),
            ServerMessage::SpectatorJoined { .. } => "SpectatorJoined",
            ServerMessage::SpectatorGameOver { .. } => "SpectatorGameOver",
            _ => "Other",
        };

        let state = self.state.read().await;
        let black_player = state.black_player.clone();
        let white_player = state.white_player.clone();
        let black_tx_set = self.black_tx.read().await.is_some();
        let white_tx_set = self.white_tx.read().await.is_some();
        drop(state);

        debug!(
            "Broadcasting {} to players: black={:?}, white={:?}, black_tx_set={}, white_tx_set={}",
            msg_type, black_player, white_player, black_tx_set, white_tx_set
        );

        // 发送给黑方
        if let Some(black_tx) = &*self.black_tx.read().await {
            if black_tx.send(msg.clone()).is_err() {
                warn!("Failed to send message to black player");
            } else {
                debug!("Successfully sent {} to black player", msg_type);
            }
        } else {
            debug!("No black player tx set, skipping");
        }

        // 发送给白方
        if let Some(white_tx) = &*self.white_tx.read().await {
            if white_tx.send(msg.clone()).is_err() {
                warn!("Failed to send message to white player");
            } else {
                debug!("Successfully sent {} to white player", msg_type);
            }
        } else {
            debug!("No white player tx set, skipping");
        }

        // 发送给观战者
        let spectators = self.spectators.read().await;
        for (_, tx) in spectators.iter() {
            if tx.send(msg.clone()).is_err() {
                warn!("Failed to send message to spectator");
            }
        }
    }

    /// Broadcast game over message to spectators only.
    async fn broadcast_spectator_game_over(
        &self,
        winner: &str,
        reason: &str,
        new_elo_black: i32,
        new_elo_white: i32,
        board: &[u8],
        last_move: Option<(u8, u8)>,
    ) {
        // 获取胜利连线
        let winning_line = if winner.is_empty() {
            None
        } else {
            // 使用 Board::find_winning_line_from_board 替代 get_winning_line
            last_move.and_then(|(lx, ly)| {
                let player = board[(ly as usize) * 15 + (lx as usize)];
                if player == 0 {
                    None
                } else {
                    Board::find_winning_line_from_board(board, lx, ly, player)
                        .map(|wl| vec![wl.start.0, wl.start.1, wl.end.0, wl.end.1])
                }
            })
        };

        let msg = ServerMessage::SpectatorGameOver {
            room_id: self.state.read().await.id.clone(),
            winner: winner.to_string(),
            reason: reason.to_string(),
            final_board: board.to_vec(),
            winning_line,
            new_elo_black,
            new_elo_white,
        };

        let spectators = self.spectators.read().await;
        for (_, tx) in spectators.iter() {
            if tx.send(msg.clone()).is_err() {
                warn!("Failed to send SpectatorGameOver to spectator");
            }
        }
    }

    /// Check if the current player has exceeded the move time limit.
    ///
    /// Called periodically (every 500ms) from the run loop.
    /// If a timeout is detected, the opponent wins automatically.
    async fn check_move_timeout(&self) {
        let state = self.state.read().await;

        // Only check if game is active and started
        if state.game_over || !state.game_started || state.turn_started_at == 0 {
            return;
        }

        let now_ms = chrono::Utc::now().timestamp_millis();
        let elapsed_ms = now_ms - state.turn_started_at;
        let elapsed_secs = elapsed_ms as f64 / 1000.0;
        let timeout_secs = self.move_timeout_seconds as f64;

        if elapsed_secs <= timeout_secs {
            return; // Not timed out yet
        }

        // Player has timed out!
        let timed_out_player = if state.next_player == 1 {
            state.black_player.clone()
        } else {
            state.white_player.clone()
        };
        let winner = if state.next_player == 1 {
            state.white_player.clone()
        } else {
            state.black_player.clone()
        };
        let timed_out_color = if state.next_player == 1 { "black" } else { "white" };
        let room_id = state.id.clone();

        drop(state);

        let winner_id = winner.unwrap_or_default();
        let timed_out_id = timed_out_player.unwrap_or_default();

        warn!(
            "Move timeout in room {}: {} player ({}) exceeded {}s limit ({:.1}s elapsed). Winner: {}",
            room_id, timed_out_color, timed_out_id, self.move_timeout_seconds, elapsed_secs, winner_id
        );

        // Set game_over before calling handle_game_over
        {
            let mut state = self.state.write().await;
            state.game_over = true;
            state.winner = Some(winner_id.clone());
        }

        self.handle_game_over(winner_id, "move_timeout".to_string()).await;
    }

    /// Clean up the room by removing it from the registry.
    ///
    /// Called when the room service is stopped.
    async fn cleanup(&self) {
        let room_id = self.state.read().await.id.clone();
        self.rooms.remove(&room_id);
        info!("Room {} removed from registry, service stopped", room_id);
    }

    /// Save game outcome to Redis for ad bonus tracking.
    ///
    /// Stores the game result with a TTL for players to claim ad bonuses.
    async fn save_game_to_redis_sync(
        &self,
        outcome: &GameOutcome,
        room_id: &str,
        black_player: &Option<String>,
        white_player: &Option<String>,
    ) {
        let Some(ref redis_svc) = self.redis else {
            return;
        };

        if let Err(e) = redis_svc.lock().await.save_game_outcome(room_id, outcome).await {
            warn!("Failed to save game outcome: {}", e);
        }

        if let Some(ref player_id) = black_player {
            if let Err(e) = redis_svc.lock().await.set_player_last_game(player_id, room_id).await {
                warn!("Failed to set last game for black player {}: {}", player_id, e);
            } else {
                info!("Set last_game for black player: {}", player_id);
            }
        }

        if let Some(ref player_id) = white_player {
            if let Err(e) = redis_svc.lock().await.set_player_last_game(player_id, room_id).await {
                warn!("Failed to set last game for white player {}: {}", player_id, e);
            } else {
                info!("Set last_game for white player: {}", player_id);
            }
        }
    }

    /// Saves game result to Redis asynchronously (fire-and-forget).
    #[allow(dead_code)]
    async fn save_game_to_redis(
        &self,
        outcome: GameOutcome,
        room_id: &str,
        black_player: &Option<String>,
        white_player: &Option<String>,
    ) {
        let Some(ref redis_svc) = self.redis else {
            return;
        };

        let redis_clone = redis_svc.clone();
        let room_id = room_id.to_string();
        let black = black_player.clone();
        let white = white_player.clone();

        tokio::spawn(async move {
            if let Err(e) = redis_clone.lock().await.save_game_outcome(&room_id, &outcome).await {
                warn!("Failed to save game outcome: {}", e);
            }

            if let Some(ref player_id) = black {
                if let Err(e) =
                    redis_clone.lock().await.set_player_last_game(player_id, &room_id).await
                {
                    warn!("Failed to set last game for black player {}: {}", player_id, e);
                } else {
                    info!("Set last_game for black player: {}", player_id);
                }
            }

            if let Some(ref player_id) = white {
                if let Err(e) =
                    redis_clone.lock().await.set_player_last_game(player_id, &room_id).await
                {
                    warn!("Failed to set last game for white player {}: {}", player_id, e);
                } else {
                    info!("Set last_game for white player: {}", player_id);
                }
            }
        });
    }
}

/// Room handle - used to send commands to a room.
///
/// Clonable handle that can be shared across threads to send
/// commands to a specific game room.
#[derive(Clone, Debug)]
pub struct RoomHandle {
    /// Command sender channel
    pub tx: mpsc::UnboundedSender<RoomCommand>,
    /// Room identifier
    pub room_id: String,
}

impl RoomHandle {
    /// Create a new room handle.
    pub fn new(tx: mpsc::UnboundedSender<RoomCommand>, room_id: String) -> Self {
        Self { tx, room_id }
    }

    /// Send a command to the room.
    pub fn send(&self, cmd: RoomCommand) -> Result<(), String> {
        self.tx.send(cmd).map_err(|e| format!("Failed to send command: {}", e))
    }

    /// Query room info for listing (returns None if game is over or query fails)
    pub fn query_room_info(&self) -> Option<tokio::sync::oneshot::Receiver<Option<RoomListInfo>>> {
        let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();
        let cmd = RoomCommand::QueryRoomInfo { respond_to: respond_tx };
        if self.send(cmd).is_ok() {
            Some(respond_rx)
        } else {
            None
        }
    }

    /// Query room details (always returns info, even if game is over)
    pub fn query_room_detail(
        &self,
    ) -> Option<tokio::sync::oneshot::Receiver<Option<RoomDetailInfo>>> {
        let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();
        let cmd = RoomCommand::QueryRoomDetail { respond_to: respond_tx };
        if self.send(cmd).is_ok() {
            Some(respond_rx)
        } else {
            None
        }
    }

    /// Update a player's nickname in this room
    pub fn update_player_nickname(&self, player_id: &str, nickname: String) -> Result<(), String> {
        let cmd = RoomCommand::UpdatePlayerNickname { player_id: player_id.to_string(), nickname };
        self.send(cmd)
    }
}

/// Type alias for the room registry.
///
/// Uses Arc for shared ownership and DashMap for concurrent access.
pub type RoomRegistry = Arc<DashMap<String, RoomHandle>>;
