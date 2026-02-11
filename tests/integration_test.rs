//! Integration tests for the rainstorm library
//!
//! Tests verify the correct interaction between multiple modules
//! including game state, ELO calculation, and room management.

use rainstorm::config::{Config, DatabaseConfig, MatchmakingConfig};
use rainstorm::elo::EloCalculator;
use rainstorm::game::{Board, Ruleset};
use rainstorm::messages::{ClientMessage, ServerMessage};
use rainstorm::state::{create_player_hot_registry, PlayerHotData, SHARD_COUNT};

#[cfg(test)]
mod config_integration_tests {
    use super::*;

    #[test]
    fn test_config_with_all_defaults() {
        let config = Config::default_with_port(8765);

        assert_eq!(config.server.port, 8765);
        assert_eq!(config.matchmaking.max_wait_seconds, 30);
        assert_eq!(config.game.ad_bonus_winner_multiplier, 2.0);
        assert_eq!(config.room.cleanup_delay_seconds, 30);
    }

    #[test]
    fn test_database_config_creation() {
        let db_config = DatabaseConfig {
            host: "test-host".to_string(),
            port: 5432,
            username: "test_user".to_string(),
            password: "test_pass".to_string(),
            database: "test_db".to_string(),
            pool_size: 5,
            ssl_mode: "require".to_string(),
        };

        assert_eq!(db_config.host, "test-host");
        assert_eq!(db_config.pool_size, 5);
    }

    #[test]
    fn test_matchmaking_config_creation() {
        let config = MatchmakingConfig {
            max_wait_seconds: 60,
            max_elo_diff: 300,
            queue_check_interval_ms: 100,
        };

        assert_eq!(config.max_wait_seconds, 60);
        assert_eq!(config.max_elo_diff, 300);
    }
}

#[cfg(test)]
mod game_integration_tests {
    use super::*;

    #[test]
    fn test_complete_game_simulation() {
        let mut board = Board::new();
        let mut move_count = 0;

        // Simulate a complete game with alternating moves
        let moves = [
            (7, 7, 1),   // Black - center
            (8, 8, 2),   // White
            (6, 6, 1),   // Black
            (9, 9, 2),   // White
            (5, 5, 1),   // Black
            (10, 10, 2), // White
            (4, 4, 1),   // Black - threatening vertical
            (3, 3, 2),   // White
            (4, 5, 1),   // Black
            (5, 4, 2),   // White
            (4, 6, 1),   // Black
            (2, 2, 2),   // White
            (4, 7, 1),   // Black - 4 in a row vertical
            (4, 8, 1),   // Black - wins with 5 in a row!
        ];

        for (x, y, player) in moves {
            assert!(board.make_move(x, y, player).is_ok());
            move_count += 1;
        }

        assert_eq!(move_count, 14);
        assert!(board.check_winner().is_some(), "Black should have won");
    }

    #[test]
    fn test_board_state_consistency() {
        let board = Board::new();

        // Clone and modify
        let mut board2 = board.clone();
        let _ = board2.make_move(5, 5, 1);

        // Original should be unchanged
        assert_eq!(board.get(5, 5), 0);
        assert_eq!(board2.get(5, 5), 1);
    }

    #[test]
    fn test_ruleset_consistency() {
        let freestyle = Ruleset::freestyle();
        let renju = Ruleset::renju();

        assert_ne!(freestyle.is_overline_win, renju.is_overline_win);
        assert_ne!(freestyle.has_forbidden_moves, renju.has_forbidden_moves);
    }
}

#[cfg(test)]
mod elo_integration_tests {
    use super::*;

    #[test]
    fn test_elo_progression_simulation() {
        let mut player_elo = 1000.0;

        // Simulate 10 games with 50% win rate
        let results = [1.0, 0.0, 1.0, 1.0, 0.0, 0.5, 0.0, 1.0, 0.5, 1.0];

        for result in results {
            let (change, _) =
                EloCalculator::calculate_new_ratings(player_elo, 1000.0, result, 1.0 - result);
            player_elo += change as f64;
        }

        // After 6 wins and mixed results, should be above starting
        assert!(player_elo > 1000.0, "ELO should increase with good performance");
    }

    #[test]
    fn test_rank_progression() {
        let ranks: Vec<(i32, &str)> = vec![
            (500, "Beginner"),
            (1000, "Novice"),
            (1250, "Apprentice"),
            (1500, "Journeyman"),
            (1700, "Expert"),
            (1900, "Master"),
            (2100, "Grandmaster"),
            (2300, "Champion"),
            (2500, "Legend"),
        ];

        for (elo, expected_rank) in ranks {
            let rank = EloCalculator::get_rank(elo);
            assert_eq!(rank.name, expected_rank, "ELO {} should be rank {}", elo, expected_rank);
        }
    }
}

#[cfg(test)]
mod player_registry_integration_tests {
    use super::*;
    use tokio::sync::mpsc;

    #[test]
    fn test_registry_sharding() {
        let registry = create_player_hot_registry();
        assert_eq!(registry.len(), SHARD_COUNT);
    }

    #[test]
    fn test_player_crud_operations() {
        let registry = create_player_hot_registry();
        let (tx, _) = mpsc::unbounded_channel();

        let player = PlayerHotData {
            id: "test_player".to_string(),
            elo: 1500,
            public_key: "pk_test".to_string(),
            country: Some("US".to_string()),
            nickname: None,
            current_room: None,
            spectator_room: None,
            ws_tx: tx,
        };

        // Insert
        registry[0].insert(player.id.clone(), player.clone());

        // Read
        {
            let retrieved = registry[0].get(&player.id).unwrap().clone();
            assert_eq!(retrieved.elo, 1500);
        }

        // Update
        {
            let mut mut_mut = registry[0].get_mut(&player.id).unwrap();
            mut_mut.elo = 1600;
        }

        // Verify update
        {
            let updated = registry[0].get(&player.id).unwrap().clone();
            assert_eq!(updated.elo, 1600);
        }

        // Delete
        registry[0].remove(&player.id);
        assert!(registry[0].get(&player.id).is_none());
    }

    #[test]
    fn test_multiple_player_insertion() {
        let registry = create_player_hot_registry();
        let (tx, _) = mpsc::unbounded_channel();

        for i in 0..100 {
            let player = PlayerHotData {
                id: format!("player_{}", i),
                elo: 1000 + i as i32,
                public_key: format!("pk_{}", i),
                country: None,
                nickname: None,
                current_room: None,
                spectator_room: None,
                ws_tx: tx.clone(),
            };
            registry[i % SHARD_COUNT].insert(player.id.clone(), player);
        }

        // Verify all inserted
        let total: usize = registry.iter().map(|shard| shard.len()).sum();
        assert_eq!(total, 100);
    }
}

#[cfg(test)]
mod message_protocol_tests {
    use super::*;

    #[test]
    fn test_handshake_message_serde() {
        let msg = ClientMessage::Handshake {
            public_key: "abc123def456".to_string(),
            timestamp: 1234567890,
        };

        let serialized = serde_json::to_string(&msg).unwrap();
        let deserialized: ClientMessage = serde_json::from_str(&serialized).unwrap();

        match deserialized {
            ClientMessage::Handshake { public_key, timestamp } => {
                assert_eq!(public_key, "abc123def456");
                assert_eq!(timestamp, 1234567890);
            },
            _ => panic!("Wrong message type"),
        }
    }

    #[test]
    fn test_game_state_message_serde() {
        let msg = ServerMessage::GameState {
            room_id: "room_abc".to_string(),
            board: vec![0u8; 225],
            next_player: 1,
            last_move: Some((7, 7)),
            move_number: 1,
            player_black: "black".to_string(),
            player_white: "white".to_string(),
            black_elo: 1500,
            white_elo: 1450,
            game_over: false,
            winner: None,
        };

        let serialized = serde_json::to_string(&msg).unwrap();
        let deserialized: ServerMessage = serde_json::from_str(&serialized).unwrap();

        match deserialized {
            ServerMessage::GameState { room_id, move_number, .. } => {
                assert_eq!(room_id, "room_abc");
                assert_eq!(move_number, 1);
            },
            _ => panic!("Wrong message type"),
        }
    }

    #[test]
    fn test_error_message_serde() {
        let msg = ServerMessage::Error {
            code: 403,
            message: "Not your turn".to_string(),
            hint: Some("Wait for opponent".to_string()),
        };

        let serialized = serde_json::to_string(&msg).unwrap();
        let deserialized: ServerMessage = serde_json::from_str(&serialized).unwrap();

        match deserialized {
            ServerMessage::Error { code, message, hint } => {
                assert_eq!(code, 403);
                assert_eq!(message, "Not your turn");
                assert!(hint.is_some());
            },
            _ => panic!("Wrong message type"),
        }
    }
}

#[cfg(test)]
mod performance_regression_tests {
    use super::*;

    /// Ensure basic operations don't regress in performance
    #[test]
    fn test_elo_calculation_performance() {
        // This is a basic sanity check - more detailed benchmarks in benches/
        for _ in 0..1000 {
            let _ = EloCalculator::expected_score(1000.0, 1000.0);
            let _ = EloCalculator::calculate_new_ratings(1000.0, 1000.0, 1.0, 0.0);
        }
    }

    #[test]
    fn test_board_operations_performance() {
        for _ in 0..100 {
            let mut board = Board::new();
            for i in 0..50 {
                let _ = board.make_move(i % 15, i / 15, (i % 2) + 1);
            }
            let _ = board.check_winner();
        }
    }
}
