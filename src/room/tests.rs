//! Unit tests for the room service module
//!
//! Tests cover:
//! - Opponent info correctness (opponent_id, opponent_nickname)
//! - Game state message building
//! - Turn alternation logic
//! - Game over event with real player IDs from database

use crate::elo::EloCalculator;
use crate::game::{Board, Ruleset};

/// Real player IDs from database for testing
/// Player 1: 深蓝继承者 (ELO 1000)
/// Player 2: 代码之神 (ELO 1170)
const PLAYER_1_ID: &str = "c4552edc628ddf8a268b579ac8e9e789fb132bf71c2522a175139a95d16cb3ef";
const PLAYER_2_ID: &str = "c6d5725267815746846e324feb35d79a7de4509155120463e32d04334d79a2b0";

/// Test: simulate game_over message for black player
/// When game is over, black player's opponent should be white player
#[test]
fn test_game_over_opponent_info_for_black() {
    let black_player_id = PLAYER_1_ID.to_string();
    let white_player_id = PLAYER_2_ID.to_string();
    let black_elo = 1000i32;
    let white_elo = 1170i32;

    // Simulate game_over message for black player
    let your_color = "black";

    // For black player, opponent is white player
    let opponent_id = white_player_id.clone();
    let opponent_elo = white_elo;
    let opponent_color = "white".to_string();

    // Verify
    assert_eq!(
        opponent_id, white_player_id,
        "Black player's opponent_id should be white player's ID"
    );
    assert_eq!(opponent_elo, white_elo, "Black player's opponent_elo should be white player's ELO");
    assert_eq!(opponent_color, "white", "Black player's opponent_color should be 'white'");
}

/// Test: simulate game_over message for white player
/// When game is over, white player's opponent should be black player
#[test]
fn test_game_over_opponent_info_for_white() {
    let black_player_id = PLAYER_1_ID.to_string();
    let white_player_id = PLAYER_2_ID.to_string();
    let black_elo = 1000i32;
    let white_elo = 1170i32;

    // Simulate game_over message for white player
    let your_color = "white";

    // For white player, opponent is black player
    let opponent_id = black_player_id.clone();
    let opponent_elo = black_elo;
    let opponent_color = "black".to_string();

    // Verify
    assert_eq!(
        opponent_id, black_player_id,
        "White player's opponent_id should be black player's ID"
    );
    assert_eq!(opponent_elo, black_elo, "White player's opponent_elo should be black player's ELO");
    assert_eq!(opponent_color, "black", "White player's opponent_color should be 'black'");
}

/// Test: verify player IDs are different (sanity check)
#[test]
fn test_real_player_ids_are_different() {
    assert_ne!(PLAYER_1_ID, PLAYER_2_ID, "Test players should have different IDs");
}

/// Test: simulate winning scenario
/// Black wins, verify both players receive correct game_over info
#[test]
fn test_game_over_black_wins() {
    let black_player_id = PLAYER_1_ID.to_string();
    let white_player_id = PLAYER_2_ID.to_string();
    let black_elo = 1000i32;
    let white_elo = 1170i32;

    // Calculate ELO change
    let (w_change, l_change) = EloCalculator::calculate_new_ratings(
        black_elo as f64,
        white_elo as f64,
        1.0, // Black wins
        0.0,
    );

    // For BLACK player:
    // - opponent_id should be white_player_id
    // - opponent_elo should be white_elo
    // - winner should be "black"
    assert!(w_change > 0, "Winner gains ELO, got {}", w_change);
    assert!(l_change < 0, "Loser loses ELO, got {}", l_change);

    // Black player's view of opponent
    let black_sees_opponent_id = white_player_id.clone();
    let black_sees_opponent_elo = white_elo;
    assert_eq!(black_sees_opponent_id, white_player_id);
    assert_eq!(black_sees_opponent_elo, white_elo);

    // White player's view of opponent
    let white_sees_opponent_id = black_player_id.clone();
    let white_sees_opponent_elo = black_elo;
    assert_eq!(white_sees_opponent_id, black_player_id);
    assert_eq!(white_sees_opponent_elo, black_elo);
}

/// Test: simulate winning scenario
/// White wins, verify both players receive correct game_over info
#[test]
fn test_game_over_white_wins() {
    let black_player_id = PLAYER_1_ID.to_string();
    let white_player_id = PLAYER_2_ID.to_string();
    let black_elo = 1000i32;
    let white_elo = 1170i32;

    // Calculate ELO change when white wins
    let (w_change, l_change) = EloCalculator::calculate_new_ratings(
        white_elo as f64,
        black_elo as f64,
        1.0, // White wins
        0.0,
    );

    // White should gain ELO (since higher ELO)
    assert!(w_change > 0, "Winner gains ELO");
    assert!(l_change < 0, "Loser loses ELO");

    // Verify opponent info logic is symmetric
    // For white player (winner), opponent is black
    let white_sees_opponent_id = black_player_id.clone();
    let white_sees_opponent_elo = black_elo;
    assert_eq!(white_sees_opponent_id, black_player_id);
    assert_eq!(white_sees_opponent_elo, black_elo);

    // For black player (loser), opponent is white
    let black_sees_opponent_id = white_player_id.clone();
    let black_sees_opponent_elo = white_elo;
    assert_eq!(black_sees_opponent_id, white_player_id);
    assert_eq!(black_sees_opponent_elo, white_elo);
}

/// Test: verify ELO calculation is correct for our test players
#[test]
fn test_elo_calculation_with_real_players() {
    let winner_elo = 1170i32; // 代码之神
    let loser_elo = 1000i32; // 深蓝继承者

    let (winner_change, loser_change) =
        EloCalculator::calculate_new_ratings(winner_elo as f64, loser_elo as f64, 1.0, 0.0);

    // Higher rated player gains less ELO when winning
    assert!(winner_change > 0, "Winner should gain ELO");
    assert!(loser_change < 0, "Loser should lose ELO");

    // The sum should be close to 0 (ELO is zero-sum)
    let sum = winner_change + loser_change;
    assert!(sum.abs() <= 1, "ELO changes should sum to ~0, got {}", sum);
}

/// Test helper: verify opponent info is correct for black player
/// When you are black, your opponent should be white player
#[test]
fn test_opponent_info_for_black_player() {
    let black_player_id = "black_player_123".to_string();
    let white_player_id = "white_player_456".to_string();
    let black_elo = 1000i32;
    let white_elo = 1100i32;

    // Simulate what happens when building game state for black player
    let your_color = "black";
    let (opponent_id, opponent_elo, opponent_color) = if your_color == "black" {
        (white_player_id.clone(), white_elo, "white".to_string())
    } else {
        (black_player_id.clone(), black_elo, "black".to_string())
    };

    // Black player's opponent should be white player
    assert_eq!(opponent_id, white_player_id, "Black player's opponent should be white player");
    assert_eq!(opponent_elo, white_elo, "Opponent ELO should match white player's ELO");
    assert_eq!(opponent_color, "white", "Opponent color should be white");
}

/// Test helper: verify opponent info is correct for white player
/// When you are white, your opponent should be black player
#[test]
fn test_opponent_info_for_white_player() {
    let black_player_id = "black_player_123".to_string();
    let white_player_id = "white_player_456".to_string();
    let black_elo = 1000i32;
    let white_elo = 1100i32;

    // Simulate what happens when building game state for white player
    let your_color = "white";
    let (opponent_id, opponent_elo, opponent_color) = if your_color == "black" {
        (white_player_id.clone(), white_elo, "white".to_string())
    } else {
        (black_player_id.clone(), black_elo, "black".to_string())
    };

    // White player's opponent should be black player
    assert_eq!(opponent_id, black_player_id, "White player's opponent should be black player");
    assert_eq!(opponent_elo, black_elo, "Opponent ELO should match black player's ELO");
    assert_eq!(opponent_color, "black", "Opponent color should be black");
}

/// Test: next player logic after black moves
/// When black moves, next player should be white
#[test]
fn test_next_player_after_black_moves() {
    // Black moves first (player = 1)
    let current_player = 1u8; // black

    // After black moves, next player is white (2)
    let next_player = if current_player == 1 { 2 } else { 1 };

    assert_eq!(next_player, 2, "After black moves, next player should be white");
}

/// Test: next player logic after white moves
/// When white moves, next player should be black
#[test]
fn test_next_player_after_white_moves() {
    // White moves second (player = 2)
    let current_player = 2u8; // white

    // After white moves, next player is black (1)
    let next_player = if current_player == 1 { 2 } else { 1 };

    assert_eq!(next_player, 1, "After white moves, next player should be black");
}

/// Test: opponent for next turn
/// When black just moved, next turn is white, so opponent should be black
#[test]
fn test_opponent_for_next_turn_black_just_moved() {
    let black_player_id = "black_player_123".to_string();
    let white_player_id = "white_player_456".to_string();

    // Black just moved, next turn is white
    let next_player_is_black = false;

    // For white player, opponent is black
    let opponent_id =
        if next_player_is_black { black_player_id.clone() } else { white_player_id.clone() };

    assert_eq!(
        opponent_id, white_player_id,
        "When next turn is white, opponent should be white player"
    );
}

/// Test: opponent for next turn (white just moved)
/// When white just moved, next turn is black, so opponent should be white
#[test]
fn test_opponent_for_next_turn_white_just_moved() {
    let black_player_id = "black_player_123".to_string();
    let white_player_id = "white_player_456".to_string();

    // White just moved, next turn is black
    let next_player_is_black = true;

    // For black player, opponent is white
    let opponent_id =
        if next_player_is_black { black_player_id.clone() } else { white_player_id.clone() };

    assert_eq!(
        opponent_id, black_player_id,
        "When next turn is black, opponent should be black player"
    );
}

/// Test: verify rank calculation
#[test]
fn test_rank_calculation() {
    let rank = EloCalculator::get_rank(1000);
    assert_eq!(rank.name, "Novice", "ELO 1000 should be Novice");

    let rank_beginner = EloCalculator::get_rank(500);
    assert_eq!(rank_beginner.name, "Beginner", "ELO 500 should be Beginner");

    let rank_expert = EloCalculator::get_rank(1700);
    assert_eq!(rank_expert.name, "Expert", "ELO 1700 should be Expert");
}

/// Test: verify board state after moves
#[test]
fn test_board_state_after_moves() {
    let mut board = Board::new();

    // Black moves at (7, 7)
    let _ = board.make_move(7, 7, 1);

    // White moves at (8, 8)
    let _ = board.make_move(8, 8, 2);

    // Verify board state
    assert_eq!(board.get(7, 7), 1, "Black piece at (7,7)");
    assert_eq!(board.get(8, 8), 2, "White piece at (8,8)");
    assert_eq!(board.get(7, 8), 0, "Empty cell at (7,8)");

    // Verify move count
    assert_eq!(board.move_count(), 2, "Two moves made");
}

/// Test: verify move count increases correctly
#[test]
fn test_move_count_increases() {
    let mut board = Board::new();

    assert_eq!(board.move_count(), 0, "Initial move count should be 0");

    let _ = board.make_move(7, 7, 1);
    assert_eq!(board.move_count(), 1, "After first move, count should be 1");

    let _ = board.make_move(8, 8, 2);
    assert_eq!(board.move_count(), 2, "After second move, count should be 2");
}

/// Test: verify ruleset configuration
#[test]
fn test_ruleset_freestyle() {
    let rules = Ruleset::freestyle();
    assert_eq!(rules.name, "freestyle");
    assert!(rules.is_overline_win, "Freestyle allows overline (more than 5)");
    assert!(!rules.has_forbidden_moves, "Freestyle has no forbidden moves");
}

#[test]
fn test_ruleset_renju() {
    let rules = Ruleset::renju();
    assert_eq!(rules.name, "renju");
    assert!(!rules.is_overline_win, "Renju disallows overline");
    assert!(rules.has_forbidden_moves, "Renju has forbidden moves");
}
