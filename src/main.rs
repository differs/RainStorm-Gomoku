//! Rainstorm Gomoku Server - Main Entry Point
//!
//! This binary provides the WebSocket server for the Gomoku game.
//! It uses the rainstorm library for core business logic.

use actix_web::{web, App, HttpRequest, HttpResponse, HttpServer, Responder};
use actix_ws::Message;
use dashmap::DashMap;
use futures_util::TryStreamExt;
use std::sync::Arc;
use std::time::Duration;
use tokio::sync::mpsc;
use tokio::sync::Mutex as TokioMutex;
use tracing::{debug, error, info, warn};
use tracing_appender::rolling;
use tracing_subscriber;
use uuid::Uuid;

// Import from library
use rainstorm::room::RoomDetailInfo;
use rainstorm::{
    create_player_hot_registry, AppState, ClientMessage, Config, CryptoService, EloCalculator,
    GameHistoryEntry, GameOutcome, GameStateSnapshot, LeaderboardEntry, MatchmakingCommand,
    MatchmakingConfig, MatchmakingEvent, MatchmakingHandle, MatchmakingService, PlayerDatabase,
    PlayerHotData, RedisConfig, RedisService, RoomCommand, RoomConfig, RoomHandle,
    RoomManagerHandle, RoomManagerService, RoomRegistry, RoomService, Ruleset, ServerMessage,
    VERSION,
};

/// WebSocket session sender type
pub type WsSessionTx = mpsc::UnboundedSender<ServerMessage>;

/// Player info (kept for compatibility)
#[derive(Clone)]
pub struct PlayerInfo {
    pub id: String,
    pub public_key: String,
    pub country: Option<String>,
    pub current_room: Option<String>,
    pub ip_address: Option<String>,
    pub elo: i32,
    pub ws_tx: WsSessionTx,
}

/// WebSocket session handler
async fn handle_ws_session(
    mut session: actix_ws::Session,
    mut msg_stream: actix_ws::MessageStream,
    state: web::Data<AppState>,
    ip: String,
) {
    let session_id = Uuid::new_v4().to_string();
    let (tx, mut rx) = mpsc::unbounded_channel::<ServerMessage>();

    let mut player_id: Option<String> = None;
    let mut public_key: Option<String> = None;
    let mut current_room: Option<String> = None;
    let mut watching_room: Option<String> = None;
    let mut hb = std::time::Instant::now();

    info!("WebSocket session {} started from {}", session_id, ip);

    state.metrics.inc_total_connections().await;
    state.metrics.inc_active_connections().await;

    // Message forwarding task
    let mut session_clone = session.clone();
    let session_id_for_forward = session_id.clone();
    let metrics_clone = state.metrics.clone();
    let _forward_task = actix_web::rt::spawn(async move {
        while let Some(msg) = rx.recv().await {
            if let Ok(json) = serde_json::to_string(&msg) {
                info!("[{}] FORWARD: {} bytes", session_id_for_forward, json.len());
                metrics_clone.inc_messages_sent().await;
                if session_clone.text(json).await.is_err() {
                    error!("[{}] Failed to send message", session_id_for_forward);
                    break;
                }
            }
        }
    });

    // Main message loop
    loop {
        tokio::select! {
            msg_result = msg_stream.try_next() => {
                match msg_result {
                    Ok(Some(msg)) => {
                        hb = std::time::Instant::now();

                        match msg {
                            Message::Text(text) => {
                                info!("WS received [session]: {}", text);
                                state.metrics.inc_messages_received().await;
                                let start = std::time::Instant::now();
                                if let Ok(client_msg) = serde_json::from_str::<ClientMessage>(&text) {
                                    debug!("Parsed [session]: {:?}", client_msg);
                                    info!("[DEBUG] Successfully parsed client_msg type: {}",
                                        match &client_msg {
                                            ClientMessage::Handshake { .. } => "Handshake",
                                            ClientMessage::SetNickname { .. } => "SetNickname",
                                            ClientMessage::EnableNickname { .. } => "EnableNickname",
                                            _ => "Other"
                                        });
                                    info!("[DEBUG] player_id before handle: {:?}", player_id);
                                    let latency = start.elapsed().as_secs_f64();
                                    state.metrics.record_message_latency(latency).await;
                                    match handle_client_message(
                                        &client_msg,
                                        &state,
                                        &mut player_id,
                                        &mut public_key,
                                        &mut current_room,
                                        &tx,
                                        &ip,
                                    ).await {
                                        Ok(Some(response)) => {
                                            info!("[DEBUG] handle_client_message returned Ok(Some)");
                                            let msg_type = match &response {
                                                ServerMessage::AdBonusApplied { .. } => "AdBonusApplied",
                                                ServerMessage::Error { code, message, .. } => {
                                                    info!("[{}] ERROR: code={}, message={}", session_id, code, message);
                                                    "Error"
                                                }
                                                _ => "Other",
                                            };
                                            debug!("[{}] SENDING: {}", session_id, msg_type);
                                            if tx.send(response).is_err() {
                                                error!("[{}] Failed to send to player {:?}", session_id, player_id);
                                                break;
                                            }
                                        }
                                        Ok(None) => {
                                            info!("[DEBUG] handle_client_message returned Ok(None) - no response to send");
                                        }
                                        Err(e) => {
                                            let _ = tx.send(ServerMessage::Error {
                                                code: 500,
                                                message: e,
                                                hint: Some("Contact administrator".to_string()),
                                            });
                                        }
                                    }
                                } else {
                                    warn!("Failed to parse client message: {}", text);
                                }
                            }
                            Message::Ping(bytes) => {
                                if session.pong(&bytes).await.is_err() {
                                    break;
                                }
                            }
                            Message::Pong(_) => {}
                            Message::Close(_) => {
                                break;
                            }
                            _ => {}
                        }
                    }
                    Ok(None) => break,
                    Err(_) => break,
                }
            }
            _ = tokio::time::sleep(Duration::from_secs(30)) => {
                if hb.elapsed() > Duration::from_secs(60) {
                    warn!("Session {} heartbeat timeout", session_id);
                    break;
                }
            }
        }
    }

    // Cleanup
    if let Some(pid) = &player_id {
        let _ = state.matchmaking_handle.send(MatchmakingCommand::LeaveQueue {
            player_id: pid.clone(),
            rules: Ruleset::freestyle(),
        });

        if let Some(player_data) = state.get_player_hot(pid) {
            let spectator_room = player_data.spectator_room.clone();
            if let Some(room_id) = spectator_room {
                if let Some(room_handle) = state.rooms.get(&room_id) {
                    let _ = room_handle
                        .send(RoomCommand::RemoveSpectator { spectator_id: pid.clone() });
                    info!("Removed spectator {} from room {}", pid, room_id);
                }
            }
        }

        let _ = state
            .matchmaking_handle
            .send(MatchmakingCommand::SetPlayerOffline { player_id: pid.clone() });
        state.remove_player_hot(pid);
    }

    state.metrics.dec_active_connections().await;
    let _ = session.close(None).await;
    info!("WebSocket session {} stopped", session_id);
}

/// Build a ReconnectResponse from game state stored in Redis.
/// Redis only stores finished games, so this always returns a GameOver response.
async fn build_reconnect_from_finished_game(
    snapshot: &GameStateSnapshot,
    outcome: Option<&GameOutcome>,
    game_id: &str,
    player_id: &str,
    db: &Arc<PlayerDatabase>,
) -> ServerMessage {
    let player_is_black = snapshot.player_black == player_id;
    let opponent_id =
        if player_is_black { snapshot.player_white.clone() } else { snapshot.player_black.clone() };

    let your_elo_before = db.get_elo(player_id).await;

    // Determine winner from snapshot or outcome
    let winner_str = match snapshot.winner {
        Some(ref w) if w == player_id => "you".to_string(),
        Some(ref w) if w.is_empty() => "draw".to_string(),
        Some(ref w) => w.clone(),
        None => match outcome {
            Some(o) if o.winner.as_ref().map(|s| s.as_str()) == Some("draw") => "draw".to_string(),
            Some(o) => {
                let win = o.winner.as_ref().map(|s| s.as_str()) == Some(player_id);
                if win {
                    "you".to_string()
                } else {
                    o.winner.clone().unwrap_or_else(|| "unknown".to_string())
                }
            },
            None => "unknown".to_string(),
        },
    };

    // Calculate ELO changes
    let (base_change, bonus, opponent_elo) = match outcome {
        Some(o) => {
            let elo_change = if player_is_black { o.elo_change_black } else { o.elo_change_white };
            let opp_elo = if player_is_black { o.elo_change_white } else { o.elo_change_black };
            // base_change is the absolute ELO change, bonus is 0 if not claimed yet
            (elo_change, 0, your_elo_before + opp_elo)
        },
        None => (0, 0, 1500),
    };

    let elo_after = your_elo_before + base_change + bonus;
    let ad_bonus_available =
        outcome.map_or(false, |o| !o.ad_bonus_claimed_by.contains(&player_id.to_string()));

    info!(
        "[Reconnect] Recovered finished game {} from Redis: winner={}, you={}, ad_available={}",
        game_id,
        winner_str,
        if player_is_black { "black" } else { "white" },
        ad_bonus_available
    );

    ServerMessage::ReconnectResponse {
        game_id: game_id.to_string(),
        game_state: Some(Box::new(ServerMessage::GameState {
            room_id: game_id.to_string(),
            status: "game_over".to_string(),
            board: snapshot.board.clone(),
            your_color: if player_is_black { "black".to_string() } else { "white".to_string() },
            opponent_id,
            opponent_elo,
            opponent_country: None,
            opponent_nickname: None,
            opponent_rank_name: EloCalculator::get_rank(opponent_elo).name.to_string(),
            opponent_color: if player_is_black { "white".to_string() } else { "black".to_string() },
            next_turn: None,
            can_move: false,
            move_number: snapshot.move_number,
            move_numbers: vec![], // Not stored in Redis snapshot
            time_limit: None,
            remaining_time: None,
            winner: Some(winner_str),
            reason: Some("game_over".to_string()),
            winning_line: None, // Winning line not stored in Redis snapshot
            ad_bonus_available: Some(ad_bonus_available),
            elo_before: Some(your_elo_before),
            base_change: Some(base_change),
            bonus: Some(bonus),
            elo_after: Some(elo_after),
        })),
    }
}

/// Handle client messages
async fn handle_client_message(
    msg: &ClientMessage,
    state: &AppState,
    player_id: &mut Option<String>,
    public_key: &mut Option<String>,
    current_room: &mut Option<String>,
    tx: &WsSessionTx,
    ip: &str,
) -> Result<Option<ServerMessage>, String> {
    match msg {
        ClientMessage::Handshake { public_key: pk, timestamp: _ } => {
            let pid = pk.clone();

            if state.contains_player(&pid) {
                info!("Player {} reconnecting, removing old session", pid);
                state.remove_player_hot(&pid);
            }

            let country_code = rainstorm::geo::get_country_from_ip(ip).0;

            let db = state.db.clone();
            let pid_clone = pid.clone();
            let country_for_db = country_code.clone();
            tokio::spawn(async move {
                let _ = db.ensure_player_exists(&pid_clone, Some(&country_for_db)).await;
            });

            let elo = state.db.get_elo(&pid).await;

            let nickname = state.db.get_nickname(&pid).await.unwrap_or(None);

            state.insert_player_hot(
                pid.clone(),
                PlayerHotData {
                    id: pid.clone(),
                    elo,
                    public_key: pk.clone(),
                    country: Some(country_code.clone()),
                    nickname: nickname.clone(),
                    current_room: None,
                    spectator_room: None,
                    ws_tx: tx.clone(),
                },
            );

            info!(
                "[Handshake] Player {} added to hot cache, contains_player={}",
                pid,
                state.contains_player(&pid)
            );

            *player_id = Some(pid.clone());
            *public_key = Some(pk.clone());

            let _ = state
                .matchmaking_handle
                .send(MatchmakingCommand::SetPlayerOnline { player_id: pid.clone(), tx: None });

            let matchmaking_handle = state.matchmaking_handle.clone();
            let pid_for_match = pid.clone();
            let tx_for_match = tx.clone();
            let rooms = state.rooms.clone();

            tokio::spawn(async move {
                let (event_tx, mut event_rx) = mpsc::unbounded_channel::<MatchmakingEvent>();

                let _ = matchmaking_handle.send(MatchmakingCommand::Subscribe {
                    player_id: pid_for_match.clone(),
                    sender: event_tx,
                });

                while let Some(event) = event_rx.recv().await {
                    match event {
                        MatchmakingEvent::MatchFound {
                            player1_id,
                            player1_public_key,
                            player1_elo,
                            player1_country,
                            player1_nickname,
                            player1_tx,
                            player2_id,
                            player2_public_key,
                            player2_elo,
                            player2_country,
                            player2_nickname,
                            player2_tx,
                            rules,
                            room_id,
                            room_handle,
                        } => {
                            let your_color = if player1_id == pid_for_match {
                                "black"
                            } else if player2_id == pid_for_match {
                                "white"
                            } else {
                                continue;
                            };

                            // Register room in state.rooms so Move commands can find it
                            rooms.insert(room_id.clone(), room_handle.clone());

                            // Add ONLY THIS PLAYER to the room, not both
                            // This prevents race conditions where both players' handlers try to add both players
                            info!(
                                "[MatchFound] Processing for player {} (color: {}, black: {}, white: {})",
                                pid_for_match, your_color, player1_id, player2_id
                            );

                            let (player_id, public_key, elo, tx, role) =
                                if player1_id == pid_for_match {
                                    // This handler is for player1 (black)
                                    (
                                        player1_id.clone(),
                                        player1_public_key.clone(),
                                        player1_elo,
                                        player1_tx.clone(),
                                        "black",
                                    )
                                } else {
                                    // This handler is for player2 (white)
                                    (
                                        player2_id.clone(),
                                        player2_public_key.clone(),
                                        player2_elo,
                                        player2_tx.clone(),
                                        "white",
                                    )
                                };

                            if let Some(player_tx) = tx {
                                info!("[MatchFound] Adding player {} as {}", player_id, role);
                                let _ = room_handle.send(RoomCommand::AddPlayer {
                                    player_id,
                                    public_key,
                                    elo,
                                    tx: player_tx,
                                });
                            }

                            // StartGame will be sent by room service when both players are connected
                        },
                    }
                }
            });

            info!("Player {} handshake successful from {}", pid, ip);

            Ok(Some(ServerMessage::HandshakeOk {
                server_public_key: state.crypto.get_public_key_hex(),
                your_id: pid,
                your_elo: elo,
                your_nickname: nickname,
            }))
        },

        ClientMessage::CreateRoom { variant } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;
            let player_info = state.get_player_hot(pid).ok_or("Player not found")?;

            let room_id = Uuid::new_v4().to_string();
            let rules = Ruleset::from_variant(variant);

            let room_config = RoomConfig {
                room_id: room_id.clone(),
                rules,
                player1_id: pid.clone(),
                player1_public_key: player_info.public_key.clone(),
                player1_elo: player_info.elo,
                player1_country: player_info.country.clone(),
                player1_nickname: player_info.nickname.clone(),
                player2_id: String::new(),
                player2_public_key: String::new(),
                player2_elo: 1000,
                player2_country: None,
                player2_nickname: None,
            };

            let (room_service, room_tx) = RoomService::new(
                room_config,
                state.db.clone(),
                state.rooms.clone(),
                state.redis.clone(),
                state.config.room.cleanup_delay_seconds,
                Some(state.metrics.clone()),
                state.config.game.move_timeout_seconds,
            );

            let room_handle = RoomHandle::new(room_tx, room_id.clone());
            state.rooms.insert(room_id.clone(), room_handle.clone());

            // Spawn the room service first
            tokio::spawn(room_service.run());

            // Small delay to ensure room service starts processing
            tokio::time::sleep(tokio::time::Duration::from_millis(50)).await;

            // Owner joins room as black using TryAddPlayer
            let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();

            let _ = room_handle.send(RoomCommand::TryAddPlayer {
                player_id: pid.clone(),
                public_key: player_info.public_key.clone(),
                elo: player_info.elo,
                tx: tx.clone(),
                respond_to: respond_tx,
            });

            // Wait for result
            match respond_rx.await {
                Ok(Ok(())) => {
                    *current_room = Some(room_id.clone());
                    if let Some(mut player) = state.get_player_hot_mut(pid) {
                        player.current_room = Some(room_id.clone());
                    }
                    info!("Room {} created by player {} (black)", room_id, pid);
                    Ok(Some(ServerMessage::RoomCreated { room_id }))
                },
                Ok(Err(e)) => {
                    error!("Failed to add creator to room: {}", e);
                    Err(format!("Failed to create room: {}", e))
                },
                Err(e) => {
                    error!("Room command channel closed: {}", e);
                    Err("Room creation failed".to_string())
                },
            }
        },

        ClientMessage::JoinRoom { room_id } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;
            let player_info = state.get_player_hot(pid).ok_or("Player not found")?;

            if let Some(room_handle) = state.rooms.get(room_id) {
                // Try to add player to room
                let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();

                let _ = room_handle.send(RoomCommand::TryAddPlayer {
                    player_id: pid.clone(),
                    public_key: player_info.public_key.clone(),
                    elo: player_info.elo,
                    tx: tx.clone(),
                    respond_to: respond_tx,
                });

                // Wait for result
                match respond_rx.await {
                    Ok(Ok(())) => {
                        // Player successfully added, proceed with game start
                        *current_room = Some(room_id.clone());
                        if let Some(mut player) = state.get_player_hot_mut(pid) {
                            player.current_room = Some(room_id.clone());
                        }
                        info!("Player {} joined room {}", pid, room_id);

                        // Send StartGame command
                        let _ = room_handle.send(RoomCommand::StartGame);

                        // Determine player's color and opponent info based on room state
                        let (respond_tx2, respond_rx2) = tokio::sync::oneshot::channel();
                        let _ = room_handle
                            .send(RoomCommand::QueryRoomDetail { respond_to: respond_tx2 });

                        let (color, opponent_id, opponent_elo) =
                            if let Ok(Some(detail)) = respond_rx2.await {
                                let color = if pid == &detail.player_black {
                                    "black".to_string()
                                } else if pid == &detail.player_white {
                                    "white".to_string()
                                } else {
                                    "unknown".to_string()
                                };
                                let opponent_id = if color == "black" {
                                    detail.player_white.clone()
                                } else if color == "white" {
                                    detail.player_black.clone()
                                } else {
                                    "unknown".to_string()
                                };
                                let opponent_elo = if color == "black" {
                                    detail.elo_white
                                } else if color == "white" {
                                    detail.elo_black
                                } else {
                                    0
                                };
                                (color, opponent_id, opponent_elo)
                            } else {
                                ("unknown".to_string(), "unknown".to_string(), 0)
                            };

                        Ok(Some(ServerMessage::RoomJoined {
                            room_id: room_id.clone(),
                            opponent_id,
                            opponent_elo,
                            opponent_country: "XX".to_string(),
                            color,
                        }))
                    },
                    Ok(Err(msg)) => Ok(Some(ServerMessage::Error {
                        code: 403,
                        message: msg,
                        hint: Some("Cannot join room".to_string()),
                    })),
                    Err(_) => Ok(Some(ServerMessage::Error {
                        code: 500,
                        message: "Failed to join room".to_string(),
                        hint: None,
                    })),
                }
            } else {
                Ok(Some(ServerMessage::Error {
                    code: 404,
                    message: "Room not found".to_string(),
                    hint: Some("Check the room_id and try again".to_string()),
                }))
            }
        },

        ClientMessage::QuickMatch { variant } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            info!("[QuickMatch] player_id={}, contains_player={}", pid, state.contains_player(pid));

            let player_info = state.get_player_hot(pid).ok_or("Player not found")?;

            let rules = Ruleset::from_variant(variant);

            let _ = state.matchmaking_handle.send(MatchmakingCommand::JoinQueue {
                player_id: pid.clone(),
                elo: player_info.elo,
                public_key: player_info.public_key.clone(),
                country: player_info.country.clone(),
                nickname: player_info.nickname.clone(),
                rules: rules.clone(),
                tx: Some(tx.clone()),
            });

            info!("Player {} started quick match for {:?}", pid, rules);

            Ok(Some(ServerMessage::MatchmakingUpdate {
                status: "searching".to_string(),
                queue_size: 0,
                estimated_wait: Some(30),
            }))
        },

        ClientMessage::CancelMatch => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            let _ = state.matchmaking_handle.send(MatchmakingCommand::LeaveQueue {
                player_id: pid.clone(),
                rules: Ruleset::freestyle(),
            });

            info!("Player {} cancelled matchmaking", pid);

            Ok(Some(ServerMessage::MatchmakingUpdate {
                status: "cancelled".to_string(),
                queue_size: 0,
                estimated_wait: None,
            }))
        },

        ClientMessage::MakeMove { room_id, x, y } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;
            let now = chrono::Utc::now().timestamp_millis();
            debug!("[{}] MakeMove: player={}, room={}, x={}, y={}", now, pid, room_id, x, y);

            if let Some(room_handle) = state.rooms.get(room_id) {
                let _ = room_handle.send(RoomCommand::MakeMove {
                    player_id: pid.clone(),
                    x: *x,
                    y: *y,
                });
                debug!("[{}] MakeMove sent", now);
                Ok(None)
            } else {
                Ok(Some(ServerMessage::Error {
                    code: 404,
                    message: "Room not found".to_string(),
                    hint: Some("Check the room_id".to_string()),
                }))
            }
        },

        ClientMessage::Resign { room_id } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            if let Some(room_handle) = state.rooms.get(room_id) {
                let _ = room_handle.send(RoomCommand::Resign { player_id: pid.clone() });
                Ok(None)
            } else {
                Ok(None)
            }
        },

        ClientMessage::Ping { timestamp } => {
            Ok(Some(ServerMessage::Pong { timestamp: *timestamp }))
        },

        ClientMessage::GetStats { player_id: target_id } => {
            let target = target_id.as_ref().or(player_id.as_ref()).ok_or("Not authenticated")?;
            let stats = state.db.get_stats(target).await;
            let rank = EloCalculator::get_rank(stats.elo);

            Ok(Some(ServerMessage::StatsResponse {
                player_id: stats.player_id,
                elo: stats.elo,
                wins: stats.wins,
                losses: stats.losses,
                draws: stats.draws,
                streak: stats.streak,
                max_streak: stats.max_streak,
                rank_name: rank.name.to_string(),
                country: stats.country,
            }))
        },

        ClientMessage::GetLeaderboard { limit } => {
            // Clamp limit to prevent abuse
            let limit = limit.unwrap_or(10).clamp(1, 100);
            let players = state.db.get_top_players(limit).await;

            let entries: Vec<LeaderboardEntry> = players
                .into_iter()
                .enumerate()
                .map(|(i, p)| LeaderboardEntry {
                    rank: (i + 1) as u32,
                    player_id: p.player_id,
                    elo: p.elo,
                    wins: p.wins,
                    losses: p.losses,
                    draws: p.draws,
                    country: p.country,
                })
                .collect();

            Ok(Some(ServerMessage::LeaderboardResponse { players: entries }))
        },

        ClientMessage::GetGameHistory { player_id: target_id, limit } => {
            let target = target_id.as_ref().or(player_id.as_ref()).ok_or("Not authenticated")?;
            // Clamp limit to prevent abuse
            let limit = limit.unwrap_or(10).clamp(1, 100);
            let games = state.db.get_player_games(target, limit).await;

            let entries: Vec<GameHistoryEntry> = games
                .into_iter()
                .map(|g| {
                    let is_black = g.player_black == *target;
                    GameHistoryEntry {
                        game_id: g.id,
                        opponent_id: if is_black { g.player_white } else { g.player_black },
                        opponent_elo: if is_black {
                            g.elo_change_white
                        } else {
                            g.elo_change_black
                        },
                        result: g.result,
                        elo_change: if is_black { g.elo_change_black } else { g.elo_change_white },
                        rules: g.rules,
                        move_count: g.move_count,
                        created_at: g.created_at.to_rfc3339(),
                    }
                })
                .collect();

            Ok(Some(ServerMessage::GameHistoryResponse { games: entries }))
        },

        ClientMessage::WatchRoom { room_id } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            if let Some(room_handle) = state.rooms.get(room_id) {
                let _ = room_handle
                    .send(RoomCommand::AddSpectator { spectator_id: pid.clone(), tx: tx.clone() });

                if let Some(mut player_data) = state.get_player_hot_mut(pid) {
                    player_data.spectator_room = Some(room_id.clone());
                }

                info!("Player {} started watching room {}", pid, room_id);
                Ok(None)
            } else {
                Ok(Some(ServerMessage::Error {
                    code: 404,
                    message: "Room not found".to_string(),
                    hint: None,
                }))
            }
        },

        ClientMessage::GetTurn { room_id } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            if let Some(room_handle) = state.rooms.get(room_id) {
                let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();
                let _ = room_handle.send(RoomCommand::QueryTurn {
                    player_id: pid.clone(),
                    respond_to: respond_tx,
                });

                match respond_rx.await {
                    Ok(response) => Ok(Some(response)),
                    Err(_) => Ok(None),
                }
            } else {
                Ok(Some(ServerMessage::Error {
                    code: 404,
                    message: "Room not found".to_string(),
                    hint: None,
                }))
            }
        },

        ClientMessage::ResumeGame => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            // Try to get current_room from player_hot data first
            let player_info = state.get_player_hot(pid);
            let mut room_id = player_info.and_then(|info| info.current_room.clone());

            // If not found, search through all rooms
            if room_id.is_none() {
                for entry in state.rooms.iter() {
                    let _rid = entry.key();
                    let room_handle = entry.value();

                    let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();

                    let _ = room_handle.send(RoomCommand::GetFullState {
                        player_id: pid.clone(),
                        respond_to: respond_tx,
                    });

                    match respond_rx.await {
                        Ok(ServerMessage::GameState { room_id: found_room_id, status, .. }) => {
                            if status == "in_progress" {
                                // Found the room with active game!
                                info!("Found player {} in active room {}", pid, found_room_id);
                                room_id = Some(found_room_id);
                                break;
                            } else if status == "game_over" {
                                // Game already ended
                                info!("Player {} was in ended room {}", pid, found_room_id);
                                room_id = Some(found_room_id);
                                break;
                            } else {
                                // Not in this room, continue searching
                            }
                        },
                        _ => {
                            // Not in this room, continue searching
                        },
                    }
                }
            }

            if let Some(rid) = room_id {
                if let Some(room_handle) = state.rooms.get(&rid) {
                    let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();

                    let _ = room_handle.send(RoomCommand::GetFullState {
                        player_id: pid.clone(),
                        respond_to: respond_tx,
                    });

                    match respond_rx.await {
                        Ok(state_msg) => {
                            info!("Player {} resumed game in room {}", pid, rid);
                            Ok(Some(state_msg))
                        },
                        Err(_) => Ok(Some(ServerMessage::Error {
                            code: 500,
                            message: "Failed to get game state".to_string(),
                            hint: None,
                        })),
                    }
                } else {
                    Ok(Some(ServerMessage::Error {
                        code: 404,
                        message: "Room not found".to_string(),
                        hint: Some("Your game room may have ended".to_string()),
                    }))
                }
            } else {
                Ok(Some(ServerMessage::Error {
                    code: 404,
                    message: "No active game found".to_string(),
                    hint: Some("Start a new game with quick_match".to_string()),
                }))
            }
        },

        ClientMessage::RequestAdBonus => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            let game_id_str = match state.redis.as_ref() {
                Some(redis) => match redis.lock().await.get_player_last_game(pid).await {
                    Ok(Some(id)) => {
                        info!("Found last game in Redis: {}", id);
                        Some(id)
                    },
                    Ok(None) => None,
                    Err(e) => {
                        warn!("Redis error getting last game: {}, falling back to DB", e);
                        None
                    },
                },
                None => None,
            }
            .or_else(|| None);

            let game_id_str = match game_id_str {
                Some(id) => id,
                None => match state.db.get_player_last_game(pid).await {
                    Ok(Some(id)) => id,
                    Ok(None) => {
                        return Ok(Some(ServerMessage::Error {
                            code: 404,
                            message: "No recent game found".to_string(),
                            hint: Some("Play a game first".to_string()),
                        }));
                    },
                    Err(e) => {
                        return Ok(Some(ServerMessage::Error {
                            code: 500,
                            message: format!("Database error: {}", e),
                            hint: None,
                        }));
                    },
                },
            };

            let game_outcome_redis: Option<rainstorm::redis::GameOutcome> =
                match state.redis.as_ref() {
                    Some(redis) => match redis.lock().await.get_game_outcome(&game_id_str).await {
                        Ok(Some(outcome)) => {
                            info!("Found game outcome in Redis");
                            Some(outcome)
                        },
                        Ok(None) => None,
                        Err(e) => {
                            warn!("Redis error getting game outcome: {}, falling back to DB", e);
                            None
                        },
                    },
                    None => None,
                };

            let game_outcome = match game_outcome_redis {
                Some(redis_outcome) => redis_outcome,
                None => match state.db.get_game_outcome(&game_id_str).await {
                    Ok(Some(db_outcome)) => {
                        info!("Found game outcome in DB");
                        rainstorm::redis::GameOutcome {
                            player_black: db_outcome.player_black,
                            player_white: db_outcome.player_white,
                            winner: db_outcome.winner,
                            outcome: db_outcome.outcome,
                            elo_change_black: db_outcome.elo_change_black,
                            elo_change_white: db_outcome.elo_change_white,
                            ad_bonus_claimed_by: db_outcome.ad_bonus_claimed_by,
                        }
                    },
                    Ok(None) => {
                        return Ok(Some(ServerMessage::Error {
                            code: 404,
                            message: "Game outcome not found".to_string(),
                            hint: None,
                        }));
                    },
                    Err(e) => {
                        return Ok(Some(ServerMessage::Error {
                            code: 500,
                            message: format!("Database error: {}", e),
                            hint: None,
                        }));
                    },
                },
            };

            let game_outcome = match state.redis.as_ref() {
                Some(redis) => match redis.lock().await.get_game_outcome(&game_id_str).await {
                    Ok(Some(outcome)) => {
                        info!("Found game outcome in Redis");
                        Some(outcome)
                    },
                    Ok(None) => None,
                    Err(e) => {
                        warn!("Redis error getting game outcome: {}, falling back to DB", e);
                        None
                    },
                },
                None => None,
            }
            .or_else(|| None);

            let game_outcome = match game_outcome {
                Some(outcome) => outcome,
                None => match state.db.get_game_outcome(&game_id_str).await {
                    Ok(Some(db_outcome)) => {
                        info!("Found game outcome in DB");
                        rainstorm::redis::GameOutcome {
                            player_black: db_outcome.player_black,
                            player_white: db_outcome.player_white,
                            winner: db_outcome.winner,
                            outcome: db_outcome.outcome,
                            elo_change_black: db_outcome.elo_change_black,
                            elo_change_white: db_outcome.elo_change_white,
                            ad_bonus_claimed_by: db_outcome.ad_bonus_claimed_by,
                        }
                    },
                    Ok(None) => {
                        return Ok(Some(ServerMessage::Error {
                            code: 404,
                            message: "Game outcome not found".to_string(),
                            hint: None,
                        }));
                    },
                    Err(e) => {
                        return Ok(Some(ServerMessage::Error {
                            code: 500,
                            message: format!("Database error: {}", e),
                            hint: None,
                        }));
                    },
                },
            };

            let is_player_white = game_outcome.player_white == *pid;
            let is_player_black = game_outcome.player_black == *pid;

            if !is_player_white && !is_player_black {
                return Ok(Some(ServerMessage::Error {
                    code: 403,
                    message: "You were not in this game".to_string(),
                    hint: None,
                }));
            }

            if game_outcome.ad_bonus_claimed_by.contains(pid) {
                return Ok(Some(ServerMessage::Error {
                    code: 409,
                    message: "Already claimed bonus for this game".to_string(),
                    hint: None,
                }));
            }

            let player_is_winner = game_outcome.winner.as_ref().map(|w| w == pid).unwrap_or(false);

            let result_type = if game_outcome.outcome == "draw" {
                "draw"
            } else if player_is_winner {
                "win"
            } else {
                "loss"
            };

            // Get stored ELO change from game outcome (calculated at game end, not recalculated)
            let stored_elo_change = if is_player_white {
                game_outcome.elo_change_white
            } else {
                game_outcome.elo_change_black
            };

            // Calculate bonus and total change using stored ELO change
            // Win: bonus = elo_change (100%), total = elo_change (game) + elo_change (bonus) = 200%
            // Loss: bonus = abs(elo_change) * 50%, total = elo_change (game) + abs(elo_change)/2 (bonus) = 50%
            // Draw: bonus = 0, total = 0
            let (bonus, total_change) = if game_outcome.outcome == "draw" {
                (0, 0)
            } else if stored_elo_change > 0 {
                // Player won: bonus = 100% of elo_change
                // total = game_elo_change + bonus = stored_elo_change + stored_elo_change = 2 * stored_elo_change
                let bonus = stored_elo_change;
                let total_change = stored_elo_change + bonus;
                (bonus, total_change)
            } else {
                // Player lost: bonus = 50% of |elo_change|
                // total = game_elo_change + bonus = stored_elo_change + |stored_elo_change|/2 = 0.5 * stored_elo_change
                let bonus = stored_elo_change.abs() / 2;
                let total_change = stored_elo_change + bonus;
                (bonus, total_change)
            };

            // Get current ELO from database for display
            let current_elo = if is_player_white {
                state.db.get_elo(&game_outcome.player_white).await
            } else {
                state.db.get_elo(&game_outcome.player_black).await
            };
            let elo_before = current_elo;
            let elo_after = current_elo + total_change;

            info!("Ad bonus: player={}, game={}, stored_elo_change={}, bonus={}, total_change={}, {} -> {}",
                pid, game_id_str, stored_elo_change, bonus, total_change, elo_before, elo_after);

            let _ = state
                .db
                .update_stats(pid, rainstorm::db::GameResult::from_str(result_type), total_change)
                .await;

            let claimed = match state.db.claim_ad_bonus(&game_id_str, pid).await {
                Ok(claimed) => claimed,
                Err(e) => {
                    return Ok(Some(ServerMessage::Error {
                        code: 500,
                        message: format!("Database error: {}", e),
                        hint: None,
                    }));
                },
            };

            if !claimed {
                return Ok(Some(ServerMessage::Error {
                    code: 409,
                    message: "Failed to claim bonus".to_string(),
                    hint: None,
                }));
            }

            if let Some(ref redis) = state.redis {
                if let Err(e) = redis.lock().await.mark_ad_bonus_applied(&game_id_str, pid).await {
                    warn!("Failed to mark ad bonus in Redis: {}", e);
                }
            }

            info!("Ad bonus: player={}, game={}, stored_elo_change={}, bonus={}, total_change={}, {} -> {}",
                pid, game_id_str, stored_elo_change, bonus, total_change, elo_before, elo_after);

            // Calculate multiplier for display (1.0 for draw, 2.0 for win, 0.5 for loss)
            let display_multiplier = if game_outcome.outcome == "draw" {
                1.0
            } else if stored_elo_change > 0 {
                2.0
            } else {
                0.5
            };

            Ok(Some(ServerMessage::AdBonusApplied {
                game_id: game_id_str,
                multiplier: display_multiplier,
                base_change: stored_elo_change,
                bonus,
                elo_before,
                elo_after,
                outcome: result_type.to_string(),
            }))
        },

        ClientMessage::ListPendingGames => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            let mut pending_games = Vec::new();

            for entry in state.rooms.iter() {
                let room_id = entry.key();
                let room_handle = entry.value().clone();

                let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();
                let _ = room_handle.send(RoomCommand::GetFullState {
                    player_id: pid.clone(),
                    respond_to: respond_tx,
                });

                match respond_rx.await {
                    Ok(ServerMessage::GameState {
                        room_id: game_room_id,
                        status,
                        board,
                        your_color,
                        opponent_id,
                        opponent_elo,
                        opponent_country,
                        opponent_nickname,
                        opponent_rank_name,
                        opponent_color: _,
                        next_turn,
                        move_number,
                        move_numbers: _,
                        ..
                    }) => {
                        // Only include in-progress games
                        if status != "in_progress" {
                            continue;
                        }
                        let next_turn_str = next_turn.unwrap_or_else(|| "black".to_string());
                        let opponent_elo = state.db.get_elo(&opponent_id).await;
                        let opponent_country_code =
                            Some(rainstorm::geo::get_country_from_ip(&opponent_id).0);

                        pending_games.push(rainstorm::PendingGameInfo {
                            game_id: game_room_id,
                            board: board.into_iter().map(|v| v as u8).collect(),
                            your_color,
                            opponent_id,
                            opponent_elo,
                            opponent_country: opponent_country_code,
                            opponent_nickname,
                            opponent_rank_name,
                            next_turn: next_turn_str,
                            move_number,
                            remaining_seconds: None,
                        });
                    },
                    _ => {},
                }
            }

            Ok(Some(ServerMessage::ListPendingGamesResponse { games: pending_games }))
        },

        ClientMessage::Reconnect { game_id } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;
            info!("[Reconnect] Player {} requesting reconnect to game {}", pid, game_id);

            if let Some(room_handle) = state.rooms.get(&*game_id) {
                info!("[Reconnect] Found room in memory, registering player WebSocket sender");

                // First, register/update the player's WebSocket sender
                let _ = room_handle
                    .send(RoomCommand::Reconnect { player_id: pid.clone(), tx: tx.clone() });

                // Then get the full game state
                info!("[Reconnect] Sending GetFullState command");
                let (respond_tx, respond_rx) = tokio::sync::oneshot::channel();
                let _ = room_handle.send(RoomCommand::GetFullState {
                    player_id: pid.clone(),
                    respond_to: respond_tx,
                });

                match respond_rx.await {
                    Ok(state_msg) => {
                        info!(
                            "[Reconnect] Received state message type: {:?}",
                            std::mem::discriminant(&state_msg)
                        );
                        match state_msg {
                            ServerMessage::GameState {
                                room_id,
                                status,
                                board,
                                your_color,
                                opponent_id,
                                opponent_elo,
                                opponent_country,
                                opponent_nickname,
                                opponent_rank_name,
                                opponent_color,
                                next_turn,
                                can_move,
                                move_number,
                                move_numbers,
                                time_limit,
                                remaining_time,
                                winner,
                                reason,
                                winning_line,
                                ad_bonus_available,
                                elo_before,
                                base_change,
                                bonus,
                                elo_after,
                            } => {
                                info!("[Reconnect] GameState: room={}, status={}, board_len={}, your_color={}, opponent={}, move_number={}",
                                      room_id, status, board.len(), your_color, opponent_id, move_number);
                                let game_state = Box::new(ServerMessage::GameState {
                                    room_id,
                                    status,
                                    board,
                                    your_color,
                                    opponent_id,
                                    opponent_elo,
                                    opponent_country,
                                    opponent_nickname,
                                    opponent_rank_name,
                                    opponent_color,
                                    next_turn,
                                    can_move,
                                    move_number,
                                    move_numbers,
                                    time_limit,
                                    remaining_time,
                                    winner,
                                    reason,
                                    winning_line,
                                    ad_bonus_available,
                                    elo_before,
                                    base_change,
                                    bonus,
                                    elo_after,
                                });
                                Ok(Some(ServerMessage::ReconnectResponse {
                                    game_id: game_id.clone(),
                                    game_state: Some(game_state),
                                }))
                            },
                            other => {
                                warn!(
                                    "[Reconnect] Unexpected message type: {:?}",
                                    std::mem::discriminant(&other)
                                );
                                Ok(Some(ServerMessage::ReconnectResponse {
                                    game_id: game_id.clone(),
                                    game_state: None,
                                }))
                            },
                        }
                    },
                    Err(e) => {
                        error!("[Reconnect] Failed to receive game state: {}", e);
                        Ok(Some(ServerMessage::Error {
                            code: 500,
                            message: format!("Failed to get game state: {}", e),
                            hint: None,
                        }))
                    },
                }
            } else {
                warn!("[Reconnect] Room {} not found in memory for player {}", game_id, pid);

                // 尝试从 Redis 恢复游戏状态
                if let Some(ref redis) = state.redis {
                    let redis_guard = redis.lock().await;
                    match redis_guard.get_game_state(&game_id).await {
                        Ok(Some(snapshot)) => {
                            // Also try to get game outcome for ELO info
                            let outcome =
                                redis_guard.get_game_outcome(&game_id).await.ok().flatten();
                            drop(redis_guard);
                            info!("[Reconnect] Found game state in Redis for room {}", game_id);
                            let pid_str = pid.clone();
                            return Ok(Some(
                                build_reconnect_from_finished_game(
                                    &snapshot,
                                    outcome.as_ref(),
                                    &game_id,
                                    &pid_str,
                                    &state.db,
                                )
                                .await,
                            ));
                        },
                        Ok(None) => {
                            drop(redis_guard);
                            info!("[Reconnect] Game {} not found in Redis either", game_id);
                        },
                        Err(e) => {
                            drop(redis_guard);
                            error!("[Reconnect] Failed to get game state from Redis: {}", e);
                        },
                    }
                }

                Ok(Some(ServerMessage::ReconnectResponse {
                    game_id: game_id.clone(),
                    game_state: None,
                }))
            }
        },

        ClientMessage::EnableNickname => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            match state.db.enable_nickname(pid).await {
                Ok(true) => {
                    info!("Player {} enabled nickname feature", pid);
                    Ok(Some(ServerMessage::NicknameEnabled {
                        success: true,
                        message: "Nickname feature enabled! You can now set your nickname."
                            .to_string(),
                    }))
                },
                Ok(false) => {
                    info!("Player {} nickname already enabled", pid);
                    Ok(Some(ServerMessage::NicknameEnabled {
                        success: true,
                        message: "Nickname feature was already enabled.".to_string(),
                    }))
                },
                Err(e) => {
                    error!("Failed to enable nickname for player {}: {}", pid, e);
                    Ok(Some(ServerMessage::NicknameEnabled {
                        success: false,
                        message: format!("Failed to enable nickname: {}", e),
                    }))
                },
            }
        },

        ClientMessage::SetNickname { nickname, signature } => {
            let pid = player_id.as_ref().ok_or("Not authenticated")?;

            // Get player's public key for signature verification
            let player_info = state.get_player_hot(pid).ok_or("Player not found")?;
            let public_key_hex = &player_info.public_key;

            // Log comparison - player_id from message vs public_key from hot cache
            tracing::info!("[Nickname] Player ID (from message): {}", pid);
            tracing::info!("[Nickname] Public key from hot cache: {}", public_key_hex);
            tracing::info!("[Nickname] Are they equal? {}", pid == public_key_hex);
            tracing::info!(
                "[Nickname] PID len: {}, PubKey len: {}",
                pid.len(),
                public_key_hex.len()
            );

            // DEBUG: Log first/last 16 chars of each for comparison
            let pid_preview = if pid.len() > 16 {
                format!("{}...{}", &pid[..8], &pid[pid.len() - 8..])
            } else {
                pid.clone()
            };
            let pk_preview = if public_key_hex.len() > 16 {
                format!(
                    "{}...{}",
                    &public_key_hex[..8],
                    &public_key_hex[public_key_hex.len() - 8..]
                )
            } else {
                public_key_hex.clone()
            };
            tracing::info!("[Nickname] PID preview: {}", pid_preview);
            tracing::info!("[Nickname] PubKey preview: {}", pk_preview);

            // Verify signature: signature should be sign("nickname:{nickname}")
            let message_to_verify = format!("nickname:{}", nickname);
            tracing::info!("[Nickname] Message to verify: '{}'", message_to_verify);
            tracing::info!(
                "[Nickname] Message bytes length: {}",
                message_to_verify.as_bytes().len()
            );

            let is_valid = state.crypto.verify_signature(
                message_to_verify.as_bytes(),
                &signature,
                public_key_hex,
            );

            tracing::info!("[Nickname] Signature verification result: {}", is_valid);

            if !is_valid {
                return Ok(Some(ServerMessage::NicknameSet {
                    success: false,
                    nickname: None,
                    message: "Invalid signature for nickname.".to_string(),
                }));
            }

            // Validate nickname
            let nickname = nickname.trim();
            if nickname.is_empty() {
                return Ok(Some(ServerMessage::NicknameSet {
                    success: false,
                    nickname: None,
                    message: "Nickname cannot be empty.".to_string(),
                }));
            }

            if nickname.len() > 50 {
                return Ok(Some(ServerMessage::NicknameSet {
                    success: false,
                    nickname: None,
                    message: "Nickname must be 50 characters or less.".to_string(),
                }));
            }

            // Check if nickname is available
            match state.db.is_nickname_available(nickname).await {
                Ok(false) => {
                    return Ok(Some(ServerMessage::NicknameSet {
                        success: false,
                        nickname: None,
                        message: "This nickname is already taken.".to_string(),
                    }));
                },
                Ok(true) => {
                    // Nickname is available, proceed to set it
                },
                Err(e) => {
                    return Ok(Some(ServerMessage::NicknameSet {
                        success: false,
                        nickname: None,
                        message: format!("Database error: {}", e),
                    }));
                },
            }

            match state.db.set_nickname(pid, nickname).await {
                Ok(true) => {
                    info!("Player {} set nickname to '{}'", pid, nickname);
                    Ok(Some(ServerMessage::NicknameSet {
                        success: true,
                        nickname: Some(nickname.to_string()),
                        message: "Nickname set successfully!".to_string(),
                    }))
                },
                Ok(false) => Ok(Some(ServerMessage::NicknameSet {
                    success: false,
                    nickname: None,
                    message: "Failed to set nickname. You may not have enabled nickname feature."
                        .to_string(),
                })),
                Err(e) => {
                    error!("Failed to set nickname for player {}: {}", pid, e);
                    Ok(Some(ServerMessage::NicknameSet {
                        success: false,
                        nickname: None,
                        message: format!("Database error: {}", e),
                    }))
                },
            }
        },
    }
}

/// WebSocket handler
async fn ws_handler(
    req: HttpRequest,
    stream: web::Payload,
    state: web::Data<AppState>,
) -> Result<HttpResponse, actix_web::Error> {
    let ip =
        req.peer_addr().map(|addr| addr.ip().to_string()).unwrap_or_else(|| "unknown".to_string());

    info!("New WebSocket connection from {}", ip);

    let (response, session, msg_stream) = actix_ws::handle(&req, stream)?;

    actix_web::rt::spawn(handle_ws_session(session, msg_stream, state, ip));

    Ok(response)
}

/// Health check handler
async fn health_handler() -> impl Responder {
    web::Json(serde_json::json!({
        "status": "healthy",
        "version": VERSION,
        "timestamp": chrono::Utc::now().to_rfc3339(),
    }))
}

/// Room info for list response
#[derive(serde::Serialize)]
struct RoomListItem {
    room_id: String,
    player_black: String,
    player_white: String,
    elo_black: i32,
    elo_white: i32,
    move_number: u32,
    game_over: bool,
    spectator_count: usize,
}

/// Rooms list response
#[derive(serde::Serialize)]
struct RoomsListResponse {
    count: usize,
    rooms: Vec<RoomListItem>,
}

/// Handler to list all active rooms for spectators
async fn rooms_list_handler(state: web::Data<AppState>) -> impl Responder {
    let mut rooms = Vec::new();

    for entry in state.rooms.iter() {
        let room_handle = entry.value().clone();

        if let Some(response_rx) = room_handle.query_room_info() {
            if let Ok(Some(room_info)) = response_rx.await {
                rooms.push(RoomListItem {
                    room_id: room_info.room_id,
                    player_black: room_info.player_black,
                    player_white: room_info.player_white,
                    elo_black: room_info.elo_black,
                    elo_white: room_info.elo_white,
                    move_number: room_info.move_number,
                    game_over: room_info.game_over,
                    spectator_count: room_info.spectator_count,
                });
            }
        }
    }

    web::Json(RoomsListResponse { count: rooms.len(), rooms })
}

/// Handler to get room details by ID
async fn room_detail_handler(
    path: web::Path<String>,
    state: web::Data<AppState>,
) -> actix_web::Result<web::Json<Option<RoomDetailInfo>>> {
    let room_id = path.into_inner();

    if let Some(room_handle) = state.rooms.get(&room_id) {
        if let Some(response_rx) = room_handle.query_room_detail() {
            if let Ok(Some(detail)) = response_rx.await {
                return Ok(web::Json(Some(detail)));
            }
        }
    }

    Ok(web::Json(None))
}

/// Metrics handler
async fn metrics_handler(state: web::Data<AppState>) -> String {
    rainstorm::metrics::encode_metrics(&state.metrics.0).await
}

#[actix_web::main]
async fn main() -> std::io::Result<()> {
    // Initialize logging
    let log_dir = std::env::current_dir().unwrap_or_else(|_| std::path::PathBuf::from("/tmp"));
    let log_path = log_dir.join("logs");
    let _ = std::fs::create_dir_all(&log_path);

    let file_appender = rolling::hourly(&log_path, "rainstorm");
    let (file_writer, _guard) = tracing_appender::non_blocking(file_appender);

    tracing_subscriber::fmt()
        .with_thread_ids(true)
        .with_ansi(false)
        .with_writer(file_writer)
        .init();

    info!("Starting Rainstorm Server v{}", VERSION);

    let config = Config::load().unwrap_or_else(|_| {
        warn!("Failed to load config, using defaults");
        Config::default_with_port(8765)
    });
    info!("Config loaded");

    // Initialize crypto
    let crypto = CryptoService::new().expect("Failed to init crypto");

    // Connect database (no mutex needed - sqlx pool handles concurrency)
    let db = Arc::new(
        PlayerDatabase::new(
            &config.database.host,
            config.database.port,
            &config.database.username,
            &config.database.password,
            &config.database.database,
        )
        .await
        .expect("Failed to connect to database"),
    );
    info!("Connected to PostgreSQL database");

    // Connect Redis
    let redis_config = RedisConfig {
        host: config.redis.host.clone(),
        port: config.redis.port,
        password: config.redis.password.clone(),
        db: config.redis.db,
        game_state_ttl_seconds: config.game.game_state_ttl_seconds,
        outcome_ttl_seconds: config.redis.outcome_ttl_seconds,
    };

    let redis_service =
        match RedisService::new(&redis_config, config.game.game_state_ttl_seconds).await {
            Ok(redis) => {
                info!("Connected to Redis");
                Some(Arc::new(TokioMutex::new(redis)))
            },
            Err(e) => {
                warn!("Failed to connect to Redis: {}. Game state persistence disabled.", e);
                None
            },
        };

    // Create room registry
    let rooms: RoomRegistry = Arc::new(DashMap::new());

    // Create metrics
    let (metrics, _guard) = rainstorm::metrics::SharedMetrics::new();
    let metrics_clone = metrics.clone();

    // Create room manager
    let (room_manager_service, room_manager_tx) = RoomManagerService::new(
        db.clone(),
        redis_service.clone(),
        config.room.cleanup_delay_seconds,
        Some(metrics.clone()),
        config.game.move_timeout_seconds,
    );
    let room_manager_handle = RoomManagerHandle::new(room_manager_tx);

    actix_web::rt::spawn(room_manager_service.run());
    info!("RoomManager service started");

    // Create matchmaking
    let matchmaking_config = MatchmakingConfig {
        max_elo_diff: config.matchmaking.max_elo_diff,
        max_wait_seconds: config.matchmaking.max_wait_seconds,
        queue_check_interval_ms: config.matchmaking.queue_check_interval_ms,
        elo_expansion_rate: 10,
        base_elo_diff: 100,
    };

    let (matchmaking_service, matchmaking_tx) =
        MatchmakingService::new(matchmaking_config, room_manager_handle.clone());
    let matchmaking_handle = MatchmakingHandle::new(matchmaking_tx.clone());

    actix_web::rt::spawn(matchmaking_service.run());
    info!("MatchmakingService started");

    // Start matchmaking processing loop
    let matchmaking_handle_for_process = matchmaking_handle.clone();
    actix_web::rt::spawn(async move {
        let mut interval = tokio::time::interval(Duration::from_millis(500));
        loop {
            interval.tick().await;
            let _ = matchmaking_handle_for_process.send(MatchmakingCommand::Process);
        }
    });

    // Create app state
    let state = web::Data::new(AppState {
        rooms: rooms.clone(),
        players_hot: create_player_hot_registry(),
        crypto: Arc::new(crypto),
        db,
        redis: redis_service,
        matchmaking_handle: matchmaking_handle.clone(),
        room_manager_handle: room_manager_handle.clone(),
        config: Arc::new(config.clone()),
        metrics: metrics.clone(),
    });

    // Start HTTP server
    let server = HttpServer::new(move || {
        App::new()
            .app_data(state.clone())
            .service(web::resource("/ws").to(ws_handler))
            .service(web::resource("/health").to(health_handler))
            .service(web::resource("/metrics").to(metrics_handler))
            .service(web::resource("/rooms").to(rooms_list_handler))
            .service(web::resource("/rooms/{id}").to(room_detail_handler))
    })
    .bind(format!("{}:{}", config.server.host, config.server.port))?
    .workers(16)
    .max_connections(50000)
    .shutdown_timeout(30);

    info!("Server listening on {}:{}", config.server.host, config.server.port);

    server.run().await
}
