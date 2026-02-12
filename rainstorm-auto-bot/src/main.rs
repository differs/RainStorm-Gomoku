mod bot_names;
mod config;
mod game_state;
#[cfg(feature = "rapfi")]
mod rapfi;
mod ws_client;

pub use bot_names::get_random_bot_name;
pub use config::{
    BotConfig, PlayerColor, AD_BONUS_REQUEST_DELAY_SECS, AI_THINK_DELAY_MS, DEFAULT_BOARD_SIZE,
    DEFAULT_MOVE_TIMEOUT_MS, GAME_OVER_RESTART_DELAY_SECS, GAME_STATE_TIMEOUT_SECS,
};
pub use game_state::{GameState, GameStateError};
pub use ws_client::{ClientMessage, Point, TurnInfo, WebSocketClient};

use anyhow::{Context, Result};
use clap::Parser;
use ed25519_dalek::{Signer, SigningKey, VerifyingKey};
use gomoku_ai::{Move as AiMove, Player, AI};
use rand::rngs::OsRng;
use rand::Rng;
use sm::sm;
pub use sm::{Event, State};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};
use thiserror::Error;
use tracing::{debug, info, warn};

// ============================================================================
// Bot State Machine using sm crate
// This provides compile-time verification of valid state transitions
// ============================================================================

sm! {
    BotStateMachine {
        InitialStates { Disconnected }

        // Connection events
        Connect {
            Disconnected => Handshaking
        }

        HandshakeComplete {
            Handshaking => Idle
        }

        // Game matchmaking events
        JoinRoom {
            Idle => InGame
        }

        CreateRoom {
            Idle => InGame
        }

        QuickMatch {
            Idle => InGame
        }

        // Game lifecycle events
        GameOver {
            InGame => WaitingForRestart
        }

        EndGame {
            InGame => Idle
        }

        // Restart events
        Restart {
            WaitingForRestart => Idle
        }

        // Connection loss events
        Disconnect {
            Handshaking, Idle, InGame, WaitingForRestart => Disconnected
        }

        // Reconnection events
        Reconnect {
            Disconnected => Handshaking
        }
    }
}

/// Bot status enum for runtime state checking (sm machine is used for compile-time transitions)
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum BotStatus {
    Disconnected,
    Handshaking,
    Idle,
    InGame,
    WaitingForRestart,
}

// ============================================================================
// Game State (kept separate from state machine, as it changes frequently)
// ============================================================================

/// Mutable game state that changes during gameplay
/// This is kept separate from the sm state machine as it has high-frequency updates
#[derive(Debug, Clone, Default)]
struct GameContext {
    pub room_id: Option<String>,
    pub is_my_turn: bool,
    pub awaiting_confirmation: bool,
    pub move_in_flight: bool,
    pub last_move_number: u32,
}

impl GameContext {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn reset(&mut self) {
        self.room_id = None;
        self.is_my_turn = false;
        self.awaiting_confirmation = false;
        self.move_in_flight = false;
        self.last_move_number = 0;
    }
}

const BOT_VERSION: &str = "0.1.0";

#[derive(Debug, Clone, Error)]
pub enum BotError {
    #[error("Not connected to server")]
    NotConnected,
    #[error("No room active")]
    NoRoomActive,
    #[error("Game already in progress")]
    GameInProgress,
    #[error("Invalid game state: {0}")]
    InvalidGameState(String),
}

#[derive(Parser, Debug)]
#[command(name = "gomoku-bot")]
#[command(author = "Gomoku Classic Team")]
#[command(version = BOT_VERSION)]
#[command(
    about = "Gomoku bot CLI for connecting to gomoku-server",
    long_about = None,
    disable_version_flag = true
)]
struct Args {
    #[arg(short, long, default_value = "ws://localhost:8765")]
    server: String,

    #[arg(short, long, default_value = "black")]
    color: String,

    #[arg(long, default_value = "freestyle")]
    variant: String,

    #[arg(short, long, default_value_t = DEFAULT_MOVE_TIMEOUT_MS)]
    timeout: u64,

    #[arg(short = 'V', long, default_value_t = false)]
    verbose: bool,

    #[arg(long, default_value_t = DEFAULT_BOARD_SIZE)]
    board_size: u8,

    #[arg(long)]
    room_id: Option<String>,

    #[arg(long, default_value_t = true)]
    quick_match: bool,

    #[arg(long)]
    create_room: bool,

    #[arg(long, default_value_t = true)]
    auto_reconnect: bool,
}

#[tokio::main]
async fn main() -> Result<()> {
    let args = Args::parse();
    tracing_subscriber::fmt::init();

    info!("Gomoku Bot v{}", BOT_VERSION);
    info!("Server: {}", args.server);
    info!("Color: {}", args.color);
    info!("Variant: {}", args.variant);

    let mode = if args.room_id.is_some() {
        format!("join_room: {}", args.room_id.clone().unwrap())
    } else if args.create_room {
        "create_room".to_string()
    } else {
        "quick_match".to_string()
    };
    info!("Mode: {}", mode);

    let color = match args.color.parse::<PlayerColor>() {
        Ok(c) => c,
        Err(e) => anyhow::bail!("Invalid player color: {}", e),
    };

    let config = BotConfig {
        server_url: args.server,
        player_color: color,
        variant: args.variant,
        board_size: args.board_size,
        join_room_id: args.room_id,
        create_room: args.create_room,
        quick_match: args.quick_match,
        timeout_ms: args.timeout,
        auto_reconnect: args.auto_reconnect,
        // Fields from original BotConfig that need defaults
        token: None,
        email: None,
        password: None,
        ai_level: 1,
        move_timeout_ms: args.timeout,
        verbose: args.verbose,
    };

    let mut bot = Bot::new(config)?;

    bot.run().await?;

    Ok(())
}

trait GameEngine: Send {
    fn get_best_move(&mut self, player: Player) -> Option<AiMove>;
    fn reset(&mut self);
    fn sync_from_board(&mut self, board: &[u8]);
}

struct NativeEngine {
    ai: AI,
}

impl NativeEngine {
    fn new(_board_size: u8) -> Self {
        Self { ai: AI::new() }
    }
}

impl GameEngine for NativeEngine {
    fn get_best_move(&mut self, player: Player) -> Option<AiMove> {
        let (row, col) = self.ai.best_move(player);
        Some(AiMove::new(row as u8, col as u8))
    }

    fn reset(&mut self) {
        self.ai.reset();
    }

    fn sync_from_board(&mut self, board: &[u8]) {
        self.ai.reset();
        for (idx, &cell) in board.iter().enumerate() {
            if cell == 1 {
                let row = idx / 15;
                let col = idx % 15;
                let _ = self.ai.make_move(row, col, Player::Black);
            } else if cell == 2 {
                let row = idx / 15;
                let col = idx % 15;
                let _ = self.ai.make_move(row, col, Player::White);
            }
        }
    }
}

#[cfg(feature = "rapfi")]
struct RapfiGameEngine {
    engine: rapfi::RapfiEngine,
    board_size: u8,
}

#[cfg(feature = "rapfi")]
impl RapfiGameEngine {
    fn new(assets_dir: &Path, threads: usize, board_size: u8) -> Result<Self, std::io::Error> {
        let engine = rapfi::RapfiEngine::new(assets_dir, threads, board_size)?;
        Ok(Self { engine, board_size })
    }
}

#[cfg(feature = "rapfi")]
impl GameEngine for RapfiGameEngine {
    fn get_best_move(&mut self, _player: Player) -> Option<AiMove> {
        self.engine
            .search_best_move(DEFAULT_MOVE_TIMEOUT_MS as i32)
            .ok()
            .flatten()
            .map(|(x, y)| AiMove::new(y as u8, x as u8))
    }

    fn reset(&mut self) {
        let _ = self.engine.reset();
    }

    fn sync_from_board(&mut self, board: &[u8]) {
        self.engine.reset();
        for (idx, &cell) in board.iter().enumerate() {
            if cell == 1 {
                let row = idx / 15;
                let col = idx % 15;
                self.engine.make_move(col as i32, row as i32, 0);
            } else if cell == 2 {
                let row = idx / 15;
                let col = idx % 15;
                self.engine.make_move(col as i32, row as i32, 1);
            }
        }
    }
}

pub struct Bot {
    player_color: PlayerColor,
    variant: String,
    engine: Box<dyn GameEngine>,
    ws: WebSocketClient,
    game_state: GameState,
    /// Bot status for runtime state checking
    status: BotStatus,
    /// Game context (mutable state during gameplay)
    game_context: GameContext,
    timeout_ms: u64,
    keypair: SigningKey,
    public_key: VerifyingKey,
    my_elo: u32,
    join_room_id: Option<String>,
    create_room: bool,
    quick_match: bool,
    auto_reconnect: bool,
    awaiting_game_state_since: Option<Instant>,
    ad_bonus_available: bool,
    ad_bonus_requested: bool,
    restart_at: Option<Instant>,
    /// Mutex to prevent concurrent make_move calls (race condition fix)
    making_move: Arc<Mutex<bool>>,
}

impl Bot {
    pub fn new(config: BotConfig) -> Result<Self> {
        let ws = WebSocketClient::new(&config.server_url)?;
        let game_state = GameState::new();
        let engine: Box<dyn GameEngine> = Box::new(NativeEngine::new(config.board_size));

        let mut rng = OsRng;
        let mut seed = [0u8; 32];
        rng.fill(&mut seed);
        let keypair = SigningKey::from_bytes(&seed);
        let public_key = VerifyingKey::from(&keypair);

        info!("Bot generated new random keypair on startup");

        Ok(Self {
            player_color: config.player_color,
            variant: config.variant,
            engine,
            ws,
            game_state,
            status: BotStatus::Disconnected,
            game_context: GameContext::new(),
            timeout_ms: config.timeout_ms,
            keypair,
            public_key,
            my_elo: 1000,
            join_room_id: config.join_room_id,
            create_room: config.create_room,
            quick_match: config.quick_match,
            auto_reconnect: config.auto_reconnect,
            awaiting_game_state_since: None,
            ad_bonus_available: false,
            ad_bonus_requested: false,
            restart_at: None,
            making_move: Arc::new(Mutex::new(false)),
        })
    }

    /// Get the current state of the bot (for debugging/logging)
    pub fn current_state(&self) -> &'static str {
        match self.status {
            BotStatus::Disconnected => "Disconnected",
            BotStatus::Handshaking => "Handshaking",
            BotStatus::Idle => "Idle",
            BotStatus::InGame => "InGame",
            BotStatus::WaitingForRestart => "WaitingForRestart",
        }
    }

    /// Get mutable reference to game context (only valid in InGame state)
    fn game_context(&mut self) -> Option<&mut GameContext> {
        if matches!(self.status, BotStatus::InGame) {
            Some(&mut self.game_context)
        } else {
            None
        }
    }

    pub async fn run(&mut self) -> Result<()> {
        info!("Connecting to server...");
        self.ws.connect().await.context("Failed to connect to server")?;

        info!("Performing handshake...");
        self.perform_handshake().await?;

        self.status = BotStatus::Idle;

        if let Some(room_id) = self.join_room_id.clone() {
            info!("Joining room: {}", room_id);
            self.join_room(&room_id).await?;
        } else if self.create_room {
            info!("Creating room for {}...", self.variant);
            self.create_room().await?;
        } else if self.quick_match {
            info!("Starting quick match for {}...", self.variant);
            self.request_quick_match().await?;
        } else {
            info!("Starting quick match for {}...", self.variant);
            self.request_quick_match().await?;
        }

        self.message_loop().await?;

        Ok(())
    }

    async fn perform_handshake(&mut self) -> Result<()> {
        let public_key_bytes = self.public_key.as_bytes();

        let bot_public_hex = hex::encode(public_key_bytes);

        let (_server_pubkey_hex, player_id, elo) = self.ws.handshake(&bot_public_hex).await?;

        self.my_elo = elo;
        self.ws.set_player_id(player_id.clone());
        info!("Registered as player: {}, Elo: {}", player_id, elo);

        // Set random nickname for the bot
        let bot_name = get_random_bot_name();
        let signature = self.sign_nickname(bot_name);
        match self.ws.set_nickname(bot_name, &signature).await {
            Ok(Some(true)) => {
                info!("Bot nickname '{}' set successfully", bot_name);
            },
            Ok(Some(false)) => {
                warn!("Failed to set bot nickname '{}', continuing without nickname", bot_name);
            },
            Ok(None) => {
                // No response, continue anyway
            },
            Err(e) => {
                warn!("Error setting bot nickname: {}, continuing without nickname", e);
            },
        }

        Ok(())
    }

    /// Sign a nickname message for nickname registration
    fn sign_nickname(&self, nickname: &str) -> String {
        let message = format!("nickname:{}", nickname);
        let signature = self.keypair.sign(message.as_bytes());
        hex::encode(signature.to_bytes())
    }

    async fn request_quick_match(&mut self) -> Result<()> {
        self.ws.quick_match(&self.variant).await.context("Failed to send quick_match request")?;
        info!("Waiting for match...");
        Ok(())
    }

    async fn create_room(&mut self) -> Result<()> {
        let room_id = self.ws.create_room(&self.variant).await.context("Failed to create room")?;
        self.game_context.room_id = Some(room_id.clone());
        info!("Waiting for opponent to join room: {}", room_id);
        Ok(())
    }

    async fn reconnect(&mut self) -> Result<()> {
        info!("Attempting to reconnect...");
        self.ws.reconnect().await.context("Failed to reconnect")?;
        info!("Performing handshake after reconnect...");
        self.perform_handshake().await?;
        info!("Reconnected and authenticated, resuming quick match...");
        self.status = BotStatus::Idle;
        if self.quick_match {
            self.request_quick_match().await?;
        }
        Ok(())
    }

    async fn join_room(&mut self, room_id: &str) -> Result<()> {
        let (returned_room_id, opponent_id, opponent_elo, color) =
            self.ws.join_room(room_id).await.context("Failed to join room")?;

        self.game_context.room_id = Some(returned_room_id.clone());

        let stone = Stone::from_str_safe(&color);
        self.player_color = if stone.is_white() { PlayerColor::White } else { PlayerColor::Black };

        info!("Joined as {} in room {}", color, returned_room_id);

        if let Some(opponent) = opponent_id {
            info!("Opponent {} (Elo: {}) joined, game starting...", opponent, opponent_elo);
            self.start_game(&returned_room_id).await?;
        }

        Ok(())
    }

    async fn start_game(&mut self, room_id: &str) -> Result<()> {
        self.game_state.reset();
        self.engine.reset();
        self.ad_bonus_available = false;
        self.ad_bonus_requested = false;
        self.awaiting_game_state_since = None;

        self.game_context = GameContext {
            room_id: Some(room_id.to_string()),
            is_my_turn: self.player_color == PlayerColor::Black,
            awaiting_confirmation: false,
            move_in_flight: false,
            last_move_number: 0,
        };

        // Transition to InGame state
        self.status = BotStatus::InGame;

        info!(
            "Game started! My color: {}, my_turn: {}",
            self.player_color.as_str(),
            self.is_my_turn()
        );

        if self.is_my_turn() {
            self.make_move().await?;
        }

        Ok(())
    }

    fn is_my_turn(&self) -> bool {
        self.game_context.is_my_turn
    }

    async fn message_loop(&mut self) -> Result<()> {
        let mut reconnect_attempts = 0;
        let max_reconnect_attempts = 10;

        loop {
            let check_result =
                tokio::time::timeout(Duration::from_secs(1), self.ws.receive()).await;
            let now = Instant::now();

            self.process_timers(now).await;

            match check_result {
                Ok(Some(msg)) => {
                    reconnect_attempts = 0;
                    self.process_message(msg).await?;
                },
                Ok(None) => {
                    if self.auto_reconnect && reconnect_attempts < max_reconnect_attempts {
                        reconnect_attempts += 1;
                        warn!(
                            "Connection lost, attempt {}/{} reconnecting in {}s...",
                            reconnect_attempts, max_reconnect_attempts, reconnect_attempts
                        );
                        tokio::time::sleep(Duration::from_secs(reconnect_attempts as u64)).await;

                        if let Err(e) = self.reconnect().await {
                            warn!("Reconnect failed: {}, retrying...", e);
                        } else {
                            info!("Reconnected successfully!");
                            reconnect_attempts = 0;
                        }
                    } else {
                        info!("Connection lost, exiting...");
                        break;
                    }
                },
                Err(_) => {
                    // Timeout, continue checking timers
                },
            }
        }

        Ok(())
    }

    async fn process_timers(&mut self, now: Instant) {
        // Extract room_id before any mutable borrows
        let room_id =
            if let Some(context) = self.game_context() { context.room_id.clone() } else { None };

        // Check awaiting game state timeout
        if let Some(start_time) = self.awaiting_game_state_since {
            if start_time.elapsed() > Duration::from_secs(GAME_STATE_TIMEOUT_SECS) {
                warn!(
                    "No game_state received for {}s after move, requesting state...",
                    GAME_STATE_TIMEOUT_SECS
                );
                self.awaiting_game_state_since = None;

                if let Some(ref room_id) = room_id {
                    if let Err(e) = self.ws.get_turn(room_id).await {
                        warn!("Failed to get turn: {}", e);
                    }
                }
            }
        }

        if matches!(self.status, BotStatus::WaitingForRestart) {
            if let Some(restart_at) = self.restart_at {
                if now >= restart_at {
                    if self.ad_bonus_available && !self.ad_bonus_requested {
                        info!("Sending scheduled ad bonus request...");
                        if let Err(e) = self.ws.request_ad_bonus().await {
                            warn!("Failed to request ad bonus: {}", e);
                        }
                        self.ad_bonus_requested = true;
                    }

                    self.start_restart().await;
                }
            }
        }
    }

    async fn start_restart(&mut self) {
        info!("Scheduled restart time reached, starting new match...");
        self.status = BotStatus::Idle;
        self.restart_at = None;
        self.ad_bonus_requested = false;
        self.ad_bonus_available = false;
        self.game_context.reset();

        if self.quick_match {
            if let Err(e) = self.request_quick_match().await {
                warn!("Failed to start new match: {}", e);
            }
        }
    }

    async fn process_message(&mut self, msg: serde_json::Value) -> Result<()> {
        let msg_type = msg["type"].as_str().unwrap_or("unknown");

        match msg_type {
            "handshake_ok" => {
                let server_public_key = msg["server_public_key"].as_str().unwrap_or("unknown");
                let your_id = msg["your_id"].as_str().unwrap_or("unknown");
                let your_elo = msg["your_elo"].as_u64().unwrap_or(0);
                info!(
                    "Handshake confirmed: player_id={}, elo={}, server_pubkey={}...",
                    your_id,
                    your_elo,
                    &server_public_key[..16]
                );
            },

            // ========== UNIFIED GAME STATE PROTOCOL ==========
            "game_state" => {
                // Unified game state message (replaces game_start, your_turn, opponent_moved)
                self.handle_game_state(msg).await?;
            },

            // ========== END UNIFIED PROTOCOL ==========

            // Room messages
            "room_created" => {
                let room_id = msg["room_id"].as_str().unwrap_or("unknown");
                info!("Room created successfully: {}", room_id);
            },
            "matchmaking_update" => {
                let status = msg["status"].as_str().unwrap_or("unknown");
                let queue_size = msg["queue_size"].as_u64().unwrap_or(0);
                let estimated_wait = msg["estimated_wait"].as_u64().unwrap_or(0);
                info!(
                    "Matchmaking: status={}, queue={}, wait={}s",
                    status, queue_size, estimated_wait
                );
            },
            "match_found" => {
                let room_id = msg["room_id"].as_str().unwrap_or("");
                let your_color = msg["your_color"].as_str().unwrap_or("black");
                info!("Match found: room={}, color={}", room_id, your_color);
            },
            "move_ok" => {
                let move_number = msg["move_number"].as_u64().unwrap_or(0);
                info!("Move accepted: #{}", move_number);
            },
            "error" => {
                self.handle_error(msg).await?;
            },
            "turn_info" => {
                self.handle_turn_info(msg).await?;
            },
            "ad_bonus_applied" => {
                self.handle_ad_bonus_applied(msg).await?;
            },
            "stats_response" | "leaderboard_response" | "game_history_response" | "pong" => {
                debug!("Received response: {}", msg_type);
            },
            "list_pending_games_response" => {
                if let Some(games) = msg["games"].as_array() {
                    info!("Pending games: {} available", games.len());
                    for (i, game) in games.iter().enumerate() {
                        if let Some(game_id) = game["game_id"].as_str() {
                            info!("  [{}] Game: {}", i + 1, game_id);
                        }
                    }
                } else {
                    debug!("No games in pending_games_response");
                }
            },
            _ => {
                debug!("Unknown message type: {}", msg_type);
            },
        }

        Ok(())
    }

    async fn handle_game_state(&mut self, msg: serde_json::Value) -> Result<()> {
        let room_id = msg["room_id"].as_str().unwrap_or("");
        let status = msg["status"].as_str().unwrap_or("unknown");
        let your_color = msg["your_color"].as_str().unwrap_or("black");
        let next_turn = msg["next_turn"].as_str();
        let can_move = msg["can_move"].as_bool().unwrap_or(false);
        let move_number = msg["move_number"].as_u64().unwrap_or(0) as u32;
        let winner = msg["winner"].as_str();
        let reason = msg["reason"].as_str();

        info!(
            "Game state: room={}, status={}, your_color={}, next_turn={:?}, can_move={}, move={}",
            room_id, status, your_color, next_turn, can_move, move_number
        );

        // Sync board state from server
        if let Some(board) = msg["board"].as_array() {
            self.game_state.sync_from_server_board(board);
            let board_u8: Vec<u8> =
                board.iter().filter_map(|v| v.as_u64().map(|n| n as u8)).collect();
            self.engine.sync_from_board(&board_u8);
        }

        // Check if game is over
        if status == "game_over" || winner.is_some() {
            info!("Game over! Winner: {:?}, Reason: {:?}", winner, reason);
            self.game_state.set_game_over();
            self.end_game();

            // Handle restart if quick_match is enabled
            if self.quick_match {
                self.restart_at =
                    Some(Instant::now() + Duration::from_secs(GAME_OVER_RESTART_DELAY_SECS));
                // Transition to WaitingForRestart state
                self.status = BotStatus::WaitingForRestart;
                info!("Game over, restart scheduled in {} seconds", GAME_OVER_RESTART_DELAY_SECS);
            } else {
                // Transition to Idle state
                self.status = BotStatus::Idle;
            }
            return Ok(());
        }

        // Determine expected next player color
        let expected_next_color = next_turn.and_then(|t| {
            if t == "black" {
                Some(PlayerColor::Black)
            } else if t == "white" {
                Some(PlayerColor::White)
            } else {
                None
            }
        });

        // Update game state
        let mut should_make_move = false;

        // Check if we're already in a game
        if matches!(self.status, BotStatus::InGame) {
            // Update existing game context
            self.game_context.last_move_number = move_number;

            // Only make move if:
            // 1. It's our turn (next_turn matches our color)
            // 2. Server says we can move (can_move=true)
            // 3. We haven't made a move for this turn yet (not move_in_flight)
            if let Some(next_color) = expected_next_color {
                let is_our_turn = next_color == self.player_color;
                should_make_move = is_our_turn && can_move && !self.game_context.move_in_flight;

                if is_our_turn {
                    self.game_context.is_my_turn = true;
                }
            }

            // Reset flags since server state is source of truth
            self.game_context.move_in_flight = false;
            self.game_context.awaiting_confirmation = false;
        } else {
            // First game_state received - initialize game
            // Reset game state from previous game
            self.game_state.reset();
            self.engine.reset();

            // Transition to InGame state
            self.status = BotStatus::InGame;

            self.game_context = GameContext {
                room_id: Some(room_id.to_string()),
                is_my_turn: expected_next_color == Some(self.player_color),
                awaiting_confirmation: false,
                move_in_flight: false,
                last_move_number: move_number,
            };
            self.ws.set_room_id(room_id.to_string());

            self.player_color =
                if your_color == "white" { PlayerColor::White } else { PlayerColor::Black };

            // Check if we should make first move
            if let Some(next_color) = expected_next_color {
                should_make_move = next_color == self.player_color && can_move;
            }
        }

        self.awaiting_game_state_since = None;

        // Make move if conditions are met
        if should_make_move {
            info!("It's our turn (move {}), making move...", move_number);
            self.make_move().await?;
        }

        Ok(())
    }

    async fn handle_error(&mut self, msg: serde_json::Value) -> Result<()> {
        let code = msg["code"].as_i64().unwrap_or(0) as i32;
        let error_msg = msg["message"].as_str().unwrap_or("unknown");
        warn!("Server error [{}]: {}", code, error_msg);

        match code {
            409 => {
                warn!("Room full or conflict, retrying...");
                tokio::time::sleep(Duration::from_secs(1)).await;
                if self.quick_match {
                    self.request_quick_match().await?;
                } else if let Some(join_id) = self.join_room_id.clone() {
                    self.join_room(&join_id).await?;
                } else {
                    self.create_room().await?;
                }
            },
            403 => {
                warn!("Forbidden action (403)");
                // Clone data before borrowing game_context mutably
                let is_game_over = self.game_state.is_game_over();
                let room_id = self.game_context.room_id.clone();
                if !is_game_over {
                    if let Some(ref room_id) = room_id {
                        self.ws.get_turn(room_id).await?;
                        debug!("Sent get_turn request for state recovery");
                    }
                }
            },
            400 => {
                warn!("Bad request, resetting move state...");
                if let Some(context) = self.game_context() {
                    context.awaiting_confirmation = false;
                }
            },
            504 => {
                warn!("Matchmaking timeout, retrying...");
                if self.quick_match {
                    self.request_quick_match().await?;
                }
            },
            _ => {},
        }

        Ok(())
    }

    async fn handle_turn_info(&mut self, msg: serde_json::Value) -> Result<()> {
        if self.game_state.is_game_over() {
            debug!("Game is over, ignoring turn_info");
            return Ok(());
        }

        let next_player = msg["next_player"].as_str().unwrap_or("unknown");
        let can_move = msg["can_move"].as_bool().unwrap_or(false);
        debug!("Turn info received: next_player={}, can_move={}", next_player, can_move);

        if can_move {
            if let Some(context) = self.game_context() {
                context.is_my_turn = true;
                context.awaiting_confirmation = false;
            }
            info!("Confirmed my turn, making move...");
            self.make_move().await?;
        } else {
            if let Some(context) = self.game_context() {
                context.is_my_turn = false;
            }
            debug!("Not my turn, waiting for opponent");
        }

        Ok(())
    }

    async fn handle_ad_bonus_applied(&mut self, msg: serde_json::Value) -> Result<()> {
        let multiplier = msg["multiplier"].as_f64().unwrap_or(1.0);
        let elo_change = msg["elo_change"].as_i64().unwrap_or(0);
        let outcome = msg["outcome"].as_str().unwrap_or("unknown");
        info!(
            "Ad bonus applied! Multiplier: {}x, elo_change: {:+}, outcome: {}",
            multiplier, elo_change, outcome
        );
        self.ad_bonus_available = false;
        self.ad_bonus_requested = false;
        Ok(())
    }

    fn end_game(&mut self) {
        // Transition out of InGame state
        self.status = BotStatus::Idle;
        self.game_context.reset();
        self.ws.clear_room();
    }

    async fn make_move(&mut self) -> Result<()> {
        eprintln!("[DEBUG] make_move ENTERED");

        if self.game_state.is_game_over() {
            eprintln!("[DEBUG] make_move: game is over, skipping");
            return Ok(());
        }

        // Try to acquire lock - RAII style
        let mut guard = match self.making_move.lock() {
            Ok(g) => g,
            Err(_) => {
                eprintln!("[DEBUG] make_move: lock poisoned, skipping");
                return Ok(());
            },
        };

        if *guard {
            eprintln!("[DEBUG] make_move: another move in progress, skipping");
            return Ok(());
        }
        *guard = true;
        drop(guard); // Release lock immediately, flag is set

        // Check game state after acquiring lock
        let room_id = {
            match self.game_context() {
                Some(c) => {
                    if !c.is_my_turn {
                        eprintln!("[DEBUG] make_move: not my turn, exiting");
                        *self.making_move.lock().unwrap() = false;
                        return Ok(());
                    }
                    c.room_id.clone()
                },
                None => {
                    eprintln!("[DEBUG] make_move: not in game state!");
                    *self.making_move.lock().unwrap() = false;
                    return Ok(());
                },
            }
        };

        eprintln!("[DEBUG] make_move: proceeding with move");

        let start = Instant::now();
        let my_color = self.player_color.to_player();

        info!("AI thinking (timeout: {}ms)...", self.timeout_ms);

        let best_move = self.engine.get_best_move(my_color);

        info!("AI chose: {:?}", best_move);

        if let Some(mv) = best_move {
            let elapsed = start.elapsed();
            info!("AI chose: (row={}, col={}) - time: {:?}", mv.row, mv.col, elapsed);

            tokio::time::sleep(Duration::from_millis(AI_THINK_DELAY_MS)).await;

            if self.game_state.is_game_over() {
                info!("Game is over after delay, skipping move");
                // Reset move_in_flight since we're not sending
                if let Some(context) = self.game_context() {
                    context.move_in_flight = false;
                }
                *self.making_move.lock().unwrap() = false;
                return Ok(());
            }

            let room_id = room_id.ok_or_else(|| anyhow::anyhow!("No active room"))?;

            debug!("Sending move: (row={}, col={})...", mv.row, mv.col);

            // Mark move as in flight BEFORE sending
            if let Some(context) = self.game_context() {
                context.move_in_flight = true;
            }

            if let Err(e) = self.ws.send_move(&room_id, mv.col, mv.row).await {
                let err_msg = e.to_string();
                if err_msg.contains("403") || err_msg.contains("400") {
                    debug!("Move rejected, not my turn or invalid");
                    // Reset move_in_flight since move wasn't sent
                    if let Some(context) = self.game_context() {
                        context.move_in_flight = false;
                    }
                    *self.making_move.lock().unwrap() = false;
                    return Ok(());
                }
                return Err(e);
            }

            info!("Move sent successfully");

            // Wait for server to process move before considering next move
            // This prevents flooding and race conditions
            tokio::time::sleep(Duration::from_millis(100)).await;
        } else {
            warn!("No valid move found, resigning...");
            if let Some(ref room_id) = room_id {
                self.ws.resign(room_id).await?;
            }
        }

        // Release lock at function exit
        *self.making_move.lock().unwrap() = false;

        Ok(())
    }
}

struct Stone;

impl Stone {
    fn from_str_safe(s: &str) -> crate::ws_client::Stone {
        crate::ws_client::Stone::from_str_safe(s)
    }
}
