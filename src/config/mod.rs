//! Configuration management
//!
//! This module provides configuration structures for the server, including
//! server settings, game rules, matchmaking parameters, database configuration,
//! and logging options. Configuration is loaded from a YAML file.

use serde::Deserialize;
use std::fs;

/// Main configuration container for the Rainstorm game server.
///
/// This struct holds all configuration sections which can be loaded from a YAML file
/// or set programmatically. All fields are public to allow direct modification when needed.
#[derive(Debug, Clone, Deserialize)]
pub struct Config {
    /// Server network configuration
    pub server: ServerConfig,
    /// Cryptographic key configuration
    pub crypto: CryptoConfig,
    /// Game rules and timing configuration
    pub game: GameConfig,
    /// Matchmaking queue configuration
    pub matchmaking: MatchmakingConfig,
    /// Redis cache connection configuration
    pub redis: RedisConfig,
    /// PostgreSQL database connection configuration
    pub database: DatabaseConfig,
    /// GeoIP database configuration
    pub geoip: GeoIPConfig,
    /// Logging and output configuration
    pub logging: LoggingConfig,
    /// Room management configuration
    pub room: RoomConfig,
    /// Rate limiting configuration
    pub rate_limit: RateLimitConfig,
    /// Metrics and monitoring configuration
    pub metrics: MetricsConfig,
}

/// Network server configuration.
#[derive(Debug, Clone, Deserialize)]
pub struct ServerConfig {
    /// IP address to bind to (e.g., "0.0.0.0" for all interfaces)
    pub host: String,
    /// TCP port to listen on
    pub port: u16,
}

impl Default for ServerConfig {
    fn default() -> Self {
        Self { host: "0.0.0.0".to_string(), port: 8765 }
    }
}

/// Cryptographic configuration for player authentication.
#[derive(Debug, Clone, Deserialize)]
pub struct CryptoConfig {
    /// Base64-encoded Ed25519 public key for root certificate verification
    pub root_public_key: String,
}

impl Default for CryptoConfig {
    fn default() -> Self {
        Self { root_public_key: "".to_string() }
    }
}

/// Matchmaking queue configuration.
#[derive(Debug, Clone, Deserialize)]
pub struct MatchmakingConfig {
    /// Maximum time a player can wait in queue (in seconds)
    pub max_wait_seconds: u64,
    /// Maximum ELO difference between matched players
    pub max_elo_diff: u32,
    /// How often to check and process the queue (in milliseconds)
    pub queue_check_interval_ms: u64,
}

impl Default for MatchmakingConfig {
    fn default() -> Self {
        Self {
            max_wait_seconds: 60,
            max_elo_diff: 500,
            queue_check_interval_ms: 500,
        }
    }
}

/// Game rules and timing configuration.
#[derive(Debug, Clone, Deserialize)]
pub struct GameConfig {
    /// Time before disconnected player forfeits (in seconds)
    pub disconnect_timeout_seconds: u64,
    /// Time allowed per move (in seconds)
    pub move_timeout_seconds: u64,
    /// ELO penalty multiplier for forfeits (1.0 = no penalty)
    pub forfeit_elo_penalty_multiplier: f64,
    /// How long to cache game state in Redis (in seconds)
    pub game_state_ttl_seconds: u64,
    /// ELO multiplier for ad bonus when winning
    pub ad_bonus_winner_multiplier: f64,
    /// ELO multiplier for ad bonus when losing
    pub ad_bonus_loser_multiplier: f64,
}

impl Default for GameConfig {
    fn default() -> Self {
        Self {
            disconnect_timeout_seconds: 120,
            move_timeout_seconds: 60,
            forfeit_elo_penalty_multiplier: 1.5,
            game_state_ttl_seconds: 120,
            ad_bonus_winner_multiplier: 2.0,
            ad_bonus_loser_multiplier: 0.5,
        }
    }
}

/// Redis cache connection configuration.
#[derive(Debug, Clone, Deserialize)]
pub struct RedisConfig {
    /// Redis server hostname
    pub host: String,
    /// Redis server port
    pub port: u16,
    /// Redis authentication password
    pub password: String,
    /// Redis database number (0-15)
    pub db: u32,
    /// Game state TTL in Redis (in seconds)
    pub game_state_ttl_seconds: u64,
    /// Game outcome TTL in Redis (in seconds)
    pub outcome_ttl_seconds: u64,
    /// Connection pool size
    pub pool_size: u32,
}

impl Default for RedisConfig {
    fn default() -> Self {
        Self {
            host: "localhost".to_string(),
            port: 6379,
            password: "".to_string(),
            db: 0,
            game_state_ttl_seconds: 120,
            outcome_ttl_seconds: 259200, // 3天
            pool_size: 10,
        }
    }
}

/// PostgreSQL database connection configuration.
#[derive(Debug, Clone, Deserialize)]
pub struct DatabaseConfig {
    /// Database server hostname
    pub host: String,
    /// Database server port
    pub port: u16,
    /// Database username
    pub username: String,
    /// Database password
    pub password: String,
    /// Database name
    pub database: String,
    /// Maximum connection pool size
    pub pool_size: u32,
    /// PostgreSQL SSL mode (e.g., "require", "prefer")
    pub ssl_mode: String,
}

impl Default for DatabaseConfig {
    fn default() -> Self {
        Self {
            host: "localhost".to_string(),
            port: 5432,
            username: "gomoku".to_string(),
            password: "gomoku_password".to_string(),
            database: "gomoku_stats".to_string(),
            pool_size: 10,
            ssl_mode: "prefer".to_string(),
        }
    }
}

/// GeoIP database configuration for player country detection.
#[derive(Debug, Clone, Deserialize)]
pub struct GeoIPConfig {
    /// Path to the IP2Region database file
    pub database_path: String,
    /// How long to cache IP lookups (in seconds)
    pub cache_ttl_seconds: u64,
}

impl Default for GeoIPConfig {
    fn default() -> Self {
        Self { database_path: "".to_string(), cache_ttl_seconds: 3600 }
    }
}

/// Logging configuration for the server.
#[derive(Debug, Clone, Deserialize)]
pub struct LoggingConfig {
    /// Log level (e.g., "debug", "info", "warn", "error")
    pub level: String,
    /// Log file path
    pub file: String,
    /// Whether to use colored output
    pub colors: bool,
    /// Format string for timestamps
    pub timestamp_format: String,
}

impl Default for LoggingConfig {
    fn default() -> Self {
        Self {
            level: "info".to_string(),
            file: "/tmp/rainstorm.log".to_string(),
            colors: true,
            timestamp_format: "YYYY-MM-DD HH:mm:ss".to_string(),
        }
    }
}

/// Room management configuration.
#[derive(Debug, Clone, Deserialize)]
pub struct RoomConfig {
    /// Time before an idle room is closed (in seconds)
    pub idle_timeout_seconds: u64,
    /// Maximum number of spectators per room
    pub max_spectators: usize,
    /// Delay before cleanup after game ends (in seconds)
    pub cleanup_delay_seconds: u64,
}

impl Default for RoomConfig {
    fn default() -> Self {
        Self {
            idle_timeout_seconds: 300,
            max_spectators: 50,
            cleanup_delay_seconds: 30,
        }
    }
}

/// Rate limiting configuration for client connections.
#[derive(Debug, Clone, Deserialize)]
pub struct RateLimitConfig {
    /// Maximum WebSocket messages per second per connection
    pub max_messages_per_second: u32,
    /// Maximum moves per minute per connection
    pub max_moves_per_minute: u32,
    /// Expected ping interval (in seconds)
    pub ping_interval_seconds: u64,
    /// Connection timeout (in seconds)
    pub connection_timeout_seconds: u64,
}

impl Default for RateLimitConfig {
    fn default() -> Self {
        Self {
            max_messages_per_second: 100,
            max_moves_per_minute: 60,
            ping_interval_seconds: 30,
            connection_timeout_seconds: 300,
        }
    }
}

/// Metrics and monitoring configuration.
#[derive(Debug, Clone, Deserialize)]
pub struct MetricsConfig {
    /// Whether metrics collection is enabled
    pub enabled: bool,
    /// HTTP endpoint path for metrics
    pub path: String,
    /// How often to update metrics (in seconds)
    pub interval_seconds: u64,
}

impl Default for MetricsConfig {
    fn default() -> Self {
        Self {
            enabled: false,
            path: "/metrics".to_string(),
            interval_seconds: 10,
        }
    }
}

impl Config {
    /// Load configuration from YAML file.
    ///
    /// Searches for config files in the following order:
    /// 1. `CONFIG_FILE` environment variable
    /// 2. `config.yaml` in current directory
    /// 3. `deploy/config.yaml`
    /// 4. `/etc/gomoku/config.yaml`
    ///
    /// Returns an error if no config file is found or parsing fails.
    pub fn load() -> Result<Self, config::ConfigError> {
        let config_paths = vec!["config.yaml", "deploy/config.yaml", "/etc/gomoku/config.yaml"];

        if let Ok(config_file) = std::env::var("CONFIG_FILE") {
            if let Ok(content) = fs::read_to_string(&config_file) {
                return Ok(config::Config::builder()
                    .add_source(config::File::from_str(&content, config::FileFormat::Yaml))
                    .build()?
                    .try_deserialize()?);
            }
        }

        for path in config_paths {
            if let Ok(content) = fs::read_to_string(path) {
                return Ok(config::Config::builder()
                    .add_source(config::File::from_str(&content, config::FileFormat::Yaml))
                    .build()?
                    .try_deserialize()?);
            }
        }

        Err(config::ConfigError::Message("No config file found".to_string()))
    }

    /// Create a configuration with default values, using the specified port.
    ///
    /// This is useful for development or testing when no config file is available.
    pub fn default_with_port(port: u16) -> Self {
        Self {
            server: ServerConfig { host: "0.0.0.0".to_string(), port },
            crypto: CryptoConfig::default(),
            game: GameConfig::default(),
            matchmaking: MatchmakingConfig::default(),
            redis: RedisConfig::default(),
            database: DatabaseConfig::default(),
            geoip: GeoIPConfig::default(),
            logging: LoggingConfig::default(),
            room: RoomConfig::default(),
            rate_limit: RateLimitConfig::default(),
            metrics: MetricsConfig::default(),
        }
    }
}
