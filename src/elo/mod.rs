//! ELO rating calculation and rank management
//!
//! This module provides the ELO rating system implementation including:
//! - Expected score calculation between two ratings
//! - Rating updates based on game results
//! - Rank determination and progression
//! - Ad bonus multipliers for special rewards

use serde::Serialize;

/// Internal K-factor for ELO calculations.
/// Controls how much ratings change after each game.
pub(crate) const K_FACTOR: f64 = 32.0;
/// Default starting ELO for new players.
pub const _DEFAULT_ELO: f64 = 1000.0;

/// Player rank information based on ELO rating.
#[derive(Debug, Clone, Serialize)]
pub struct RankInfo {
    /// Rank tier number (1-10)
    pub rank: u8,
    /// Human-readable rank name
    pub name: String,
    /// Minimum ELO for this rank
    pub min_elo: u32,
    /// Maximum ELO for this rank
    pub max_elo: u32,
}

/// ELO rating calculation utilities.
///
/// Provides static methods for:
/// - Expected score calculation
/// - Rating updates based on game results
/// - Rank determination from ELO
pub struct EloCalculator;

/// ELO score for player A against player B.
///
/// Uses the standard formula: E = 1 / (1 + 10^((Rb - Ra) / 400))
impl EloCalculator {
    /// Calculate expected score for player A against player B.
    ///
    /// Returns a value between 0 and 1 representing the probability
    /// that player A will win against player B.
    pub fn expected_score(rating_a: f64, rating_b: f64) -> f64 {
        1.0 / (1.0 + 10.0_f64.powf((rating_b - rating_a) / 400.0))
    }

    /// Calculate new ratings for both players after a game.
    ///
    /// Returns a tuple of (rating_change_a, rating_change_b).
    /// Uses K_FACTOR to determine the magnitude of rating changes.
    pub fn calculate_new_ratings(
        rating_a: f64,
        rating_b: f64,
        score_a: f64,
        score_b: f64,
    ) -> (i32, i32) {
        let expected_a = Self::expected_score(rating_a, rating_b);
        let expected_b = Self::expected_score(rating_b, rating_a);

        let new_rating_a = rating_a + K_FACTOR * (score_a - expected_a);
        let new_rating_b = rating_b + K_FACTOR * (score_b - expected_b);

        let change_a = (new_rating_a - rating_a).round() as i32;
        let change_b = (new_rating_b - rating_b).round() as i32;

        (change_a, change_b)
    }

    /// Convert game result string to score values.
    ///
    /// Returns (score_a, score_b) where 1.0 is a win, 0.0 is a loss, 0.5 is a draw.
    pub fn game_result_to_score(result: &str) -> (f64, f64) {
        match result {
            "win" => (1.0, 0.0),
            "loss" => (0.0, 1.0),
            "draw" => (0.5, 0.5),
            _ => (0.0, 0.0),
        }
    }

    /// Get the rank information for a given ELO rating.
    ///
    /// Returns RankInfo with the appropriate rank tier, name, and ELO range.
    pub fn get_rank(elo: i32) -> RankInfo {
        match elo {
            0..=999 => RankInfo { rank: 1, name: "Beginner".to_string(), min_elo: 0, max_elo: 999 },
            1000..=1199 => RankInfo {
                rank: 2,
                name: "Novice".to_string(),
                min_elo: 1000,
                max_elo: 1199,
            },
            1200..=1399 => RankInfo {
                rank: 3,
                name: "Apprentice".to_string(),
                min_elo: 1200,
                max_elo: 1399,
            },
            1400..=1599 => RankInfo {
                rank: 4,
                name: "Journeyman".to_string(),
                min_elo: 1400,
                max_elo: 1599,
            },
            1600..=1799 => RankInfo {
                rank: 5,
                name: "Expert".to_string(),
                min_elo: 1600,
                max_elo: 1799,
            },
            1800..=1999 => RankInfo {
                rank: 6,
                name: "Master".to_string(),
                min_elo: 1800,
                max_elo: 1999,
            },
            2000..=2199 => RankInfo {
                rank: 7,
                name: "Grandmaster".to_string(),
                min_elo: 2000,
                max_elo: 2199,
            },
            2200..=2399 => RankInfo {
                rank: 8,
                name: "Champion".to_string(),
                min_elo: 2200,
                max_elo: 2399,
            },
            _ => RankInfo {
                rank: 9,
                name: "Legend".to_string(),
                min_elo: 2400,
                max_elo: u32::MAX,
            },
        }
    }

    /// Calculate ELO change with ad bonus multipliers
    /// winner_multiplier: ELO gain multiplier for winner (e.g., 2.0 for ad bonus)
    /// loser_multiplier: ELO loss multiplier for loser (e.g., 0.5 for ad bonus)
    pub fn calculate_with_ad_bonus(
        winner_elo: i32,
        loser_elo: i32,
        is_draw: bool,
        winner_multiplier: f64,
        loser_multiplier: f64,
    ) -> (i32, i32) {
        if is_draw {
            return (0, 0);
        }

        let expected_winner = Self::expected_score(winner_elo as f64, loser_elo as f64);
        let expected_loser = Self::expected_score(loser_elo as f64, winner_elo as f64);

        let base_winner_change = (K_FACTOR * (1.0 - expected_winner)).round() as i32;
        let base_loser_change = (K_FACTOR * (0.0 - expected_loser)).round() as i32;

        let winner_change = (base_winner_change as f64 * winner_multiplier).round() as i32;
        let loser_change = (base_loser_change as f64 * loser_multiplier).round() as i32;

        (winner_change, loser_change)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_expected_score_equal_ratings() {
        let expected = EloCalculator::expected_score(1000.0, 1000.0);
        assert!((expected - 0.5).abs() < 0.001);
    }

    #[test]
    fn test_expected_score_higher_rated() {
        let expected = EloCalculator::expected_score(1200.0, 1000.0);
        assert!(expected > 0.5);
        assert!((expected - 0.76).abs() < 0.01);
    }

    #[test]
    fn test_expected_score_lower_rated() {
        let expected = EloCalculator::expected_score(800.0, 1000.0);
        assert!(expected < 0.5);
        assert!((expected - 0.24).abs() < 0.01);
    }

    #[test]
    fn test_calculate_new_ratings_win() {
        let (change_a, change_b) = EloCalculator::calculate_new_ratings(1000.0, 1000.0, 1.0, 0.0);
        assert_eq!(change_a, 16);
        assert_eq!(change_b, -16);
    }

    #[test]
    fn test_calculate_new_ratings_loss() {
        let (change_a, change_b) = EloCalculator::calculate_new_ratings(1000.0, 1000.0, 0.0, 1.0);
        assert_eq!(change_a, -16);
        assert_eq!(change_b, 16);
    }

    #[test]
    fn test_calculate_new_ratings_draw() {
        let (change_a, change_b) = EloCalculator::calculate_new_ratings(1000.0, 1000.0, 0.5, 0.5);
        assert_eq!(change_a, 0);
        assert_eq!(change_b, 0);
    }

    #[test]
    fn test_get_rank_beginner() {
        let rank = EloCalculator::get_rank(500);
        assert_eq!(rank.rank, 1);
        assert_eq!(rank.name, "Beginner");
    }

    #[test]
    fn test_get_rank_legend() {
        let rank = EloCalculator::get_rank(2500);
        assert_eq!(rank.rank, 9);
        assert_eq!(rank.name, "Legend");
    }

    #[test]
    fn test_game_result_to_score_win() {
        let (a, b) = EloCalculator::game_result_to_score("win");
        assert_eq!(a, 1.0);
        assert_eq!(b, 0.0);
    }

    #[test]
    fn test_game_result_to_score_loss() {
        let (a, b) = EloCalculator::game_result_to_score("loss");
        assert_eq!(a, 0.0);
        assert_eq!(b, 1.0);
    }

    #[test]
    fn test_game_result_to_score_draw() {
        let (a, b) = EloCalculator::game_result_to_score("draw");
        assert_eq!(a, 0.5);
        assert_eq!(b, 0.5);
    }
}
