//! Unit tests for the ELO module
//!
//! Tests cover ELO calculation, expected score computation,
//! rank determination, and ad bonus calculations.

use crate::elo::{EloCalculator, RankInfo, K_FACTOR};

#[cfg(test)]
mod expected_score_tests {
    use super::*;

    /// Test that expected score for equal ratings is exactly 0.5
    #[test]
    fn test_expected_score_equal_ratings() {
        let expected = EloCalculator::expected_score(1000.0, 1000.0);
        assert!(
            (expected - 0.5).abs() < 0.0001,
            "Expected score for equal ratings should be 0.5"
        );
    }

    /// Test expected score formula with known values
    #[test]
    fn test_expected_score_known_values() {
        // 1200 vs 1000: expected ≈ 0.76
        let expected = EloCalculator::expected_score(1200.0, 1000.0);
        assert!(
            (expected - 0.7599).abs() < 0.001,
            "1200 vs 1000 should be ~0.76"
        );

        // 800 vs 1000: expected ≈ 0.24
        let expected = EloCalculator::expected_score(800.0, 1000.0);
        assert!(
            (expected - 0.2403).abs() < 0.001,
            "800 vs 1000 should be ~0.24"
        );

        // 1500 vs 1000: expected ≈ 0.91
        let expected = EloCalculator::expected_score(1500.0, 1000.0);
        assert!(
            (expected - 0.9092).abs() < 0.001,
            "1500 vs 1000 should be ~0.91"
        );

        // 1000 vs 1500: expected ≈ 0.09
        let expected = EloCalculator::expected_score(1000.0, 1500.0);
        assert!(
            (expected - 0.0908).abs() < 0.001,
            "1000 vs 1500 should be ~0.09"
        );
    }

    /// Test symmetry property: E(A, B) + E(B, A) = 1
    #[test]
    fn test_expected_score_symmetry() {
        for &(a, b) in &[
            (1000.0, 1000.0),
            (1200.0, 800.0),
            (1500.0, 1000.0),
            (2000.0, 500.0),
        ] {
            let e_ab = EloCalculator::expected_score(a, b);
            let e_ba = EloCalculator::expected_score(b, a);
            assert!(
                (e_ab + e_ba - 1.0).abs() < 0.0001,
                "Symmetry violated for {} vs {}",
                a,
                b
            );
        }
    }

    /// Test edge cases
    #[test]
    fn test_expected_score_edge_cases() {
        // Zero rating
        let expected = EloCalculator::expected_score(0.0, 1000.0);
        assert!(
            expected > 0.0 && expected < 0.1,
            "Zero vs 1000 should favor 1000"
        );

        // Very high ratings
        let expected = EloCalculator::expected_score(3000.0, 1000.0);
        assert!(
            (expected - 0.9999).abs() < 0.0001,
            "3000 vs 1000 should be nearly 1.0"
        );

        // Same rating large values
        let expected = EloCalculator::expected_score(50000.0, 50000.0);
        assert!(
            (expected - 0.5).abs() < 0.0001,
            "Equal high ratings should be 0.5"
        );
    }
}

#[cfg(test)]
mod rating_calculation_tests {
    use super::*;

    /// Test basic win/loss calculations with equal ratings
    #[test]
    fn test_calculate_new_ratings_equal_win() {
        let (change_a, change_b) = EloCalculator::calculate_new_ratings(1000.0, 1000.0, 1.0, 0.0);
        assert_eq!(
            change_a,
            K_FACTOR as i32 / 2,
            "Winner with equal rating should gain ~16 ELO"
        );
        assert_eq!(
            change_b,
            -(K_FACTOR as i32 / 2) as i32,
            "Loser with equal rating should lose ~16 ELO"
        );
    }

    /// Test loss with equal ratings
    #[test]
    fn test_calculate_new_ratings_equal_loss() {
        let (change_a, change_b) = EloCalculator::calculate_new_ratings(1000.0, 1000.0, 0.0, 1.0);
        assert_eq!(
            change_a,
            -(K_FACTOR as i32 / 2) as i32,
            "Loser with equal rating should lose ~16 ELO"
        );
        assert_eq!(
            change_b,
            K_FACTOR as i32 / 2,
            "Winner with equal rating should gain ~16 ELO"
        );
    }

    /// Test draw with equal ratings
    #[test]
    fn test_calculate_new_ratings_equal_draw() {
        let (change_a, change_b) = EloCalculator::calculate_new_ratings(1000.0, 1000.0, 0.5, 0.5);
        assert_eq!(
            change_a, 0,
            "Draw with equal rating should result in 0 change"
        );
        assert_eq!(
            change_b, 0,
            "Draw with equal rating should result in 0 change"
        );
    }

    /// Test expected score is used correctly
    #[test]
    fn test_calculate_new_ratings_expected_score_applied() {
        // Strong favorite (1500) vs weak (1000) - win should give less ELO
        let (favorite_win, _) = EloCalculator::calculate_new_ratings(1500.0, 1000.0, 1.0, 0.0);
        // Underdog (1000) vs strong (1500) - win should give more ELO
        let (underdog_win, _) = EloCalculator::calculate_new_ratings(1000.0, 1500.0, 1.0, 0.0);

        assert!(
            underdog_win > favorite_win,
            "Underdog win should give more ELO ({}) than favorite win ({})",
            underdog_win,
            favorite_win
        );
    }

    /// Test minimum ELO floor
    #[test]
    fn test_calculate_new_ratings_negative_edge() {
        let (win_change, loss_change) =
            EloCalculator::calculate_new_ratings(100.0, 1000.0, 1.0, 0.0);
        // Very low rated player winning against high rated
        assert!(win_change > 0, "Win should always give positive ELO");
        // Loss could be minimal since already very low
        assert!(loss_change < 0, "Loss should always reduce ELO");
    }
}

#[cfg(test)]
mod rank_determination_tests {
    use super::*;

    /// Test all rank boundaries
    #[test]
    fn test_rank_boundaries() {
        // Beginner: 0-999
        assert_eq!(EloCalculator::get_rank(0).rank, 1);
        assert_eq!(EloCalculator::get_rank(500).rank, 1);
        assert_eq!(EloCalculator::get_rank(999).rank, 1);

        // Novice: 1000-1199
        assert_eq!(EloCalculator::get_rank(1000).rank, 2);
        assert_eq!(EloCalculator::get_rank(1100).rank, 2);
        assert_eq!(EloCalculator::get_rank(1199).rank, 2);

        // Apprentice: 1200-1399
        assert_eq!(EloCalculator::get_rank(1200).rank, 3);
        assert_eq!(EloCalculator::get_rank(1300).rank, 3);
        assert_eq!(EloCalculator::get_rank(1399).rank, 3);

        // Journeyman: 1400-1599
        assert_eq!(EloCalculator::get_rank(1400).rank, 4);
        assert_eq!(EloCalculator::get_rank(1500).rank, 4);
        assert_eq!(EloCalculator::get_rank(1599).rank, 4);

        // Expert: 1600-1799
        assert_eq!(EloCalculator::get_rank(1600).rank, 5);
        assert_eq!(EloCalculator::get_rank(1700).rank, 5);
        assert_eq!(EloCalculator::get_rank(1799).rank, 5);

        // Master: 1800-1999
        assert_eq!(EloCalculator::get_rank(1800).rank, 6);
        assert_eq!(EloCalculator::get_rank(1900).rank, 6);
        assert_eq!(EloCalculator::get_rank(1999).rank, 6);

        // Grandmaster: 2000-2199
        assert_eq!(EloCalculator::get_rank(2000).rank, 7);
        assert_eq!(EloCalculator::get_rank(2100).rank, 7);
        assert_eq!(EloCalculator::get_rank(2199).rank, 7);

        // Champion: 2200-2399
        assert_eq!(EloCalculator::get_rank(2200).rank, 8);
        assert_eq!(EloCalculator::get_rank(2300).rank, 8);
        assert_eq!(EloCalculator::get_rank(2399).rank, 8);

        // Legend: 2400+
        assert_eq!(EloCalculator::get_rank(2400).rank, 9);
        assert_eq!(EloCalculator::get_rank(2500).rank, 9);
        assert_eq!(EloCalculator::get_rank(3000).rank, 9);
    }

    /// Test rank names
    #[test]
    fn test_rank_names() {
        assert_eq!(EloCalculator::get_rank(500).name, "Beginner");
        assert_eq!(EloCalculator::get_rank(1000).name, "Novice");
        assert_eq!(EloCalculator::get_rank(1200).name, "Apprentice");
        assert_eq!(EloCalculator::get_rank(1400).name, "Journeyman");
        assert_eq!(EloCalculator::get_rank(1600).name, "Expert");
        assert_eq!(EloCalculator::get_rank(1800).name, "Master");
        assert_eq!(EloCalculator::get_rank(2000).name, "Grandmaster");
        assert_eq!(EloCalculator::get_rank(2200).name, "Champion");
        assert_eq!(EloCalculator::get_rank(2400).name, "Legend");
    }

    /// Test rank info structure
    #[test]
    fn test_rank_info_structure() {
        let rank = EloCalculator::get_rank(1500);
        assert_eq!(rank.rank, 4);
        assert_eq!(rank.name, "Journeyman");
        assert_eq!(rank.min_elo, 1400);
        assert_eq!(rank.max_elo, 1599);
    }
}

#[cfg(test)]
mod ad_bonus_tests {
    use super::*;

    /// Test ad bonus calculation for winner
    #[test]
    fn test_ad_bonus_winner() {
        let (winner_change, loser_change) =
            EloCalculator::calculate_with_ad_bonus(1000.0, 1000.0, false, 2.0, 0.5);
        // Winner should get 2x the normal gain
        assert_eq!(
            winner_change, 32,
            "Winner with 2x bonus should get double ELO"
        );
        // Loser should get 0.5x the normal loss
        assert_eq!(
            loser_change, -8,
            "Loser with 0.5x penalty should lose half ELO"
        );
    }

    /// Test ad bonus for draw
    #[test]
    fn test_ad_bonus_draw() {
        let (winner_change, loser_change) =
            EloCalculator::calculate_with_ad_bonus(1000.0, 1000.0, true, 2.0, 0.5);
        // Draw should result in 0 change regardless of multipliers
        assert_eq!(winner_change, 0, "Draw should give 0 ELO change");
        assert_eq!(loser_change, 0, "Draw should give 0 ELO change");
    }

    /// Test different ad bonus multipliers
    #[test]
    fn test_ad_bonus_multipliers() {
        // 3x winner, 0x loser (no penalty)
        let (w, l) = EloCalculator::calculate_with_ad_bonus(1000.0, 1000.0, false, 3.0, 0.0);
        assert_eq!(w, 48); // 16 * 3
        assert_eq!(l, 0); // -16 * 0

        // 1x winner (no bonus), 1x loser (no penalty)
        let (w, l) = EloCalculator::calculate_with_ad_bonus(1000.0, 1000.0, false, 1.0, 1.0);
        assert_eq!(w, 16); // Normal win
        assert_eq!(l, -16); // Normal loss
    }
}

#[cfg(test)]
mod game_result_tests {
    use super::*;

    #[test]
    fn test_game_result_to_score_win() {
        let (a, b) = EloCalculator::game_result_to_score("win");
        assert_eq!(a, 1.0, "Winner's score should be 1.0");
        assert_eq!(b, 0.0, "Loser's score should be 0.0");
    }

    #[test]
    fn test_game_result_to_score_loss() {
        let (a, b) = EloCalculator::game_result_to_score("loss");
        assert_eq!(a, 0.0, "Player's score should be 0.0");
        assert_eq!(b, 1.0, "Opponent's score should be 1.0");
    }

    #[test]
    fn test_game_result_to_score_draw() {
        let (a, b) = EloCalculator::game_result_to_score("draw");
        assert_eq!(a, 0.5, "Player's score should be 0.5");
        assert_eq!(b, 0.5, "Opponent's score should be 0.5");
    }

    #[test]
    fn test_game_result_to_score_invalid() {
        let (a, b) = EloCalculator::game_result_to_score("invalid");
        assert_eq!(a, 0.0, "Invalid result should default to 0.0");
        assert_eq!(b, 0.0, "Invalid result should default to 0.0");
    }
}

#[cfg(test)]
mod k_factor_tests {
    use super::*;

    #[test]
    fn test_k_factor_is_correct() {
        // K=32 is standard for this game type
        assert_eq!(K_FACTOR, 32.0);
    }

    #[test]
    fn test_max_rating_change_per_game() {
        // Maximum change occurs when K=32 and score differs by 1.0
        // Expected score is then max or min, giving K/2 change
        let (win_change, _) = EloCalculator::calculate_new_ratings(0.0, 100000.0, 1.0, 0.0);
        assert_eq!(win_change, 16, "Max single-game gain should be K/2 = 16");
    }
}
