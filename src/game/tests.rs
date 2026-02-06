//! Unit tests for the game module
//!
//! Tests cover game board state, move validation,
//! and win detection algorithms.

use crate::game::{Board, GameState, Ruleset, WinningLine};

/// Constants for test consistency
const BOARD_SIZE: usize = 15;
const WINNING_LINE: usize = 5;

#[cfg(test)]
mod board_initialization_tests {
    use super::*;

    #[test]
    fn test_new_board_is_empty() {
        let board = Board::new();
        for cell in board.cells.iter() {
            assert_eq!(*cell, 0, "All cells should be empty (0) initially");
        }
    }

    #[test]
    fn test_new_board_correct_size() {
        let board = Board::new();
        assert_eq!(
            board.cells.len(),
            BOARD_SIZE * BOARD_SIZE,
            "Board should have {} cells",
            BOARD_SIZE * BOARD_SIZE
        );
    }

    #[test]
    fn test_move_history_starts_empty() {
        let board = Board::new();
        assert!(board.move_history.is_empty(), "Move history should start empty");
    }
}

#[cfg(test)]
mod move_validation_tests {
    use super::*;

    #[test]
    fn test_valid_move() {
        let mut board = Board::new();
        let result = board.make_move(7, 7, 1); // Center move for black
        assert!(result.is_ok(), "Valid move should succeed");
        assert_eq!(board.cells[7 * BOARD_SIZE + 7], 1, "Cell should contain black piece");
    }

    #[test]
    fn test_invalid_move_out_of_bounds() {
        let board = Board::new();
        // Test all out of bounds positions
        assert!(board.is_valid_move(15, 0), "Should handle x=15 edge case");
        assert!(board.is_valid_move(0, 15), "Should handle y=15 edge case");
        assert!(board.is_valid_move(255, 255), "Should handle max u8 values");
    }

    #[test]
    fn test_invalid_move_occupied_cell() {
        let mut board = Board::new();
        let _ = board.make_move(5, 5, 1);
        let result = board.make_move(5, 5, 2);
        assert!(result.is_err(), "Cannot move to occupied cell");
    }

    #[test]
    fn test_move_sequence() {
        let mut board = Board::new();
        let moves = [
            (7, 7, 1), // Black
            (8, 8, 2), // White
            (6, 6, 1), // Black
            (9, 9, 2), // White
            (5, 5, 1), // Black
        ];

        for (x, y, player) in moves {
            let result = board.make_move(x, y, player);
            assert!(result.is_ok(), "Move ({}, {}) for player {} should succeed", x, y, player);
        }

        assert_eq!(board.move_history.len(), 5, "All 5 moves should be recorded");
    }

    #[test]
    fn test_get_cell() {
        let mut board = Board::new();
        assert_eq!(board.get_cell(0, 0), 0, "Initial cell should be empty");
        let _ = board.make_move(0, 0, 1);
        assert_eq!(board.get_cell(0, 0), 1, "Cell should contain black piece");
    }

    #[test]
    fn test_get_cell_out_of_bounds() {
        let board = Board::new();
        assert_eq!(board.get_cell(15, 0), 0, "Out of bounds returns 0");
        assert_eq!(board.get_cell(0, 15), 0, "Out of bounds returns 0");
    }
}

#[cfg(test)]
mod win_detection_tests {
    use super::*;

    /// Test horizontal win detection
    #[test]
    fn test_horizontal_win() {
        let mut board = Board::new();
        // Place 5 black pieces horizontally: (3,7) to (7,7)
        for i in 3..=7 {
            let _ = board.make_move(i, 7, 1);
        }
        assert!(board.check_winner().is_some(), "Horizontal 5-in-a-row should win");
    }

    /// Test vertical win detection
    #[test]
    fn test_vertical_win() {
        let mut board = Board::new();
        // Place 5 black pieces vertically: (7,3) to (7,7)
        for i in 3..=7 {
            let _ = board.make_move(7, i, 1);
        }
        assert!(board.check_winner().is_some(), "Vertical 5-in-a-row should win");
    }

    /// Test diagonal win detection (top-left to bottom-right)
    #[test]
    fn test_diagonal_win_tr() {
        let mut board = Board::new();
        // Place 5 black pieces on diagonal: (3,3) to (7,7)
        for i in 3..=7 {
            let _ = board.make_move(i, i, 1);
        }
        assert!(board.check_winner().is_some(), "Diagonal 5-in-a-row should win");
    }

    /// Test diagonal win detection (top-right to bottom-left)
    #[test]
    fn test_diagonal_win_tl() {
        let mut board = Board::new();
        // Place 5 black pieces on anti-diagonal: (3,7) to (7,3)
        for i in 0..5 {
            let _ = board.make_move(7 - i, 3 + i, 1);
        }
        assert!(board.check_winner().is_some(), "Anti-diagonal 5-in-a-row should win");
    }

    /// Test no win when less than 5
    #[test]
    fn test_no_win_four() {
        let mut board = Board::new();
        for i in 3..=6 {
            let _ = board.make_move(i, 7, 1);
        }
        assert!(board.check_winner().is_none(), "Only 4 in a row should not win");
    }

    /// Test no win with mixed colors
    #[test]
    fn test_no_win_mixed_colors() {
        let mut board = Board::new();
        // Black, White, Black, White, Black
        let _ = board.make_move(3, 7, 1);
        let _ = board.make_move(4, 7, 2);
        let _ = board.make_move(5, 7, 1);
        let _ = board.make_move(6, 7, 2);
        let _ = board.make_move(7, 7, 1);
        assert!(board.check_winner().is_none(), "Mixed colors should not win");
    }

    /// Test blocked win (opponent blocks)
    #[test]
    fn test_blocked_win() {
        let mut board = Board::new();
        // Black at 3,4 - then White at 5 - then Black at 6,7,8
        let _ = board.make_move(3, 7, 1);
        let _ = board.make_move(5, 7, 2); // Block
        let _ = board.make_move(6, 7, 1);
        let _ = board.make_move(7, 7, 1);
        let _ = board.make_move(8, 7, 1);
        assert!(board.check_winner().is_none(), "Blocked line should not win");
    }

    /// Test multiple possible wins
    #[test]
    fn test_multiple_win_directions() {
        let mut board = Board::new();
        // Create a position where both horizontal and vertical are 5
        // Center at (7,7)
        let moves = [
            (6, 7, 1), // Horizontal
            (8, 7, 1),
            (7, 6, 1), // Vertical
            (7, 8, 1),
        ];
        for (x, y, player) in moves {
            let _ = board.make_move(x, y, player);
        }
        // Place the winning piece
        let _ = board.make_move(7, 7, 1);
        assert!(board.check_winner().is_some(), "Should detect win");
    }
}

#[cfg(test)]
mod board_state_tests {
    use super::*;

    #[test]
    fn test_is_full() {
        let mut board = Board::new();
        assert!(!board.is_full(), "New board should not be full");

        // Fill entire board
        for y in 0..BOARD_SIZE {
            for x in 0..BOARD_SIZE {
                let player = if (x + y) % 2 == 0 { 1 } else { 2 };
                let _ = board.make_move(x, y, player);
            }
        }
        assert!(board.is_full(), "Full board should be detected");
    }

    #[test]
    fn test_get_winning_line() {
        let mut board = Board::new();
        // Horizontal win
        for i in 3..=7 {
            let _ = board.make_move(i, 7, 1);
        }
        let winner = board.check_winner();
        assert!(winner.is_some());

        // Get the winning line
        let line = board.get_winning_line();
        assert!(line.is_some());
        let (start, end) = line.unwrap();
        assert_eq!(start.0, 3, "Start x should be 3");
        assert_eq!(end.0, 7, "End x should be 7");
        assert_eq!(start.1, 7, "Start y should be 7");
        assert_eq!(end.1, 7, "End y should be 7");
    }

    #[test]
    fn test_clone() {
        let mut board = Board::new();
        let _ = board.make_move(5, 5, 1);
        let cloned = board.clone();

        assert_eq!(board.cells, cloned.cells);
        assert_eq!(board.move_history.len(), cloned.move_history.len());

        // Verify independence
        let _ = cloned.make_move(6, 6, 2);
        assert_ne!(board.get_cell(6, 6), cloned.get_cell(6, 6));
    }
}

#[cfg(test)]
mod ruleset_tests {
    use super::*;

    #[test]
    fn test_freestyle_ruleset() {
        let rules = Ruleset::freestyle();
        assert!(!rules.is_overline_win, "Freestyle allows overline");
        assert!(!rules.has_forbidden_moves, "Freestyle has no forbidden moves");
    }

    #[test]
    fn test_renju_ruleset() {
        let rules = Ruleset::renju();
        assert!(rules.is_overline_win, "Renju disallows overline");
        assert!(rules.has_forbidden_moves, "Renju has forbidden moves");
    }

    #[test]
    fn test_ruleset_default() {
        let rules = Ruleset::default();
        assert_eq!(rules.name, "freestyle", "Default ruleset should be freestyle");
    }
}

#[cfg(test)]
mod renju_forbidden_tests {
    use super::*;

    #[test]
    fn test_renju_no_forbidden_in_freestyle() {
        let board = Board::new();
        assert!(!board.has_forbidden_moves, "Board without ruleset has no forbidden moves");
    }

    #[test]
    fn test_freestyle_allows_double_four() {
        let mut game = GameState::with_rules(Ruleset::freestyle());

        let _ = game.make_move(5, 5, 1);
        let _ = game.make_move(5, 7, 2);
        let _ = game.make_move(7, 5, 1);
        let _ = game.make_move(7, 7, 2);
        let _ = game.make_move(4, 6, 1);
        let _ = game.make_move(4, 8, 2);

        assert!(game.make_move(6, 6, 1).is_ok(), "Freestyle allows double four");
    }

    #[test]
    fn test_renju_forbids_double_four() {
        let mut game = GameState::with_rules(Ruleset::renju());

        let _ = game.make_move(5, 5, 1);
        let _ = game.make_move(5, 7, 2);
        let _ = game.make_move(7, 5, 1);
        let _ = game.make_move(7, 7, 2);
        let _ = game.make_move(4, 6, 1);
        let _ = game.make_move(4, 8, 2);

        assert_eq!(
            game.make_move(6, 6, 1),
            Err(InvalidMoveError::ForbiddenMove),
            "Renju forbids double four"
        );
    }

    #[test]
    fn test_freestyle_allows_open_three() {
        let mut game = GameState::with_rules(Ruleset::freestyle());

        let _ = game.make_move(6, 6, 1);
        let _ = game.make_move(0, 0, 2);
        let _ = game.make_move(6, 7, 1);
        let _ = game.make_move(0, 1, 2);
        let _ = game.make_move(6, 5, 1);

        assert!(game.make_move(6, 8, 1).is_ok(), "Freestyle allows open three");
    }

    #[test]
    fn test_renju_forbids_double_three() {
        let mut game = GameState::with_rules(Ruleset::renju());

        let _ = game.make_move(7, 5, 1);
        let _ = game.make_move(0, 0, 2);
        let _ = game.make_move(7, 6, 1);
        let _ = game.make_move(0, 1, 2);
        let _ = game.make_move(7, 4, 1);

        assert_eq!(
            game.make_move(7, 7, 1),
            Err(InvalidMoveError::ForbiddenMove),
            "Renju forbids double three"
        );
    }

    #[test]
    fn test_renju_allows_single_open_three() {
        let mut game = GameState::with_rules(Ruleset::renju());

        let _ = game.make_move(7, 5, 1);
        let _ = game.make_move(0, 0, 2);
        let _ = game.make_move(7, 6, 1);
        let _ = game.make_move(0, 1, 2);
        let _ = game.make_move(7, 4, 1);

        assert!((game.make_move(7, 7, 1)).is_ok(), "Renju allows single open three");
    }
}

#[cfg(test)]
mod game_state_tests {
    use super::*;

    #[test]
    fn test_new_game_state() {
        let state = GameState::new();
        assert!(!state.is_game_over, "New game should not be over");
        assert_eq!(state.winner, None, "New game should have no winner");
        assert_eq!(state.current_player, 1, "Black moves first");
        assert_eq!(state.move_count, 0, "No moves yet");
    }

    #[test]
    fn test_game_state_copy() {
        let mut state = GameState::new();
        state.record_move(7, 7, 1);
        let copied = state.copy();

        assert_eq!(state.board.cells, copied.board.cells);
        assert_eq!(state.move_count, copied.move_count);
    }
}
