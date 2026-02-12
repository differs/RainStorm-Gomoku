//! Redis cache service for game state and outcomes
//!
//! This module provides Redis-based caching for:
//! - Game state storage and retrieval
//! - Game outcome caching with TTL
//! - Connection pooling for concurrent access

use redis::AsyncCommands;
use serde::{Deserialize, Serialize};
use std::sync::Arc;
use tokio::sync::Mutex as TokioMutex;
use tracing::info;

/// Configuration for Redis connection
#[derive(Debug, Clone, Deserialize, Serialize)]
pub struct RedisConfig {
    /// Redis server hostname
    pub host: String,
    /// Redis server port
    pub port: u16,
    /// Password for authentication
    pub password: String,
    /// Redis database number
    pub db: u32,
    /// TTL for game state in seconds
    pub game_state_ttl_seconds: u64,
    /// TTL for game outcomes in seconds (3 days = 259200 seconds)
    pub outcome_ttl_seconds: u64,
}

/// Snapshot of game state stored in Redis
///
/// Used to persist and restore game state for reconnection handling.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GameStateSnapshot {
    /// Unique game identifier
    pub game_id: String,
    /// Black player's ID
    pub player_black: String,
    /// White player's ID
    pub player_white: String,
    /// Board state (225 bytes, 0=empty, 1=black, 2=white)
    pub board: Vec<u8>,
    /// Move numbers for each cell
    pub move_numbers: Vec<u8>,
    /// Next player to move (1=black, 2=white)
    pub next_player: u8,
    /// Current move count
    pub move_number: u32,
    /// Last move coordinates if any
    pub last_move: Option<(u8, u8)>,
    /// Winner player ID or None if game not over
    pub winner: Option<String>,
    /// Game outcome string if game is over
    pub outcome: Option<String>,
    /// Disconnected player ID if any
    pub disconnected_player: Option<String>,
    /// Timestamp when player disconnected
    pub disconnected_at: i64,
    /// Game ruleset string
    pub rules: String,
}

impl Default for GameStateSnapshot {
    fn default() -> Self {
        Self {
            game_id: String::new(),
            player_black: String::new(),
            player_white: String::new(),
            board: vec![0u8; 225],
            move_numbers: vec![0u8; 225],
            next_player: 1,
            move_number: 0,
            last_move: None,
            winner: None,
            outcome: None,
            disconnected_player: None,
            disconnected_at: 0,
            rules: "freestyle".to_string(),
        }
    }
}

/// Game outcome stored in Redis
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GameOutcome {
    /// Black player's ID
    pub player_black: String,
    /// White player's ID
    pub player_white: String,
    /// Winner player ID or None for draw
    pub winner: Option<String>,
    /// Game result string ("win", "loss", "draw")
    pub outcome: String,
    /// ELO change for black player
    pub elo_change_black: i32,
    /// ELO change for white player
    pub elo_change_white: i32,
    /// List of player IDs who have claimed the ad bonus
    pub ad_bonus_claimed_by: Vec<String>,
}

/// Player online status for presence tracking
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PlayerOnlineStatus {
    /// Player ID
    pub player_id: String,
    /// Whether player is currently online
    pub online: bool,
    /// Unix timestamp of last seen
    pub last_seen: i64,
}

/// Redis service for caching game state and outcomes
pub struct RedisService {
    /// Redis client connection
    client: redis::Client,
    /// TTL for game state in seconds
    ttl_seconds: u64,
    /// TTL for game outcomes in seconds
    outcome_ttl_seconds: u64,
}

impl RedisService {
    /// Create a new Redis service connection.
    pub async fn new(config: &RedisConfig, ttl_seconds: u64) -> Result<Self, redis::RedisError> {
        let has_password = !config.password.is_empty();

        let client = if has_password {
            redis::Client::open(format!(
                "redis://:{}@{}:{}/{}",
                config.password, config.host, config.port, config.db
            ))?
        } else {
            redis::Client::open(format!("redis://{}:{}/{}", config.host, config.port, config.db))?
        };

        info!("Connected to Redis at {}:{}", config.host, config.port);
        Ok(Self {
            client,
            ttl_seconds,
            outcome_ttl_seconds: config.outcome_ttl_seconds,
        })
    }

    /// Get a Redis connection.
    async fn get_connection(&self) -> Result<redis::aio::MultiplexedConnection, redis::RedisError> {
        self.client.get_multiplexed_async_connection().await
    }

    /// Save game state to Redis with TTL.
    pub async fn save_game_state(
        &self,
        game_id: &str,
        state: &GameStateSnapshot,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:game:{}", game_id);

        let serialized = bincode::serialize(state)?;

        let ttl = self.ttl_seconds as i64;
        let _: () =
            redis::cmd("SETEX").arg(&key).arg(ttl).arg(&serialized).query_async(&mut conn).await?;

        Ok(())
    }

    /// Get game state from Redis.
    ///
    /// Returns None if the game state is not found or has expired.
    pub async fn get_game_state(
        &self,
        game_id: &str,
    ) -> Result<Option<GameStateSnapshot>, Box<dyn std::error::Error + Send + Sync>> {
        let mut conn: redis::aio::MultiplexedConnection = self.get_connection().await?;
        let key = format!("gomoku:game:{}", game_id);

        let data: Option<Vec<u8>> = conn.get(&key).await?;

        match data {
            Some(bytes) => {
                let state = bincode::deserialize(&bytes)?;
                Ok(Some(state))
            },
            None => Ok(None),
        }
    }

    /// Delete game state from Redis.
    pub async fn delete_game_state(&self, game_id: &str) -> Result<(), redis::RedisError> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:game:{}", game_id);

        conn.del::<_, ()>(&key).await?;
        Ok(())
    }

    /// Update the disconnected player for a game
    ///
    /// Records which player is disconnected and when, for timeout handling.
    pub async fn update_disconnected_player(
        &self,
        game_id: &str,
        player_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let key = format!("gomoku:game:{}", game_id);

        if let Some(mut state) = self.get_game_state(game_id).await? {
            state.disconnected_player = Some(player_id.to_string());
            state.disconnected_at = chrono::Utc::now().timestamp_millis();

            let serialized = bincode::serialize(&state)?;

            let mut conn = self.get_connection().await?;
            let ttl = self.ttl_seconds as i64;
            let _: () = redis::cmd("SETEX")
                .arg(&key)
                .arg(ttl)
                .arg(&serialized)
                .query_async(&mut conn)
                .await?;
        }

        Ok(())
    }

    /// Clear disconnected player status for a game
    ///
    /// Called when a player reconnects.
    pub async fn clear_disconnected_player(
        &self,
        game_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let key = format!("gomoku:game:{}", game_id);

        if let Some(mut state) = self.get_game_state(game_id).await? {
            state.disconnected_player = None;
            state.disconnected_at = 0;

            let serialized = bincode::serialize(&state)?;

            let mut conn = self.get_connection().await?;
            let ttl = self.ttl_seconds as i64;
            let _: () = redis::cmd("SETEX")
                .arg(&key)
                .arg(ttl)
                .arg(&serialized)
                .query_async(&mut conn)
                .await?;
        }

        Ok(())
    }

    /// Save game outcome to Redis with TTL
    pub async fn save_game_outcome(
        &self,
        game_id: &str,
        outcome: &GameOutcome,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:outcome:{}", game_id);

        let serialized = bincode::serialize(outcome)?;
        let ttl = self.outcome_ttl_seconds as i64;

        let _: () =
            redis::cmd("SETEX").arg(&key).arg(ttl).arg(&serialized).query_async(&mut conn).await?;

        Ok(())
    }

    /// Get game outcome from Redis
    ///
    /// Returns None if not found or expired.
    pub async fn get_game_outcome(
        &self,
        game_id: &str,
    ) -> Result<Option<GameOutcome>, Box<dyn std::error::Error + Send + Sync>> {
        let mut conn: redis::aio::MultiplexedConnection = self.get_connection().await?;
        let key = format!("gomoku:outcome:{}", game_id);

        let data: Option<Vec<u8>> = conn.get(&key).await?;

        match data {
            Some(bytes) => {
                let outcome = bincode::deserialize(&bytes)?;
                Ok(Some(outcome))
            },
            None => Ok(None),
        }
    }

    /// Mark that a player has claimed the ad bonus for a game
    ///
    /// Uses Redis Lua script for atomic operation to prevent double-claiming.
    pub async fn mark_ad_bonus_applied(
        &self,
        game_id: &str,
        player_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;

        // Use Lua script for atomic check-and-add
        // This prevents race conditions where a player could claim twice
        let lua_script = r#"
            local key = KEYS[1]
            local player_id = ARGV[1]
            
            -- Get the current game outcome
            local outcome = redis.call('GET', key)
            if not outcome then
                return {err = 'Game not found'}
            end
            
            -- Parse the outcome to check if already claimed
            local outcome_table = cjson.decode(outcome)
            
            -- Check if player already claimed
            for _, claimed in ipairs(outcome_table.ad_bonus_claimed_by) do
                if claimed == player_id then
                    return {err = 'Already claimed'}
                end
            end
            
            -- Add player to claimed list
            table.insert(outcome_table.ad_bonus_claimed_by, player_id)
            
            -- Save back with same TTL
            local new_outcome = cjson.encode(outcome_table)
            local ttl = redis.call('TTL', key)
            if ttl > 0 then
                redis.call('SETEX', key, ttl, new_outcome)
            else
                redis.call('SET', key, new_outcome)
            end
            
            return {ok = 'Success'}
        "#;

        let key = format!("gomoku:game_outcome:{}", game_id);

        let _: () = redis::cmd("EVAL")
            .arg(lua_script)
            .arg(1)
            .arg(&key)
            .arg(player_id)
            .query_async(&mut conn)
            .await?;

        Ok(())
    }

    /// Record the last game a player participated in
    ///
    /// Used for ad bonus eligibility tracking.
    pub async fn set_player_last_game(
        &self,
        player_id: &str,
        game_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:last_game:{}", player_id);
        // 使用与游戏结果相同的 TTL，确保玩家在广告奖励有效期内都能领取
        let ttl = self.outcome_ttl_seconds as i64;

        let _: () =
            redis::cmd("SETEX").arg(&key).arg(ttl).arg(game_id).query_async(&mut conn).await?;

        Ok(())
    }

    /// Get the last game a player participated in
    pub async fn get_player_last_game(
        &self,
        player_id: &str,
    ) -> Result<Option<String>, Box<dyn std::error::Error + Send + Sync>> {
        let mut conn: redis::aio::MultiplexedConnection = self.get_connection().await?;
        let key = format!("gomoku:last_game:{}", player_id);

        let game_id: Option<String> = conn.get(&key).await?;
        Ok(game_id)
    }

    /// Mark a player as online with a 5-minute TTL
    pub async fn set_player_online(
        &self,
        player_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:online:{}", player_id);
        let ttl = 300i64;

        let status = PlayerOnlineStatus {
            player_id: player_id.to_string(),
            online: true,
            last_seen: chrono::Utc::now().timestamp(),
        };

        let serialized = bincode::serialize(&status)?;
        let _: () =
            redis::cmd("SETEX").arg(&key).arg(ttl).arg(&serialized).query_async(&mut conn).await?;

        Ok(())
    }

    /// Mark a player as offline
    pub async fn set_player_offline(
        &self,
        player_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn: redis::aio::MultiplexedConnection = self.get_connection().await?;
        let key = format!("gomoku:online:{}", player_id);

        let status = PlayerOnlineStatus {
            player_id: player_id.to_string(),
            online: false,
            last_seen: chrono::Utc::now().timestamp(),
        };

        let serialized = bincode::serialize(&status)?;
        conn.set::<_, _, ()>(&key, &serialized).await?;

        Ok(())
    }

    /// Check if a player is currently online
    pub async fn is_player_online(
        &self,
        player_id: &str,
    ) -> Result<bool, Box<dyn std::error::Error + Send + Sync>> {
        let mut conn: redis::aio::MultiplexedConnection = self.get_connection().await?;
        let key = format!("gomoku:online:{}", player_id);

        let data: Option<Vec<u8>> = conn.get(&key).await?;

        match data {
            Some(bytes) => {
                let status: PlayerOnlineStatus = bincode::deserialize(&bytes)?;
                Ok(status.online)
            },
            None => Ok(false),
        }
    }

    /// Check if Redis connection is healthy
    pub async fn is_connected(&self) -> bool {
        self.get_connection().await.is_ok()
    }

    // ========== Pending Games ==========

    /// Add a pending game for a player
    pub async fn add_pending_game(
        &self,
        player_id: &str,
        game_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:pending:{}", player_id);

        // 使用 Sorted Set，score 为游戏开始时间，用于排序
        let now = chrono::Utc::now().timestamp_millis() as f64;
        let _: () =
            redis::cmd("ZADD").arg(&key).arg(now).arg(game_id).query_async(&mut conn).await?;

        // 设置 TTL 为 24 小时
        let ttl = 86400i64;
        let _: () = redis::cmd("EXPIRE").arg(&key).arg(ttl).query_async(&mut conn).await?;

        Ok(())
    }

    /// Remove a pending game for a player
    pub async fn remove_pending_game(
        &self,
        player_id: &str,
        game_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:pending:{}", player_id);

        let _: () = redis::cmd("ZREM").arg(&key).arg(game_id).query_async(&mut conn).await?;

        Ok(())
    }

    /// Get all pending games for a player
    pub async fn get_pending_games(
        &self,
        player_id: &str,
    ) -> Result<Vec<String>, Box<dyn std::error::Error + Send + Sync>> {
        let mut conn: redis::aio::MultiplexedConnection = self.get_connection().await?;
        let key = format!("gomoku:pending:{}", player_id);

        // 获取所有游戏 ID
        let game_ids: Vec<String> =
            redis::cmd("ZRANGE").arg(&key).arg(0).arg(-1).query_async(&mut conn).await?;

        Ok(game_ids)
    }

    /// Get pending game info (game state snapshot)
    pub async fn get_pending_game_info(
        &self,
        game_id: &str,
    ) -> Result<Option<PendingGameInfo>, Box<dyn std::error::Error + Send + Sync>> {
        let state = self.get_game_state(game_id).await?;

        match state {
            Some(s) => {
                // 检查游戏是否已结束（通过 outcome 判断）
                if s.outcome.is_some() {
                    return Ok(None);
                }

                Ok(Some(PendingGameInfo {
                    game_id: game_id.to_string(),
                    board: s.board,
                    your_color: String::new(), // Caller should determine based on player_id
                    opponent_id: String::new(), // Caller should determine
                    opponent_elo: 0,           // ELO not stored in snapshot
                    opponent_country: None,    // To be filled by caller
                    opponent_nickname: None,   // To be filled by caller
                    opponent_rank_name: String::new(),
                    next_turn: if s.next_player == 1 { "black" } else { "white" }.to_string(),
                    move_number: s.move_number,
                    remaining_seconds: if s.disconnected_player.is_some() {
                        let now = chrono::Utc::now().timestamp_millis();
                        let disconnect_time = s.disconnected_at;
                        let timeout = 120_000i64; // 2 minutes
                        let remaining = timeout - (now - disconnect_time);
                        if remaining > 0 {
                            Some((remaining / 1000) as i32)
                        } else {
                            Some(0)
                        }
                    } else {
                        None
                    },
                    opponent_disconnected: s.disconnected_player.is_some(),
                }))
            },
            None => Ok(None),
        }
    }

    /// Clear all pending games for a player
    pub async fn clear_pending_games(
        &self,
        player_id: &str,
    ) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
        let mut conn = self.get_connection().await?;
        let key = format!("gomoku:pending:{}", player_id);

        let _: () = redis::cmd("DEL").arg(&key).query_async(&mut conn).await?;

        Ok(())
    }
}

/// Type alias for Redis service with mutex protection (unused, kept for compatibility)
pub type _RedisServiceArc = Arc<TokioMutex<RedisService>>;

/// Pending game information for reconnection.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PendingGameInfo {
    /// Game identifier
    pub game_id: String,
    /// Board state (225 bytes, 0=empty, 1=black, 2=white)
    pub board: Vec<u8>,
    /// Your color ("black" or "white")
    pub your_color: String,
    /// Opponent's player ID
    pub opponent_id: String,
    /// Opponent's ELO rating
    pub opponent_elo: i32,
    /// Opponent's country code
    pub opponent_country: Option<String>,
    /// Opponent's nickname
    pub opponent_nickname: Option<String>,
    /// Opponent's rank name
    pub opponent_rank_name: String,
    /// Who moves next ("black" or "white")
    pub next_turn: String,
    /// Current move number
    pub move_number: u32,
    /// Remaining seconds before timeout
    pub remaining_seconds: Option<i32>,
    /// Whether opponent has disconnected
    pub opponent_disconnected: bool,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_game_state_snapshot_serde() {
        let snapshot = GameStateSnapshot {
            game_id: "test-game-123".to_string(),
            player_black: "player_black".to_string(),
            player_white: "player_white".to_string(),
            board: vec![0u8; 225],
            move_numbers: vec![0u8; 225],
            next_player: 2,
            move_number: 5,
            last_move: Some((2, 2)),
            winner: None,
            outcome: None,
            disconnected_player: None,
            disconnected_at: 0,
            rules: "freestyle".to_string(),
        };

        let serialized = serde_json::to_string(&snapshot).expect("Failed to serialize");
        let deserialized: GameStateSnapshot =
            serde_json::from_str(&serialized).expect("Failed to deserialize");

        assert_eq!(snapshot.game_id, deserialized.game_id);
        assert_eq!(snapshot.player_black, deserialized.player_black);
        assert_eq!(snapshot.player_white, deserialized.player_white);
        assert_eq!(snapshot.next_player, deserialized.next_player);
        assert_eq!(snapshot.move_number, deserialized.move_number);
        assert_eq!(snapshot.last_move, deserialized.last_move);
        assert_eq!(snapshot.board.len(), deserialized.board.len());
    }

    #[test]
    fn test_game_state_snapshot_default() {
        let default = GameStateSnapshot::default();
        assert!(default.game_id.is_empty());
        assert_eq!(default.board.len(), 225);
        assert_eq!(default.next_player, 1);
    }

    #[test]
    fn test_game_outcome_serde() {
        let outcome = GameOutcome {
            player_black: "black_player".to_string(),
            player_white: "white_player".to_string(),
            winner: Some("black_player".to_string()),
            outcome: "win".to_string(),
            elo_change_black: 15,
            elo_change_white: -15,
            ad_bonus_claimed_by: vec![],
        };

        let serialized = serde_json::to_string(&outcome).expect("Failed to serialize");
        let deserialized: GameOutcome =
            serde_json::from_str(&serialized).expect("Failed to deserialize");

        assert_eq!(outcome.player_black, deserialized.player_black);
        assert_eq!(outcome.player_white, deserialized.player_white);
        assert_eq!(outcome.winner, deserialized.winner);
        assert_eq!(outcome.outcome, deserialized.outcome);
        assert_eq!(outcome.elo_change_black, deserialized.elo_change_black);
    }

    #[test]
    fn test_pending_game_info_serde() {
        let info = PendingGameInfo {
            game_id: "game-456".to_string(),
            board: vec![0; 225],
            your_color: "black".to_string(),
            opponent_id: "player2".to_string(),
            opponent_elo: 1500,
            opponent_country: Some("US".to_string()),
            opponent_nickname: Some("Player2".to_string()),
            opponent_rank_name: "Intermediate".to_string(),
            next_turn: "white".to_string(),
            move_number: 10,
            remaining_seconds: Some(300),
            opponent_disconnected: false,
        };

        let serialized = serde_json::to_string(&info).expect("Failed to serialize");
        let deserialized: PendingGameInfo =
            serde_json::from_str(&serialized).expect("Failed to deserialize");

        assert_eq!(info.game_id, deserialized.game_id);
        assert_eq!(info.your_color, deserialized.your_color);
        assert_eq!(info.remaining_seconds, deserialized.remaining_seconds);
    }

    // ============================================================================
    // Game State Snapshot Tests
    // ============================================================================

    #[test]
    fn test_game_state_snapshot_with_winner() {
        let snapshot = GameStateSnapshot {
            game_id: "game-with-winner".to_string(),
            player_black: "black_player".to_string(),
            player_white: "white_player".to_string(),
            board: vec![0u8; 225],
            move_numbers: vec![0u8; 225],
            next_player: 1,
            move_number: 5,
            last_move: Some((7, 7)),
            winner: Some("black_player".to_string()),
            outcome: Some("win".to_string()),
            disconnected_player: None,
            disconnected_at: 0,
            rules: "freestyle".to_string(),
        };

        assert!(snapshot.winner.is_some());
        assert_eq!(snapshot.winner.unwrap(), "black_player");
    }

    #[test]
    fn test_game_state_snapshot_disconnected_tracking() {
        let snapshot = GameStateSnapshot {
            game_id: "disconnected-game".to_string(),
            player_black: "black_player".to_string(),
            player_white: "white_player".to_string(),
            board: vec![0u8; 225],
            move_numbers: vec![0u8; 225],
            next_player: 2,
            move_number: 10,
            last_move: Some((8, 8)),
            winner: None,
            outcome: None,
            disconnected_player: Some("white_player".to_string()),
            disconnected_at: 1234567890,
            rules: "freestyle".to_string(),
        };

        assert!(snapshot.disconnected_player.is_some());
        assert_eq!(snapshot.disconnected_player.unwrap(), "white_player");
        assert!(snapshot.disconnected_at > 0);
    }

    // ============================================================================
    // Game Outcome Tests
    // ============================================================================

    #[test]
    fn test_game_outcome_draw() {
        let outcome = GameOutcome {
            player_black: "black".to_string(),
            player_white: "white".to_string(),
            winner: None,
            outcome: "draw".to_string(),
            elo_change_black: 0,
            elo_change_white: 0,
            ad_bonus_claimed_by: vec![],
        };

        assert_eq!(outcome.outcome, "draw");
        assert!(outcome.winner.is_none());
        assert_eq!(outcome.elo_change_black, 0);
    }

    #[test]
    fn test_game_outcome_with_ad_bonus() {
        let outcome = GameOutcome {
            player_black: "black".to_string(),
            player_white: "white".to_string(),
            winner: Some("black".to_string()),
            outcome: "win".to_string(),
            elo_change_black: 15,
            elo_change_white: -15,
            ad_bonus_claimed_by: vec!["black".to_string()],
        };

        assert!(outcome.ad_bonus_claimed_by.contains(&"black".to_string()));
    }

    // ============================================================================
    // Pending Game Info Tests
    // ============================================================================

    #[test]
    fn test_pending_game_info_default_values() {
        let info = PendingGameInfo {
            game_id: "test".to_string(),
            board: vec![0; 225],
            your_color: "black".to_string(),
            opponent_id: "opponent".to_string(),
            opponent_elo: 1000,
            opponent_country: None,
            opponent_nickname: None,
            opponent_rank_name: "Novice".to_string(),
            next_turn: "white".to_string(),
            move_number: 0,
            remaining_seconds: None,
            opponent_disconnected: false,
        };

        assert!(info.opponent_country.is_none());
        assert!(info.opponent_nickname.is_none());
        assert!(info.remaining_seconds.is_none());
    }

    #[test]
    fn test_pending_game_info_with_nickname() {
        let info = PendingGameInfo {
            game_id: "test".to_string(),
            board: vec![0; 225],
            your_color: "white".to_string(),
            opponent_id: "opponent_123".to_string(),
            opponent_elo: 1500,
            opponent_country: Some("CN".to_string()),
            opponent_nickname: Some("深蓝继承者".to_string()),
            opponent_rank_name: "Intermediate".to_string(),
            next_turn: "black".to_string(),
            move_number: 3,
            remaining_seconds: Some(180),
            opponent_disconnected: true,
        };

        assert_eq!(info.opponent_nickname, Some("深蓝继承者".to_string()));
        assert!(info.opponent_disconnected);
    }

    // ============================================================================
    // Redis Key Format Tests
    // ============================================================================

    #[test]
    fn test_redis_key_format() {
        let game_id = "test-game-123";
        let expected_key = format!("gomoku:game:{}", game_id);
        assert_eq!(expected_key, "gomoku:game:test-game-123");
    }

    #[test]
    fn test_redis_key_formats_for_different_types() {
        // Game state key
        let game_key = format!("gomoku:game:{}", "room-456");
        assert_eq!(game_key, "gomoku:game:room-456");

        // Pending game key
        let pending_key = format!("gomoku:pending:{}", "player-789");
        assert_eq!(pending_key, "gomoku:pending:player-789");

        // Online status key
        let online_key = format!("gomoku:online:{}", "player-abc");
        assert_eq!(online_key, "gomoku:online:player-abc");
    }
}
