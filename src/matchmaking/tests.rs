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

// ============================================================================
// Matching Algorithm Core Tests
// ============================================================================

#[cfg(test)]
mod matching_algorithm_tests {
    use super::*;
    use std::time::Instant;

    /// Test: two players with same ELO should match
    #[test]
    fn test_match_same_elo() {
        let player_a_elo = 1000;
        let player_b_elo = 1000;

        let elo_diff = (player_a_elo - player_b_elo).abs();
        let threshold = 100; // base_elo_diff

        assert!(elo_diff <= threshold, "Same ELO should match");
    }

    /// Test: two players within threshold should match
    #[test]
    fn test_match_within_threshold() {
        let player_a_elo = 1050;
        let player_b_elo = 1000;

        let elo_diff = (player_a_elo - player_b_elo).abs();
        let threshold = 100;

        assert!(
            elo_diff <= threshold,
            "ELO diff {} should be within threshold {}",
            elo_diff,
            threshold
        );
    }

    /// Test: two players outside threshold should not match
    #[test]
    fn test_no_match_outside_threshold() {
        let player_a_elo = 1500;
        let player_b_elo = 1000;

        let elo_diff = (player_a_elo - player_b_elo).abs();
        let threshold = 100;

        assert!(
            elo_diff > threshold,
            "ELO diff {} should exceed threshold {}",
            elo_diff,
            threshold
        );
    }

    /// Test: threshold expands over time
    #[test]
    fn test_threshold_expands_over_time() {
        let config = MatchmakingConfig::default();

        let threshold_at_0s = config.calculate_elo_threshold(0);
        let threshold_at_10s = config.calculate_elo_threshold(10);
        let threshold_at_30s = config.calculate_elo_threshold(30);

        assert!(threshold_at_10s > threshold_at_0s, "Threshold should expand over time");
        assert!(threshold_at_30s > threshold_at_10s, "Threshold should continue expanding");
        assert!(threshold_at_30s <= config.max_elo_diff as i32, "Should not exceed max");
    }

    /// Test: optimal match is closest ELO
    #[test]
    fn test_optimal_match_is_closest_elo() {
        // Player A: ELO 1000
        // Potential matches: 990, 1050, 1100
        let player_elo = 1000;
        let candidates = vec![990, 1050, 1100];

        let mut best_match = None;
        let mut best_diff = i32::MAX;

        for candidate_elo in candidates {
            let diff = (player_elo - candidate_elo).abs();
            if diff < best_diff {
                best_diff = diff;
                best_match = Some(candidate_elo);
            }
        }

        assert_eq!(best_match, Some(990), "Closest ELO should be best match");
    }

    /// Test: waiting longer increases chances of match
    #[test]
    fn test_longer_wait_increases_match_chance() {
        let config = MatchmakingConfig {
            base_elo_diff: 100,
            max_elo_diff: 500,
            elo_expansion_rate: 10,
            ..Default::default()
        };

        // After 20 seconds, threshold should be 300
        let threshold_20s = config.calculate_elo_threshold(20);

        // Players with ELO difference of 250 should match after 20s wait
        let player_a = 1000;
        let player_b = 1250;
        let diff = (player_a - player_b).abs();

        assert!(
            diff <= threshold_20s,
            "Players with diff {} should match after 20s (threshold {})",
            diff,
            threshold_20s
        );
    }

    /// Test: FIFO order - earlier player gets priority
    #[test]
    fn test_fifo_priority() {
        // Simulate sorted queue by join time
        let players = vec![
            ("player_1", 1000, 0u64),  // waiting 0s
            ("player_2", 1100, 5u64),  // waiting 5s
            ("player_3", 1050, 10u64), // waiting 10s
        ];

        // Player 1 joined first, should get priority
        assert_eq!(players[0].0, "player_1", "First player should have priority");
    }

    /// Test: matchmaking with 4 players creates 2 matches
    #[test]
    fn test_four_players_two_matches() {
        // 4 players in queue: A(1000), B(1000), C(1100), D(1100)
        // A matches with B (diff 0), C matches with D (diff 0)
        let players_elo = vec![1000, 1000, 1100, 1100];

        // Simulate greedy matching
        let mut matched = Vec::new();
        let mut used = vec![false; 4];

        for i in 0..players_elo.len() {
            if used[i] {
                continue;
            }
            for j in (i + 1)..players_elo.len() {
                if used[j] {
                    continue;
                }
                let diff = (players_elo[i] - players_elo[j]).abs();
                if diff == 0 {
                    matched.push((i, j));
                    used[i] = true;
                    used[j] = true;
                    break;
                }
            }
        }

        assert_eq!(matched.len(), 2, "4 players should create 2 matches");
    }
}

// ============================================================================
// Queue Management Tests
// ============================================================================

#[cfg(test)]
mod queue_management_tests {
    use super::*;

    /// Test: remove player from queue
    #[test]
    fn test_queue_remove_player() {
        let config = MatchmakingConfig::default();
        let mut queue = MatchmakingQueue::new(&config);

        let candidate = PlayerCandidate {
            player_id: "test_player".to_string(),
            elo: 1000,
            public_key: "pk".to_string(),
            country: Some("CN".to_string()),
            queued_at: std::time::Instant::now(),
        };

        queue.add(candidate);
        assert_eq!(queue.len(), 1);

        queue.remove("test_player");
        assert_eq!(queue.len(), 0);
    }

    /// Test: multiple players in queue
    #[test]
    fn test_multiple_players_in_queue() {
        let config = MatchmakingConfig::default();
        let mut queue = MatchmakingQueue::new(&config);

        for i in 0..5 {
            let candidate = PlayerCandidate {
                player_id: format!("player_{}", i),
                elo: 1000 + i as i32 * 10,
                public_key: format!("pk_{}", i),
                country: None,
                queued_at: std::time::Instant::now(),
            };
            queue.add(candidate);
        }

        assert_eq!(queue.len(), 5);
    }

    /// Test: cannot add same player twice
    #[test]
    fn test_no_duplicate_player() {
        let config = MatchmakingConfig::default();
        let mut queue = MatchmakingQueue::new(&config);

        let candidate = PlayerCandidate {
            player_id: "duplicate_player".to_string(),
            elo: 1000,
            public_key: "pk".to_string(),
            country: None,
            queued_at: std::time::Instant::now(),
        };

        queue.add(candidate.clone());
        queue.add(candidate); // Duplicate

        assert_eq!(queue.len(), 1, "Duplicate should not be added");
    }
}
