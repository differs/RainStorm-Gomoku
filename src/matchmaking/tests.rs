//! Unit tests for the matchmaking module
//!
//! Tests cover queue management, player matching,
//! and ELO-based matching algorithms.

use crate::matchmaking::{MatchmakingConfig, MatchmakingQueue, PlayerCandidate};

#[cfg(test)]
mod queue_tests {
    use super::*;

    #[test]
    fn test_new_queue() {
        let config = MatchmakingConfig::default();
        let queue = MatchmakingQueue::new(&config);
        assert!(queue.is_empty(), "New queue should be empty");
    }

    #[test]
    fn test_add_player() {
        let config = MatchmakingConfig::default();
        let mut queue = MatchmakingQueue::new(&config);

        let candidate = PlayerCandidate {
            player_id: "test_player_1".to_string(),
            elo: 1000,
            public_key: "pk_abc123".to_string(),
            country: Some("CN".to_string()),
            queued_at: std::time::Instant::now(),
        };

        queue.add(candidate.clone());
        assert!(!queue.is_empty());
        assert_eq!(queue.len(), 1);
    }

    #[test]
    fn test_remove_player() {
        let config = MatchmakingConfig::default();
        let mut queue = MatchmakingQueue::new(&config);

        let candidate = PlayerCandidate {
            player_id: "test_player_1".to_string(),
            elo: 1000,
            public_key: "pk_abc123".to_string(),
            country: Some("CN".to_string()),
            queued_at: std::time::Instant::now(),
        };

        queue.add(candidate.clone());
        let removed = queue.remove("test_player_1");
        assert!(removed.is_some());
        assert_eq!(removed.unwrap().player_id, "test_player_1");
        assert!(queue.is_empty());
    }

    #[test]
    fn test_remove_nonexistent_player() {
        let config = MatchmakingConfig::default();
        let mut queue = MatchmakingQueue::new(&config);

        let removed = queue.remove("nonexistent");
        assert!(removed.is_none());
    }
}

#[cfg(test)]
mod matching_algorithm_tests {
    use super::*;

    #[test]
    fn test_elo_difference_calculation() {
        let candidate_a = PlayerCandidate {
            player_id: "player_a".to_string(),
            elo: 1200,
            public_key: "pk_a".to_string(),
            country: Some("US".to_string()),
            queued_at: std::time::Instant::now(),
        };

        let candidate_b = PlayerCandidate {
            player_id: "player_b".to_string(),
            elo: 1000,
            public_key: "pk_b".to_string(),
            country: Some("US".to_string()),
            queued_at: std::time::Instant::now(),
        };

        let diff = (candidate_a.elo as i32 - candidate_b.elo as i32).abs();
        assert_eq!(diff, 200);
    }

    #[test]
    fn test_matchable_within_elo_threshold() {
        let config = MatchmakingConfig {
            max_elo_diff: 200,
            max_wait_seconds: 30,
            queue_check_interval_ms: 500,
            elo_expansion_rate: 10,
            base_elo_diff: 100,
        };

        let player_a = PlayerCandidate {
            player_id: "player_a".to_string(),
            elo: 1100,
            public_key: "pk_a".to_string(),
            country: None,
            queued_at: std::time::Instant::now(),
        };

        let player_b = PlayerCandidate {
            player_id: "player_b".to_string(),
            elo: 1000,
            public_key: "pk_b".to_string(),
            country: None,
            queued_at: std::time::Instant::now(),
        };

        // Within base threshold (100)
        let within =
            (player_a.elo as i32 - player_b.elo as i32).abs() <= config.base_elo_diff as i32;
        assert!(within);
    }

    #[test]
    fn test_expanded_threshold_over_time() {
        let config = MatchmakingConfig {
            max_elo_diff: 500,
            max_wait_seconds: 60,
            queue_check_interval_ms: 500,
            elo_expansion_rate: 10,
            base_elo_diff: 100,
        };

        // Simulate waiting time
        let wait_seconds = 30u64;
        let expanded_threshold =
            config.base_elo_diff as u64 + (wait_seconds * config.elo_expansion_rate);

        assert_eq!(expanded_threshold, 400);

        // Should match players with ELO diff of 400
        let player_a = PlayerCandidate {
            player_id: "player_a".to_string(),
            elo: 1400,
            public_key: "pk_a".to_string(),
            country: None,
            queued_at: std::time::Instant::now(),
        };

        let player_b = PlayerCandidate {
            player_id: "player_b".to_string(),
            elo: 1000,
            public_key: "pk_b".to_string(),
            country: None,
            queued_at: std::time::Instant::now(),
        };

        let elo_diff = (player_a.elo as i32 - player_b.elo as i32).abs() as u64;
        assert!(elo_diff <= expanded_threshold);
    }
}

#[cfg(test)]
mod matchmaking_config_tests {
    use super::*;

    #[test]
    fn test_default_config() {
        let config = MatchmakingConfig::default();

        assert_eq!(config.max_elo_diff, 200);
        assert_eq!(config.max_wait_seconds, 30);
        assert_eq!(config.queue_check_interval_ms, 500);
        assert_eq!(config.elo_expansion_rate, 10);
        assert_eq!(config.base_elo_diff, 100);
    }

    #[test]
    fn test_custom_config() {
        let config = MatchmakingConfig {
            max_elo_diff: 500,
            max_wait_seconds: 60,
            queue_check_interval_ms: 100,
            elo_expansion_rate: 20,
            base_elo_diff: 50,
        };

        assert_eq!(config.max_elo_diff, 500);
        assert_eq!(config.max_wait_seconds, 60);
        assert_eq!(config.queue_check_interval_ms, 100);
    }

    #[test]
    fn test_config_clone() {
        let config = MatchmakingConfig::default();
        let cloned = config.clone();

        assert_eq!(config.max_elo_diff, cloned.max_elo_diff);
    }
}

#[cfg(test)]
mod player_candidate_tests {
    use super::*;

    #[test]
    fn test_player_candidate_creation() {
        let candidate = PlayerCandidate {
            player_id: "test_id".to_string(),
            elo: 1500,
            public_key: "public_key_hex".to_string(),
            country: Some("JP".to_string()),
            queued_at: std::time::Instant::now(),
        };

        assert_eq!(candidate.player_id, "test_id");
        assert_eq!(candidate.elo, 1500);
        assert!(candidate.country.is_some());
    }

    #[test]
    fn test_player_candidate_clone() {
        let candidate = PlayerCandidate {
            player_id: "test_id".to_string(),
            elo: 1500,
            public_key: "pk".to_string(),
            country: None,
            queued_at: std::time::Instant::now(),
        };

        let cloned = candidate.clone();
        assert_eq!(candidate.player_id, cloned.player_id);
        assert_eq!(candidate.elo, cloned.elo);
    }
}
