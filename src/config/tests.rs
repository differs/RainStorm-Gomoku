//! Unit tests for the config module
//!
//! Tests cover configuration loading, default values,
//! and validation.

#[cfg(test)]
mod config_loading_tests {
    use crate::config::{Config, DatabaseConfig, MatchmakingConfig, ServerConfig};
    use std::path::PathBuf;

    #[test]
    fn test_server_config_defaults() {
        let config = ServerConfig::default();
        assert_eq!(config.host, "0.0.0.0");
        assert_eq!(config.port, 8765);
    }

    #[test]
    fn test_database_config_defaults() {
        let config = DatabaseConfig::default();
        assert_eq!(config.host, "localhost");
        assert_eq!(config.port, 5432);
        assert_eq!(config.username, "gomoku");
        assert_eq!(config.database, "gomoku_stats");
        assert_eq!(config.pool_size, 10);
        assert_eq!(config.ssl_mode, "prefer");
    }

    #[test]
    fn test_matchmaking_config_defaults() {
        let config = MatchmakingConfig::default();
        assert_eq!(config.max_wait_seconds, 30);
        assert_eq!(config.max_elo_diff, 200);
        assert_eq!(config.queue_check_interval_ms, 500);
    }
}

#[cfg(test)]
mod config_validation_tests {
    use crate::config::{Config, GameConfig, RoomConfig};

    #[test]
    fn test_room_config_defaults() {
        let config = RoomConfig::default();
        assert_eq!(config.idle_timeout_seconds, 300);
        assert_eq!(config.max_spectators, 50);
        assert_eq!(config.cleanup_delay_seconds, 30);
    }

    #[test]
    fn test_game_config_defaults() {
        let config = GameConfig::default();
        assert_eq!(config.disconnect_timeout_seconds, 120);
        assert_eq!(config.move_timeout_seconds, 60);
        assert_eq!(config.ad_bonus_winner_multiplier, 2.0);
        assert_eq!(config.ad_bonus_loser_multiplier, 0.5);
    }

    #[test]
    fn test_redis_config_defaults() {
        use crate::config::RedisConfig;

        let config = RedisConfig::default();
        assert_eq!(config.host, "localhost");
        assert_eq!(config.port, 6379);
        assert_eq!(config.password, "");
        assert_eq!(config.db, 0);
        assert_eq!(config.outcome_ttl_seconds, 259200); // 3 days
    }
}

#[cfg(test)]
mod config_serialization_tests {
    use crate::config::Config;
    use serde::Deserialize;

    #[derive(Deserialize)]
    struct TestConfig {
        server: TestServer,
    }

    #[derive(Deserialize)]
    struct TestServer {
        host: String,
        port: u16,
    }

    #[test]
    fn test_yaml_parsing() {
        let yaml = r#"
server:
  host: "127.0.0.1"
  port: 8080
"#;
        let config: TestConfig = serde_yaml::from_str(yaml).unwrap();
        assert_eq!(config.server.host, "127.0.0.1");
        assert_eq!(config.server.port, 8080);
    }

    #[test]
    fn test_toml_parsing() {
        let toml = r#"
[server]
host = "192.168.1.1"
port = 9000
"#;
        let config: TestConfig = toml::from_str(toml).unwrap();
        assert_eq!(config.server.host, "192.168.1.1");
        assert_eq!(config.server.port, 9000);
    }
}

#[cfg(test)]
mod config_clone_tests {
    use crate::config::Config;

    #[test]
    fn test_config_is_cloneable() {
        let config = Config::default_with_port(8080);
        let cloned = config.clone();

        assert_eq!(config.server.port, cloned.server.port);
        assert_eq!(config.database.host, cloned.database.host);
    }
}

#[cfg(test)]
mod config_display_tests {
    use crate::config::{DatabaseConfig, ServerConfig};

    #[test]
    fn test_server_config_display() {
        let config = ServerConfig {
            host: "0.0.0.0".to_string(),
            port: 8765,
        };
        let display = format!("{}", config);
        assert!(display.contains("0.0.0.0"));
        assert!(display.contains("8765"));
    }
}
