use anyhow::{Context, Result};
use futures::{SinkExt, StreamExt};
use serde::{Deserialize, Serialize};
use thiserror::Error;
use tokio::net::TcpStream;
use tokio::time::{timeout, Duration};
use tokio_tungstenite::connect_async_with_config;
use tokio_tungstenite::tungstenite::client::IntoClientRequest;
use tokio_tungstenite::tungstenite::protocol::WebSocketConfig;
use tokio_tungstenite::tungstenite::Message;
use tokio_tungstenite::WebSocketStream;
use tracing::{debug, info, warn};
use url::Url;

use crate::config::{AI_THINK_DELAY_MS, DEFAULT_SERVER_URL, WEBSOCKET_RECEIVE_TIMEOUT_SECS};

#[derive(Debug, Error, Clone)]
pub enum WsClientError {
    #[error("WebSocket not connected")]
    NotConnected,
    #[error("Connection closed by server")]
    ConnectionClosed,
    #[error("JSON parse error: {0}")]
    JsonParseError(String),
    #[error("Timeout waiting for response")]
    Timeout,
    #[error("Server error: code={code}, message={message}")]
    ServerError { code: i32, message: String },
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct Point {
    pub x: u8,
    pub y: u8,
}

impl Point {
    pub fn new(x: u8, y: u8) -> Self {
        Self { x, y }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "lowercase")]
pub enum Stone {
    #[serde(alias = "empty")]
    Empty = 0,
    #[serde(alias = "black")]
    Black = 1,
    #[serde(alias = "white")]
    White = 2,
}

impl Stone {
    pub fn is_white(self) -> bool {
        self == Stone::White
    }

    pub fn opponent(self) -> Stone {
        match self {
            Stone::Empty => Stone::Empty,
            Stone::Black => Stone::White,
            Stone::White => Stone::Black,
        }
    }

    pub fn from_str_safe(s: &str) -> Self {
        match s.to_lowercase().as_str() {
            "white" | "w" => Stone::White,
            "black" | "b" => Stone::Black,
            _ => Stone::Empty,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TurnInfo {
    pub room_id: String,
    pub next_player: String,
    pub can_move: bool,
}

impl TurnInfo {
    pub fn from_json(value: &serde_json::Value) -> Option<Self> {
        Some(Self {
            room_id: value["room_id"].as_str()?.to_string(),
            next_player: value["next_player"].as_str()?.to_string(),
            can_move: value["can_move"].as_bool().unwrap_or(false),
        })
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(tag = "type")]
pub enum ClientMessage {
    #[serde(rename = "handshake")]
    Handshake { public_key: String, timestamp: i64 },
    #[serde(rename = "create_room")]
    CreateRoom { variant: String },
    #[serde(rename = "join_room")]
    JoinRoom { room_id: String },
    #[serde(rename = "quick_match")]
    QuickMatch { variant: String },
    #[serde(rename = "cancel_match")]
    CancelMatch,
    #[serde(rename = "get_stats")]
    GetStats { player_id: Option<String> },
    #[serde(rename = "get_leaderboard")]
    GetLeaderboard { limit: Option<u32> },
    #[serde(rename = "get_game_history")]
    GetGameHistory { player_id: Option<String>, limit: Option<u32> },
    #[serde(rename = "make_move")]
    MakeMove { room_id: String, x: u8, y: u8 },
    #[serde(rename = "resign")]
    Resign { room_id: String },
    #[serde(rename = "ping")]
    Ping { timestamp: i64 },
    #[serde(rename = "get_turn")]
    GetTurn { room_id: String },
    #[serde(rename = "request_ad_bonus")]
    RequestAdBonus,
    #[serde(rename = "resume_game")]
    ResumeGame,
    #[serde(rename = "set_nickname")]
    SetNickname { nickname: String, signature: String },
}

pub struct WebSocketClient {
    url: String,
    player_id: Option<String>,
    room_id: Option<String>,
    ws_stream: Option<WebSocketStream<tokio_tungstenite::MaybeTlsStream<TcpStream>>>,
}

impl WebSocketClient {
    pub fn new(server_url: &str) -> Result<Self> {
        Ok(Self {
            url: server_url.to_string(),
            player_id: None,
            room_id: None,
            ws_stream: None,
        })
    }

    pub async fn connect(&mut self) -> Result<()> {
        let url_str = if self.url.ends_with("/ws") {
            self.url.clone()
        } else {
            format!("{}/ws", self.url.trim_end_matches('/'))
        };

        let url =
            Url::parse(&url_str).with_context(|| format!("Invalid WebSocket URL: {}", url_str))?;

        let mut request =
            url.into_client_request().context("Failed to create WebSocket request")?;

        request.headers_mut().insert("User-Agent", "gomoku-bot/0.1".parse()?);

        let config = WebSocketConfig::default();
        let (ws_stream, response) = connect_async_with_config(request, Some(config), false)
            .await
            .with_context(|| format!("Failed to connect to {}", url_str))?;

        info!("Connected to {}, response status: {}", url_str, response.status());

        self.ws_stream = Some(ws_stream);
        Ok(())
    }

    pub async fn reconnect(&mut self) -> Result<()> {
        info!("Attempting to reconnect...");
        self.ws_stream = None;
        self.connect().await?;
        info!("Reconnected successfully");
        Ok(())
    }

    pub async fn handshake(&mut self, public_key: &str) -> Result<(String, String, u32)> {
        if self.ws_stream.is_none() {
            self.connect().await?;
        }

        let msg = ClientMessage::Handshake {
            public_key: public_key.to_string(),
            timestamp: chrono::Utc::now().timestamp(),
        };

        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;

        let response = self
            .receive()
            .await
            .ok_or_else(|| anyhow::anyhow!("Handshake: no response from server"))?;

        let msg_type = response["type"]
            .as_str()
            .ok_or_else(|| anyhow::anyhow!("Handshake response missing type field"))?;

        match msg_type {
            "handshake_ok" => {
                let server_public_key = response["server_public_key"]
                    .as_str()
                    .ok_or_else(|| anyhow::anyhow!("Missing server_public_key"))?
                    .to_string();
                let player_id = response["your_id"]
                    .as_str()
                    .ok_or_else(|| anyhow::anyhow!("Missing your_id"))?
                    .to_string();
                let elo = response["your_elo"]
                    .as_u64()
                    .ok_or_else(|| anyhow::anyhow!("Missing your_elo"))?
                    as u32;

                self.player_id = Some(player_id.clone());
                info!("Handshake successful, player_id: {}, Elo: {}", player_id, elo);
                Ok((server_public_key, player_id, elo))
            },
            "error" => {
                let code = response["code"].as_i64().unwrap_or(0) as i32;
                let message = response["message"].as_str().unwrap_or("unknown").to_string();
                Err(anyhow::anyhow!("Handshake failed [{}]: {}", code, message))
            },
            _ => Err(anyhow::anyhow!("Unexpected response during handshake: {}", msg_type)),
        }
    }

    pub async fn create_room(&mut self, variant: &str) -> Result<String> {
        let msg = ClientMessage::CreateRoom { variant: variant.to_string() };

        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent create_room request for variant: {}", variant);

        let response = self
            .receive()
            .await
            .ok_or_else(|| anyhow::anyhow!("Create room: no response from server"))?;

        let msg_type = response["type"]
            .as_str()
            .ok_or_else(|| anyhow::anyhow!("Create room response missing type field"))?;

        match msg_type {
            "room_created" => {
                let room_id = response["room_id"]
                    .as_str()
                    .ok_or_else(|| anyhow::anyhow!("Missing room_id"))?
                    .to_string();
                self.room_id = Some(room_id.clone());
                info!("Room created: {}", room_id);
                Ok(room_id)
            },
            "error" => {
                let code = response["code"].as_i64().unwrap_or(0) as i32;
                let message = response["message"].as_str().unwrap_or("unknown").to_string();
                Err(anyhow::anyhow!("Create room failed [{}]: {}", code, message))
            },
            _ => Err(anyhow::anyhow!("Unexpected response during create_room: {}", msg_type)),
        }
    }

    pub async fn join_room(
        &mut self,
        room_id: &str,
    ) -> Result<(String, Option<String>, u32, String)> {
        let msg = ClientMessage::JoinRoom { room_id: room_id.to_string() };

        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent join_room request for: {}", room_id);

        let response = self
            .receive()
            .await
            .ok_or_else(|| anyhow::anyhow!("Join room: no response from server"))?;

        let msg_type = response["type"]
            .as_str()
            .ok_or_else(|| anyhow::anyhow!("Join room response missing type field"))?;

        match msg_type {
            "room_joined" => {
                let returned_room_id = response["room_id"]
                    .as_str()
                    .ok_or_else(|| anyhow::anyhow!("Missing room_id"))?
                    .to_string();
                let opponent_id = response["opponent_id"].as_str().map(|s| s.to_string());
                let opponent_elo = response["opponent_elo"]
                    .as_u64()
                    .ok_or_else(|| anyhow::anyhow!("Missing opponent_elo"))?
                    as u32;
                let color = response["color"]
                    .as_str()
                    .ok_or_else(|| anyhow::anyhow!("Missing color"))?
                    .to_string();

                self.room_id = Some(returned_room_id.clone());
                info!("Joined room: {}, color: {}", returned_room_id, color);
                Ok((returned_room_id, opponent_id, opponent_elo, color))
            },
            "error" => {
                let code = response["code"].as_i64().unwrap_or(0) as i32;
                let message = response["message"].as_str().unwrap_or("unknown").to_string();
                Err(anyhow::anyhow!("Join room failed [{}]: {}", code, message))
            },
            _ => Err(anyhow::anyhow!("Unexpected response during join_room: {}", msg_type)),
        }
    }

    pub async fn quick_match(&mut self, variant: &str) -> Result<()> {
        let msg = ClientMessage::QuickMatch { variant: variant.to_string() };

        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent quick_match request for variant: {}", variant);
        Ok(())
    }

    pub async fn cancel_match(&mut self) -> Result<()> {
        let msg = ClientMessage::CancelMatch;
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent cancel_match request");
        Ok(())
    }

    pub async fn get_stats(&mut self, player_id: Option<&str>) -> Result<()> {
        let msg = ClientMessage::GetStats { player_id: player_id.map(|s| s.to_string()) };

        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent get_stats request");
        Ok(())
    }

    pub async fn get_leaderboard(&mut self, limit: Option<u32>) -> Result<()> {
        let msg = ClientMessage::GetLeaderboard { limit };
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent get_leaderboard request");
        Ok(())
    }

    pub async fn get_game_history(
        &mut self,
        player_id: Option<&str>,
        limit: Option<u32>,
    ) -> Result<()> {
        let msg =
            ClientMessage::GetGameHistory { player_id: player_id.map(|s| s.to_string()), limit };

        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent get_game_history request");
        Ok(())
    }

    pub async fn send_move(&mut self, room_id: &str, x: u8, y: u8) -> Result<()> {
        let msg = ClientMessage::MakeMove { room_id: room_id.to_string(), x, y };

        let json = serde_json::to_string(&msg)?;
        debug!("Sending move: ({}, {}) in room {}", x, y, room_id);
        self.send_raw(&json).await?;
        Ok(())
    }

    pub async fn resign(&mut self, room_id: &str) -> Result<()> {
        let msg = ClientMessage::Resign { room_id: room_id.to_string() };
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        info!("Sent resign for room: {}", room_id);
        Ok(())
    }

    pub async fn set_nickname(&mut self, nickname: &str, signature: &str) -> Result<Option<bool>> {
        let msg = ClientMessage::SetNickname {
            nickname: nickname.to_string(),
            signature: signature.to_string(),
        };
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        info!("Sent set_nickname: {}", nickname);

        // Wait for nickname_set response
        let response = self
            .receive()
            .await
            .ok_or_else(|| anyhow::anyhow!("set_nickname: no response from server"))?;

        let msg_type = response["type"]
            .as_str()
            .ok_or_else(|| anyhow::anyhow!("set_nickname response missing type field"))?;

        match msg_type {
            "nickname_set" => {
                let success = response["success"].as_bool().unwrap_or(false);
                if success {
                    info!("Nickname set successfully!");
                    Ok(Some(true))
                } else {
                    let message = response["message"].as_str().unwrap_or("unknown");
                    warn!("Failed to set nickname: {}", message);
                    Ok(Some(false))
                }
            },
            "error" => {
                let code = response["code"].as_i64().unwrap_or(0) as i32;
                let message = response["message"].as_str().unwrap_or("unknown").to_string();
                Err(anyhow::anyhow!("Set nickname failed [{}]: {}", code, message))
            },
            _ => Err(anyhow::anyhow!("Unexpected response during set_nickname: {}", msg_type)),
        }
    }

    pub async fn ping(&mut self) -> Result<i64> {
        let timestamp = chrono::Utc::now().timestamp();
        let msg = ClientMessage::Ping { timestamp };
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;

        let response =
            self.receive().await.ok_or_else(|| anyhow::anyhow!("Ping: no response from server"))?;

        let msg_type = response["type"]
            .as_str()
            .ok_or_else(|| anyhow::anyhow!("Ping response missing type field"))?;

        match msg_type {
            "pong" => {
                let ts = response["timestamp"]
                    .as_i64()
                    .ok_or_else(|| anyhow::anyhow!("Missing timestamp in pong"))?;
                Ok(ts)
            },
            _ => Err(anyhow::anyhow!("Unexpected response during ping: {}", msg_type)),
        }
    }

    pub async fn get_turn(&mut self, room_id: &str) -> Result<()> {
        let msg = ClientMessage::GetTurn { room_id: room_id.to_string() };
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent get_turn request for room: {}", room_id);
        Ok(())
    }

    pub async fn request_ad_bonus(&mut self) -> Result<()> {
        let msg = ClientMessage::RequestAdBonus;
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent request_ad_bonus request");
        Ok(())
    }

    /// Resume game after reconnect - get current game state
    pub async fn resume_game(&mut self) -> Result<()> {
        let msg = ClientMessage::ResumeGame;
        let json = serde_json::to_string(&msg)?;
        self.send_raw(&json).await?;
        debug!("Sent resume_game request");
        Ok(())
    }

    pub async fn send_raw(&mut self, message: &str) -> Result<()> {
        if let Some(ref mut ws) = self.ws_stream {
            ws.send(Message::Text(message.to_string()))
                .await
                .context("Failed to send WebSocket message")?;
        }
        Ok(())
    }

    pub async fn receive(&mut self) -> Option<serde_json::Value> {
        let timeout_duration = Duration::from_secs(WEBSOCKET_RECEIVE_TIMEOUT_SECS);

        if let Some(ref mut ws) = self.ws_stream {
            loop {
                let result = timeout(timeout_duration, ws.next()).await;

                match result {
                    Ok(Some(Ok(Message::Text(text)))) => {
                        debug!("WS received: {}", text);
                        match serde_json::from_str::<serde_json::Value>(&text) {
                            Ok(value) => {
                                debug!(
                                    "WS parsed: type={}",
                                    value["type"].as_str().unwrap_or("unknown")
                                );
                                return Some(value);
                            },
                            Err(e) => {
                                warn!("Failed to parse JSON: {}", e);
                                continue;
                            },
                        }
                    },
                    Ok(Some(Ok(Message::Close(reason)))) => {
                        info!("Server closed connection: {:?}", reason);
                        return None;
                    },
                    Ok(Some(Ok(Message::Ping(_)))) => {
                        continue;
                    },
                    Ok(Some(Ok(Message::Pong(_)))) => {
                        continue;
                    },
                    Ok(Some(Ok(Message::Binary(_)))) => {
                        continue;
                    },
                    Ok(Some(Ok(Message::Frame(_)))) => {
                        continue;
                    },
                    Ok(Some(Err(e))) => {
                        warn!("WebSocket error: {}", e);
                        return None;
                    },
                    Ok(None) => {
                        return None;
                    },
                    Err(_) => {
                        debug!("WebSocket receive timeout");
                        continue;
                    },
                }
            }
        }
        None
    }

    pub fn set_player_id(&mut self, id: String) {
        self.player_id = Some(id);
    }

    pub fn player_id(&self) -> Option<&str> {
        self.player_id.as_deref()
    }

    pub fn set_room_id(&mut self, id: String) {
        self.room_id = Some(id);
    }

    pub fn room_id(&self) -> Option<&str> {
        self.room_id.as_deref()
    }

    pub fn clear_room(&mut self) {
        self.room_id = None;
    }

    pub fn is_connected(&self) -> bool {
        self.ws_stream.is_some()
    }
}
