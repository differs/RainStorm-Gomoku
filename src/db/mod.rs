//! Database operations and player data management
//!
//! This module provides PostgreSQL database access for:
//! - Player statistics (ELO, wins, losses, streaks)
//! - Game history and records
//! - Leaderboard queries
//! - Ad bonus claim tracking
//!
//! Uses sqlx for async database operations with connection pooling.

use serde::{Deserialize, Serialize};
use sqlx::postgres::PgPool;
use sqlx::Row;
use std::sync::Arc;
use tracing::warn;

/// Player statistics retrieved from the database.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PlayerStats {
    /// Unique player identifier (public key hash)
    pub player_id: String,
    /// Current ELO rating
    pub elo: i32,
    /// Total wins
    pub wins: i32,
    /// Total losses
    pub losses: i32,
    /// Total draws
    pub draws: i32,
    /// Current winning/losing streak
    pub streak: i32,
    /// Maximum streak achieved
    pub max_streak: i32,
    /// Player's country code (if available)
    pub country: Option<String>,
    /// Player's custom nickname (None if not set)
    pub nickname: Option<String>,
    /// Whether player has enabled nickname feature (watched ad)
    pub nickname_set: bool,
}

/// Result of a game from the server's perspective.
#[derive(Debug, Clone, PartialEq)]
pub enum GameResult {
    /// Player won the game
    Win,
    /// Player lost the game
    Loss,
    /// Game ended in a draw
    Draw,
}

impl GameResult {
    /// Parse game result from string representation.
    ///
    /// Invalid strings default to `Loss`.
    pub fn parse(result: &str) -> Self {
        match result {
            "win" => GameResult::Win,
            "loss" => GameResult::Loss,
            "draw" => GameResult::Draw,
            _ => GameResult::Loss,
        }
    }
}

/// Player database with connection pool
///
/// This struct manages the PostgreSQL database connection pool for player
/// statistics and game records. Uses sqlx's async pool for concurrent access.
#[derive(Clone)]
pub struct PlayerDatabase {
    pool: PgPool,
}

/// Type alias for shared database reference
///
/// Note: Uses plain Arc instead of Arc<Mutex<...>> to allow true concurrent
/// database access. The sqlx PgPool already handles connection management
/// and multiplexing internally.
pub type PlayerDatabaseArc = Arc<PlayerDatabase>;

impl PlayerDatabase {
    /// Create a new database connection pool and initialize tables.
    ///
    /// Establishes a connection to PostgreSQL and creates required tables
    /// if they don't exist. Returns an error if connection fails.
    pub async fn new(
        host: &str,
        port: u16,
        username: &str,
        password: &str,
        database: &str,
    ) -> Result<Self, sqlx::Error> {
        let url = format!("postgres://{}:{}@{}:{}/{}", username, password, host, port, database);

        let pool = PgPool::connect(&url).await?;

        // 创建玩家统计表
        sqlx::query(
            r#"
            CREATE TABLE IF NOT EXISTS player_stats (
                player_id VARCHAR(255) PRIMARY KEY,
                elo INTEGER NOT NULL DEFAULT 1000,
                wins INTEGER NOT NULL DEFAULT 0,
                losses INTEGER NOT NULL DEFAULT 0,
                draws INTEGER NOT NULL DEFAULT 0,
                streak INTEGER NOT NULL DEFAULT 0,
                max_streak INTEGER NOT NULL DEFAULT 0,
                country VARCHAR(10),
                nickname VARCHAR(50),
                nickname_set BOOLEAN NOT NULL DEFAULT FALSE,
                created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW(),
                updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
            )
            "#,
        )
        .execute(&pool)
        .await?;

        // Create index on nickname for faster lookups
        sqlx::query(
            r#"
            CREATE INDEX IF NOT EXISTS idx_player_stats_nickname
            ON player_stats(nickname)
            WHERE nickname IS NOT NULL
            "#,
        )
        .execute(&pool)
        .await?;

        // 创建游戏记录表
        sqlx::query(
            r#"
            CREATE TABLE IF NOT EXISTS games (
                id VARCHAR(255) PRIMARY KEY,
                player_black VARCHAR(255) NOT NULL,
                player_white VARCHAR(255) NOT NULL,
                winner VARCHAR(255),
                result VARCHAR(20) NOT NULL,
                elo_change_black INTEGER NOT NULL DEFAULT 0,
                elo_change_white INTEGER NOT NULL DEFAULT 0,
                rules VARCHAR(50) NOT NULL,
                move_count INTEGER NOT NULL DEFAULT 0,
                ad_bonus_claimed_by TEXT[] DEFAULT '{}',
                created_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
            )
            "#,
        )
        .execute(&pool)
        .await?;

        Ok(Self { pool })
    }

    /// Ensure a player exists in the database, creating if necessary.
    ///
    /// Uses INSERT ... ON CONFLICT DO UPDATE for idempotent upsert.
    /// Updates the country if provided, otherwise preserves existing value.
    pub async fn ensure_player_exists(
        &self,
        player_id: &str,
        country: Option<&str>,
    ) -> Result<(), sqlx::Error> {
        sqlx::query(
            r#"
            INSERT INTO player_stats (player_id, country)
            VALUES ($1, $2)
            ON CONFLICT (player_id) DO UPDATE
            SET country = COALESCE($2, player_stats.country),
                updated_at = NOW()
            "#,
        )
        .bind(player_id)
        .bind(country)
        .execute(&self.pool)
        .await?;

        Ok(())
    }

    /// Get a player's current ELO rating.
    ///
    /// Returns the ELO from the database, or 1000 if the player
    /// doesn't exist or the query fails.
    pub async fn get_elo(&self, player_id: &str) -> i32 {
        let result = sqlx::query("SELECT elo FROM player_stats WHERE player_id = $1")
            .bind(player_id)
            .fetch_one(&self.pool)
            .await;

        match result {
            Ok(row) => row.get::<i32, _>("elo"),
            Err(e) => {
                warn!("Failed to get ELO for player {}: {}. Returning default 1000.", player_id, e);
                1000
            },
        }
    }

    /// Get or create a player's ELO rating atomically.
    ///
    /// This is an atomic operation that ensures the player exists in the
    /// database and returns their ELO rating. If the player doesn't exist,
    /// they will be created with the default ELO of 1000.
    ///
    /// Returns the player's ELO rating (always 1000 for new players).
    pub async fn get_or_create_player_elo(
        &self,
        player_id: &str,
        country: Option<&str>,
    ) -> Result<i32, sqlx::Error> {
        // First ensure the player exists
        sqlx::query(
            r#"
            INSERT INTO player_stats (player_id, country, elo)
            VALUES ($1, $2, 1000)
            ON CONFLICT (player_id) DO UPDATE
            SET country = COALESCE($2, player_stats.country),
                updated_at = NOW()
            "#,
        )
        .bind(player_id)
        .bind(country)
        .execute(&self.pool)
        .await?;

        // Then get the ELO (for new players it will be 1000)
        let result = sqlx::query("SELECT elo FROM player_stats WHERE player_id = $1")
            .bind(player_id)
            .fetch_one(&self.pool)
            .await?;

        Ok(result.get::<i32, _>("elo"))
    }

    /// Get a player's full statistics.
    ///
    /// Returns PlayerStats with all game records. If the player doesn't
    /// exist, returns default stats with ELO of 1000.
    pub async fn get_stats(&self, player_id: &str) -> PlayerStats {
        let result = sqlx::query(
            r#"
            SELECT player_id, elo, wins, losses, draws, streak, max_streak, country, nickname, nickname_set
            FROM player_stats
            WHERE player_id = $1
            "#,
        )
        .bind(player_id)
        .fetch_one(&self.pool)
        .await;

        match result {
            Ok(row) => PlayerStats {
                player_id: row.get("player_id"),
                elo: row.get("elo"),
                wins: row.get("wins"),
                losses: row.get("losses"),
                draws: row.get("draws"),
                streak: row.get("streak"),
                max_streak: row.get("max_streak"),
                country: row.get("country"),
                nickname: row.get("nickname"),
                nickname_set: row.get("nickname_set"),
            },
            Err(e) => {
                warn!(
                    "Failed to get stats for player {}: {}. Returning default stats.",
                    player_id, e
                );
                PlayerStats {
                    player_id: player_id.to_string(),
                    elo: 1000,
                    wins: 0,
                    losses: 0,
                    draws: 0,
                    streak: 0,
                    max_streak: 0,
                    country: None,
                    nickname: None,
                    nickname_set: false,
                }
            },
        }
    }

    /// Update player statistics after a game.
    ///
    /// Uses atomic SQL operations to avoid race conditions.
    /// ELO is clamped to minimum 100.
    pub async fn update_stats(
        &self,
        player_id: &str,
        result: GameResult,
        elo_change: i32,
    ) -> Result<(), sqlx::Error> {
        // Use atomic SQL operations to avoid race conditions
        // Each operation is a single UPDATE that atomically modifies the values
        match result {
            GameResult::Win => {
                sqlx::query(
                    r#"
                    UPDATE player_stats
                    SET elo = GREATEST(elo + $2, 100),
                        wins = wins + 1,
                        streak = streak + 1,
                        max_streak = GREATEST(max_streak, streak + 1),
                        updated_at = NOW()
                    WHERE player_id = $1
                    "#,
                )
                .bind(player_id)
                .bind(elo_change)
                .execute(&self.pool)
                .await?;
            },
            GameResult::Loss => {
                sqlx::query(
                    r#"
                    UPDATE player_stats
                    SET elo = GREATEST(elo + $2, 100),
                        losses = losses + 1,
                        streak = 0,
                        updated_at = NOW()
                    WHERE player_id = $1
                    "#,
                )
                .bind(player_id)
                .bind(elo_change)
                .execute(&self.pool)
                .await?;
            },
            GameResult::Draw => {
                sqlx::query(
                    r#"
                    UPDATE player_stats
                    SET elo = GREATEST(elo + $2, 100),
                        draws = draws + 1,
                        updated_at = NOW()
                    WHERE player_id = $1
                    "#,
                )
                .bind(player_id)
                .bind(elo_change)
                .execute(&self.pool)
                .await?;
            },
        }

        Ok(())
    }

    /// Get the top players by ELO rating.
    ///
    /// Returns a vector of player stats ordered by ELO descending.
    /// The number of players returned is limited by the `limit` parameter.
    pub async fn get_top_players(&self, limit: i32) -> Vec<PlayerStats> {
        let result = sqlx::query(
            r#"
            SELECT player_id, elo, wins, losses, draws, streak, max_streak, country, nickname, nickname_set
            FROM player_stats
            ORDER BY elo DESC
            LIMIT $1
            "#,
        )
        .bind(limit)
        .fetch_all(&self.pool)
        .await;

        match result {
            Ok(rows) => rows
                .into_iter()
                .map(|row| PlayerStats {
                    player_id: row.get("player_id"),
                    elo: row.get("elo"),
                    wins: row.get("wins"),
                    losses: row.get("losses"),
                    draws: row.get("draws"),
                    streak: row.get("streak"),
                    max_streak: row.get("max_streak"),
                    country: row.get("country"),
                    nickname: row.get("nickname"),
                    nickname_set: row.get("nickname_set"),
                })
                .collect(),
            Err(_) => vec![],
        }
    }

    /// Save a completed game to the database.
    ///
    /// Records game details including players, result, ELO changes, and
    /// ad bonus claim status. Uses ON CONFLICT DO NOTHING to handle
    /// potential duplicate game IDs gracefully.
    #[allow(clippy::too_many_arguments)]
    pub async fn save_game_record(
        &self,
        game_id: &str,
        player_black: &str,
        player_white: &str,
        winner: Option<&str>,
        result: &str,
        elo_change_black: i32,
        elo_change_white: i32,
        rules: &str,
        move_count: i32,
        ad_bonus_claimed_by: &[String],
    ) -> Result<(), sqlx::Error> {
        sqlx::query(
            r#"
            INSERT INTO games (id, player_black, player_white, winner, result,
                              elo_change_black, elo_change_white, rules, move_count, ad_bonus_claimed_by)
            VALUES ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10)
            ON CONFLICT (id) DO NOTHING
            "#,
        )
        .bind(game_id)
        .bind(player_black)
        .bind(player_white)
        .bind(winner)
        .bind(result)
        .bind(elo_change_black)
        .bind(elo_change_white)
        .bind(rules)
        .bind(move_count)
        .bind(ad_bonus_claimed_by)
        .execute(&self.pool)
        .await?;

        Ok(())
    }

    /// Get the most recent game ID for a player.
    ///
    /// Returns the game ID of the most recently played game, or None
    /// if the player has no recorded games.
    pub async fn get_player_last_game(
        &self,
        player_id: &str,
    ) -> Result<Option<String>, sqlx::Error> {
        let result = sqlx::query(
            r#"
            SELECT id FROM games
            WHERE player_black = $1 OR player_white = $1
            ORDER BY created_at DESC
            LIMIT 1
            "#,
        )
        .bind(player_id)
        .fetch_optional(&self.pool)
        .await?;

        Ok(result.map(|row| row.get::<String, _>("id")))
    }
}

/// Game outcome details retrieved from the database.
#[derive(Debug, Clone)]
pub struct DbGameOutcome {
    /// Player ID of black pieces
    pub player_black: String,
    /// Player ID of white pieces
    pub player_white: String,
    /// Winner player ID, or None for draw
    pub winner: Option<String>,
    /// Game result string ("win", "loss", "draw")
    pub outcome: String,
    /// ELO change for black player
    pub elo_change_black: i32,
    /// ELO change for white player
    pub elo_change_white: i32,
    /// List of player IDs who claimed ad bonus
    pub ad_bonus_claimed_by: Vec<String>,
}

impl PlayerDatabase {
    /// Get game outcome details by game ID.
    ///
    /// Returns None if the game is not found.
    pub async fn get_game_outcome(
        &self,
        game_id: &str,
    ) -> Result<Option<DbGameOutcome>, sqlx::Error> {
        let result = sqlx::query(
            r#"
            SELECT player_black, player_white, winner, result,
                   elo_change_black, elo_change_white, ad_bonus_claimed_by
            FROM games
            WHERE id = $1
            "#,
        )
        .bind(game_id)
        .fetch_optional(&self.pool)
        .await?;

        match result {
            Some(row) => Ok(Some(DbGameOutcome {
                player_black: row.get("player_black"),
                player_white: row.get("player_white"),
                winner: row.get("winner"),
                outcome: row.get("result"),
                elo_change_black: row.get("elo_change_black"),
                elo_change_white: row.get("elo_change_white"),
                ad_bonus_claimed_by: row.get("ad_bonus_claimed_by"),
            })),
            None => Ok(None),
        }
    }

    /// Claim ad bonus for a player after watching an ad
    ///
    /// Returns true if the claim was successful, false if player already claimed
    /// or is not a participant in the game.
    pub async fn claim_ad_bonus(
        &self,
        game_id: &str,
        player_id: &str,
    ) -> Result<bool, sqlx::Error> {
        let result = sqlx::query(
            r#"
            UPDATE games
            SET ad_bonus_claimed_by = array_append(ad_bonus_claimed_by, $2)
            WHERE id = $1
            AND (player_black = $2 OR player_white = $2)
            AND NOT ($2 = ANY(ad_bonus_claimed_by))
            "#,
        )
        .bind(game_id)
        .bind(player_id)
        .execute(&self.pool)
        .await?;

        Ok(result.rows_affected() > 0)
    }

    /// Get a player's game history.
    ///
    /// Returns recent games played by the player, ordered by creation time descending.
    /// The number of games returned is limited by `limit`.
    pub async fn get_player_games(&self, player_id: &str, limit: i32) -> Vec<GameHistory> {
        let result = sqlx::query(
            r#"
            SELECT id, player_black, player_white, winner, result, 
                   elo_change_black, elo_change_white, rules, move_count, created_at
            FROM games
            WHERE player_black = $1 OR player_white = $1
            ORDER BY created_at DESC
            LIMIT $2
            "#,
        )
        .bind(player_id)
        .bind(limit)
        .fetch_all(&self.pool)
        .await;

        match result {
            Ok(rows) => rows
                .into_iter()
                .map(|row| GameHistory {
                    id: row.get("id"),
                    player_black: row.get("player_black"),
                    player_white: row.get("player_white"),
                    winner: row.get("winner"),
                    result: row.get("result"),
                    elo_change_black: row.get("elo_change_black"),
                    elo_change_white: row.get("elo_change_white"),
                    rules: row.get("rules"),
                    move_count: row.get("move_count"),
                    created_at: row.get("created_at"),
                })
                .collect(),
            Err(_) => vec![],
        }
    }

    /// Enable nickname feature for a player (called after watching ad)
    ///
    /// Returns true if the operation was successful.
    pub async fn enable_nickname(&self, player_id: &str) -> Result<bool, sqlx::Error> {
        let result = sqlx::query(
            r#"
            UPDATE player_stats
            SET nickname_set = TRUE, updated_at = NOW()
            WHERE player_id = $1 AND nickname_set = FALSE
            "#,
        )
        .bind(player_id)
        .execute(&self.pool)
        .await?;

        Ok(result.rows_affected() > 0)
    }

    /// Set a player's nickname
    ///
    /// Returns true if the nickname was set successfully.
    /// The nickname must be 1-50 characters.
    /// Note: Nickname uniqueness is NOT enforced - multiple players can share the same nickname.
    pub async fn set_nickname(&self, player_id: &str, nickname: &str) -> Result<bool, sqlx::Error> {
        let nickname = nickname.trim();
        if nickname.is_empty() || nickname.len() > 50 {
            return Ok(false);
        }

        // Always allow setting nickname (no uniqueness check)
        let result = sqlx::query(
            r#"
            UPDATE player_stats
            SET nickname = $2, updated_at = NOW()
            WHERE player_id = $1
            "#,
        )
        .bind(player_id)
        .bind(nickname)
        .execute(&self.pool)
        .await?;

        Ok(result.rows_affected() > 0)
    }

    /// Check if a nickname is available
    ///
    /// Returns true if the nickname is not taken by another player.
    pub async fn is_nickname_available(&self, nickname: &str) -> Result<bool, sqlx::Error> {
        let result = sqlx::query(
            r#"
            SELECT 1 FROM player_stats WHERE nickname = $1 LIMIT 1
            "#,
        )
        .bind(nickname)
        .fetch_optional(&self.pool)
        .await?;

        Ok(result.is_none())
    }

    /// Get player's nickname
    pub async fn get_nickname(&self, player_id: &str) -> Result<Option<String>, sqlx::Error> {
        type Row = (Option<String>,);
        let result: Option<Row> = sqlx::query_as(
            r#"
            SELECT nickname FROM player_stats WHERE player_id = $1
            "#,
        )
        .bind(player_id)
        .fetch_optional(&self.pool)
        .await?;

        Ok(result.and_then(|(nickname,)| nickname))
    }
}

/// A single game record from the database.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GameHistory {
    /// Unique game identifier
    pub id: String,
    /// Player ID of black pieces
    pub player_black: String,
    /// Player ID of white pieces
    pub player_white: String,
    /// Winner player ID, or None for draw
    pub winner: Option<String>,
    /// Game result string ("win", "loss", "draw")
    pub result: String,
    /// ELO change for black player
    pub elo_change_black: i32,
    /// ELO change for white player
    pub elo_change_white: i32,
    /// Game ruleset used ("freestyle" or "renju")
    pub rules: String,
    /// Total number of moves in the game
    pub move_count: i32,
    /// When the game was created
    pub created_at: chrono::DateTime<chrono::Utc>,
}

#[cfg(test)]
mod tests {
    use super::*;

    // ============================================================================
    // PlayerStats Tests
    // ============================================================================

    #[test]
    fn test_player_stats_default() {
        let stats = PlayerStats {
            player_id: "test_player".to_string(),
            elo: 1000,
            wins: 10,
            losses: 5,
            draws: 2,
            streak: 3,
            max_streak: 5,
            country: Some("CN".to_string()),
            nickname: None,
            nickname_set: false,
        };

        assert_eq!(stats.elo, 1000);
        assert_eq!(stats.wins, 10);
        assert!(!stats.nickname_set);
    }

    #[test]
    fn test_player_stats_with_nickname() {
        let stats = PlayerStats {
            player_id: "test_player".to_string(),
            elo: 1500,
            wins: 20,
            losses: 10,
            draws: 3,
            streak: 5,
            max_streak: 8,
            country: Some("US".to_string()),
            nickname: Some("深蓝继承者".to_string()),
            nickname_set: true,
        };

        assert_eq!(stats.nickname, Some("深蓝继承者".to_string()));
        assert!(stats.nickname_set);
    }

    #[test]
    fn test_player_stats_serialization() {
        let stats = PlayerStats {
            player_id: "abc123".to_string(),
            elo: 1200,
            wins: 15,
            losses: 8,
            draws: 1,
            streak: 2,
            max_streak: 6,
            country: Some("JP".to_string()),
            nickname: Some("棋王".to_string()),
            nickname_set: true,
        };

        let serialized = serde_json::to_string(&stats).expect("Failed to serialize");
        let deserialized: PlayerStats =
            serde_json::from_str(&serialized).expect("Failed to deserialize");

        assert_eq!(stats.player_id, deserialized.player_id);
        assert_eq!(stats.elo, deserialized.elo);
        assert_eq!(stats.nickname, deserialized.nickname);
    }

    // ============================================================================
    // GameResult Tests
    // ============================================================================

    #[test]
    fn test_game_result_parse_win() {
        assert_eq!(GameResult::parse("win"), GameResult::Win);
    }

    #[test]
    fn test_game_result_parse_loss() {
        assert_eq!(GameResult::parse("loss"), GameResult::Loss);
    }

    #[test]
    fn test_game_result_parse_draw() {
        assert_eq!(GameResult::parse("draw"), GameResult::Draw);
    }

    #[test]
    fn test_game_result_parse_invalid_defaults_to_loss() {
        assert_eq!(GameResult::parse("invalid"), GameResult::Loss);
        assert_eq!(GameResult::parse(""), GameResult::Loss);
    }

    #[test]
    fn test_game_result_case_sensitivity() {
        // GameResult::parse should be case sensitive based on current implementation
        assert_eq!(GameResult::parse("WIN"), GameResult::Loss); // Not "win"
        assert_eq!(GameResult::parse("LOSS"), GameResult::Loss); // Not "loss"
    }

    // ============================================================================
    // GameHistory Tests
    // ============================================================================

    #[test]
    fn test_game_history_black_wins() {
        let history = GameHistory {
            id: "game-123".to_string(),
            player_black: "black_player".to_string(),
            player_white: "white_player".to_string(),
            winner: Some("black_player".to_string()),
            result: "win".to_string(),
            elo_change_black: 15,
            elo_change_white: -15,
            rules: "freestyle".to_string(),
            move_count: 42,
            created_at: chrono::Utc::now(),
        };

        assert_eq!(history.winner, Some("black_player".to_string()));
        assert_eq!(history.elo_change_black, 15);
    }

    #[test]
    fn test_game_history_white_wins() {
        let history = GameHistory {
            id: "game-456".to_string(),
            player_black: "black_player".to_string(),
            player_white: "white_player".to_string(),
            winner: Some("white_player".to_string()),
            result: "win".to_string(),
            elo_change_black: -12,
            elo_change_white: 12,
            rules: "renju".to_string(),
            move_count: 38,
            created_at: chrono::Utc::now(),
        };

        assert_eq!(history.winner, Some("white_player".to_string()));
        assert_eq!(history.elo_change_white, 12);
    }

    #[test]
    fn test_game_history_draw() {
        let history = GameHistory {
            id: "game-789".to_string(),
            player_black: "black_player".to_string(),
            player_white: "white_player".to_string(),
            winner: None,
            result: "draw".to_string(),
            elo_change_black: 0,
            elo_change_white: 0,
            rules: "freestyle".to_string(),
            move_count: 225, // Full board
            created_at: chrono::Utc::now(),
        };

        assert!(history.winner.is_none());
        assert_eq!(history.result, "draw");
        assert_eq!(history.elo_change_black, 0);
    }

    #[test]
    fn test_game_history_serialization() {
        let history = GameHistory {
            id: "game-test".to_string(),
            player_black: "player_a".to_string(),
            player_white: "player_b".to_string(),
            winner: Some("player_a".to_string()),
            result: "win".to_string(),
            elo_change_black: 20,
            elo_change_white: -20,
            rules: "freestyle".to_string(),
            move_count: 25,
            created_at: chrono::Utc::now(),
        };

        let serialized = serde_json::to_string(&history).expect("Failed to serialize");
        let deserialized: GameHistory =
            serde_json::from_str(&serialized).expect("Failed to deserialize");

        assert_eq!(history.id, deserialized.id);
        assert_eq!(history.winner, deserialized.winner);
    }

    // ============================================================================
    // Win Rate Calculation Tests
    // ============================================================================

    #[test]
    fn test_win_rate_calculation() {
        let stats = PlayerStats {
            player_id: "test".to_string(),
            elo: 1000,
            wins: 10,
            losses: 10,
            draws: 0,
            streak: 0,
            max_streak: 0,
            country: None,
            nickname: None,
            nickname_set: false,
        };

        let total_games = stats.wins + stats.losses + stats.draws;
        let win_rate = (stats.wins as f64 / total_games as f64) * 100.0;

        assert_eq!(total_games, 20);
        assert!((win_rate - 50.0).abs() < 0.001);
    }

    #[test]
    fn test_win_rate_with_draws() {
        let stats = PlayerStats {
            player_id: "test".to_string(),
            elo: 1000,
            wins: 6,
            losses: 2,
            draws: 2,
            streak: 0,
            max_streak: 0,
            country: None,
            nickname: None,
            nickname_set: false,
        };

        let total_games = stats.wins + stats.losses + stats.draws;
        let win_rate = (stats.wins as f64 / total_games as f64) * 100.0;

        assert_eq!(total_games, 10);
        assert!((win_rate - 60.0).abs() < 0.001);
    }
}
