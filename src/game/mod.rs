//! Game rules and board state management
//!
//! This module provides the core game logic for Gomoku including:
//! - Board representation and state management
//! - Move validation
//! - Win detection algorithms
//! - Game rules (freestyle and renju)

use serde::{Deserialize, Serialize};
use std::fmt;

/// Board size constant
pub const BOARD_SIZE: usize = 15;

/// Winning line length
pub const WINNING_LINE: usize = 5;

/// Game variant enumeration
///
/// Defines the ruleset used for a game of Gomoku.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum Variant {
    /// Standard Gomoku rules - any five in a row wins, overline counts
    #[serde(rename = "freestyle")]
    Freestyle,
    /// Renju rules - black has forbidden moves (overline, double-three, double-four)
    #[serde(rename = "renju")]
    Renju,
}

impl Default for Variant {
    fn default() -> Self {
        Variant::Freestyle
    }
}

impl Variant {
    /// Get string representation of variant
    pub fn as_str(&self) -> &str {
        match self {
            Variant::Freestyle => "freestyle",
            Variant::Renju => "renju",
        }
    }

    /// Create variant from string
    pub fn from_str(variant: &str) -> Self {
        match variant {
            "renju" => Variant::Renju,
            _ => Variant::Freestyle,
        }
    }
}

/// Game rules configuration
#[derive(Debug, Clone, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct Ruleset {
    /// Board size (default 15x15)
    pub board_size: u8,
    /// Game variant
    pub variant: Variant,
    /// Whether overline (more than 5) counts as win
    pub is_overline_win: bool,
    /// Whether there are forbidden moves
    pub has_forbidden_moves: bool,
    /// Ruleset name for display
    pub name: String,
}

impl Default for Ruleset {
    fn default() -> Self {
        Self {
            board_size: 15,
            variant: Variant::Freestyle,
            is_overline_win: true,
            has_forbidden_moves: false,
            name: "freestyle".to_string(),
        }
    }
}

impl Ruleset {
    /// Create freestyle ruleset
    pub fn freestyle() -> Self {
        Self {
            board_size: 15,
            variant: Variant::Freestyle,
            is_overline_win: true,
            has_forbidden_moves: false,
            name: "freestyle".to_string(),
        }
    }

    /// Create renju ruleset
    pub fn renju() -> Self {
        Self {
            board_size: 15,
            variant: Variant::Renju,
            is_overline_win: false,
            has_forbidden_moves: true,
            name: "renju".to_string(),
        }
    }

    /// Create ruleset from variant string
    pub fn from_variant(variant: &str) -> Self {
        match variant {
            "renju" => Self::renju(),
            _ => Self::freestyle(),
        }
    }

    /// Get string representation
    pub fn as_str(&self) -> &str {
        &self.name
    }
}

/// Board cell value
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum Cell {
    /// Empty cell
    Empty = 0,
    /// Cell occupied by black player
    Black = 1,
    /// Cell occupied by white player
    White = 2,
}

impl From<u8> for Cell {
    fn from(val: u8) -> Self {
        match val {
            1 => Cell::Black,
            2 => Cell::White,
            _ => Cell::Empty,
        }
    }
}

/// Gomoku game board
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Board {
    /// Board cells (row-major order)
    cells: Vec<u8>,
    /// Move history for undo/replay
    move_history: Vec<(u8, u8)>,
    /// Current player to move (1 = black, 2 = white)
    current_player: u8,
}

impl Default for Board {
    fn default() -> Self {
        Self::new()
    }
}

impl Board {
    /// Create new empty board
    pub fn new() -> Self {
        Self {
            cells: vec![0u8; BOARD_SIZE * BOARD_SIZE],
            move_history: Vec::new(),
            current_player: 1,
        }
    }

    /// Get board size
    pub fn size(&self) -> usize {
        BOARD_SIZE
    }

    /// Get cell value at position
    pub fn get(&self, x: u8, y: u8) -> u8 {
        if x < BOARD_SIZE as u8 && y < BOARD_SIZE as u8 {
            self.cells[(y as usize) * BOARD_SIZE + (x as usize)]
        } else {
            0
        }
    }

    /// Check if move is valid
    pub fn is_valid_move(&self, x: u8, y: u8) -> bool {
        if x >= BOARD_SIZE as u8 || y >= BOARD_SIZE as u8 {
            return false;
        }
        self.cells[(y as usize) * BOARD_SIZE + (x as usize)] == 0
    }

    /// Check if a move is forbidden for black in Renju
    /// Returns true if the move creates a forbidden pattern
    pub fn is_forbidden_move(&self, x: u8, y: u8) -> bool {
        // Only black moves can be forbidden in Renju
        // Create a temporary board with the move to check patterns
        let mut temp_cells = self.cells.clone();
        let idx = (y as usize) * BOARD_SIZE + (x as usize);
        temp_cells[idx] = 1; // Black

        // Check for overline (more than 5 in a row)
        if self.count_consecutive_stones(&temp_cells, x, y, 1) > 5 {
            return true;
        }

        // Check for double-three (two separate open threes)
        if self.count_open_threes(&temp_cells, x, y) >= 2 {
            return true;
        }

        // Check for double-four (two separate fours)
        if self.count_fours(&temp_cells, x, y) >= 2 {
            return true;
        }

        false
    }

    /// Count consecutive stones in all directions from position
    fn count_consecutive_stones(&self, cells: &[u8], x: u8, y: u8, player: u8) -> usize {
        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];
        let mut max_count = 0;

        for (dx, dy) in directions {
            let mut count = 1;
            let mut x_pos = x as i32 + dx;
            let mut y_pos = y as i32 + dy;

            // Positive direction
            while x_pos >= 0 && x_pos < BOARD_SIZE as i32 && y_pos >= 0 && y_pos < BOARD_SIZE as i32
            {
                if cells[(y_pos as usize) * BOARD_SIZE + (x_pos as usize)] == player {
                    count += 1;
                    x_pos += dx;
                    y_pos += dy;
                } else {
                    break;
                }
            }

            // Negative direction
            x_pos = x as i32 - dx;
            y_pos = y as i32 - dy;
            while x_pos >= 0 && x_pos < BOARD_SIZE as i32 && y_pos >= 0 && y_pos < BOARD_SIZE as i32
            {
                if cells[(y_pos as usize) * BOARD_SIZE + (x_pos as usize)] == player {
                    count += 1;
                    x_pos -= dx;
                    y_pos -= dy;
                } else {
                    break;
                }
            }

            max_count = max_count.max(count);
        }

        max_count
    }

    /// Count open threes (two-ended lines of exactly 3)
    fn count_open_threes(&self, cells: &[u8], x: u8, y: u8) -> usize {
        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];
        let mut count = 0;

        for (dx, dy) in directions {
            // Check positive direction for line of 3 with open ends
            let (x1, _y1, _x2, _y2) = self.check_open_line(cells, x, y, dx, dy, 3, 1);
            if x1 != u8::MAX {
                count += 1;
            }
        }

        count
    }

    /// Count fours (lines of exactly 4, open or closed)
    fn count_fours(&self, cells: &[u8], x: u8, y: u8) -> usize {
        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];
        let mut count = 0;

        for (dx, dy) in directions {
            let (x1, _y1, _x2, _y2) = self.check_open_line(cells, x, y, dx, dy, 4, 1);
            if x1 != u8::MAX {
                count += 1;
            }
        }

        count
    }

    /// Check for an open line of specified length
    /// Returns (start_x, start_y, end_x, end_y) if found, or (u8::MAX, 0, 0, 0) if not
    fn check_open_line(
        &self,
        cells: &[u8],
        x: u8,
        y: u8,
        dx: i32,
        dy: i32,
        target_len: usize,
        player: u8,
    ) -> (u8, u8, u8, u8) {
        let mut line = vec![(x, y)];

        // Check positive direction
        let mut x_pos = x as i32 + dx;
        let mut y_pos = y as i32 + dy;
        while x_pos >= 0 && x_pos < BOARD_SIZE as i32 && y_pos >= 0 && y_pos < BOARD_SIZE as i32 {
            let idx = (y_pos as usize) * BOARD_SIZE + (x_pos as usize);
            if cells[idx] == player {
                line.push((x_pos as u8, y_pos as u8));
                x_pos += dx;
                y_pos += dy;
            } else {
                break;
            }
        }

        // Check negative direction
        x_pos = x as i32 - dx;
        y_pos = y as i32 - dy;
        while x_pos >= 0 && x_pos < BOARD_SIZE as i32 && y_pos >= 0 && y_pos < BOARD_SIZE as i32 {
            let idx = (y_pos as usize) * BOARD_SIZE + (x_pos as usize);
            if cells[idx] == player {
                line.insert(0, (x_pos as u8, y_pos as u8));
                x_pos -= dx;
                y_pos -= dy;
            } else {
                break;
            }
        }

        // Check if we have exactly the target length
        if line.len() == target_len {
            // Verify both ends are open (empty)
            let (first_x, first_y) = line[0];
            let (last_x, last_y) = line[line.len() - 1];

            let before_x = first_x as i32 - dx;
            let before_y = first_y as i32 - dy;
            let after_x = last_x as i32 + dx;
            let after_y = last_y as i32 + dy;

            let before_empty = before_x < 0
                || before_x >= BOARD_SIZE as i32
                || before_y < 0
                || before_y >= BOARD_SIZE as i32
                || cells[(before_y as usize) * BOARD_SIZE + (before_x as usize)] == 0;

            let after_empty = after_x < 0
                || after_x >= BOARD_SIZE as i32
                || after_y < 0
                || after_y >= BOARD_SIZE as i32
                || cells[(after_y as usize) * BOARD_SIZE + (after_x as usize)] == 0;

            if before_empty && after_empty {
                return (first_x, first_y, last_x, last_y);
            }
        }

        (u8::MAX, 0, 0, 0)
    }

    /// Make a move
    /// Returns Err if move is invalid
    pub fn make_move(&mut self, x: u8, y: u8, player: u8) -> Result<(), InvalidMoveError> {
        // Check bounds first
        if x >= BOARD_SIZE as u8 || y >= BOARD_SIZE as u8 {
            return Err(InvalidMoveError::InvalidPosition);
        }

        // Check if cell is occupied
        let idx = (y as usize) * BOARD_SIZE + (x as usize);
        if self.cells[idx] != 0 {
            return Err(InvalidMoveError::CellOccupied);
        }

        self.cells[idx] = player;
        self.move_history.push((x, y));
        self.current_player = if player == 1 { 2 } else { 1 };

        Ok(())
    }

    /// Check for winner
    /// Returns Some(player_id) if winner found, None otherwise
    pub fn check_winner(&self) -> Option<u8> {
        if self.move_history.is_empty() {
            return None;
        }

        let (last_x, last_y) = self.move_history[self.move_history.len() - 1];
        let player = self.get(last_x, last_y);

        if player == 0 {
            return None;
        }

        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];

        for (dx, dy) in directions {
            let mut count = 1;

            // Check positive direction
            let mut x = last_x as i32 + dx;
            let mut y = last_y as i32 + dy;
            while x >= 0 && x < BOARD_SIZE as i32 && y >= 0 && y < BOARD_SIZE as i32 {
                if self.get(x as u8, y as u8) == player {
                    count += 1;
                    x += dx as i32;
                    y += dy as i32;
                } else {
                    break;
                }
            }

            // Check negative direction
            x = last_x as i32 - dx;
            y = last_y as i32 - dy;
            while x >= 0 && x < BOARD_SIZE as i32 && y >= 0 && y < BOARD_SIZE as i32 {
                if self.get(x as u8, y as u8) == player {
                    count += 1;
                    x -= dx as i32;
                    y -= dy as i32;
                } else {
                    break;
                }
            }

            if count >= WINNING_LINE {
                return Some(player);
            }
        }

        None
    }

    /// Check if board is full
    pub fn is_full(&self) -> bool {
        self.move_history.len() >= BOARD_SIZE * BOARD_SIZE
    }

    /// Get current player
    pub fn current_player(&self) -> u8 {
        self.current_player
    }

    /// Get move count
    pub fn move_count(&self) -> usize {
        self.move_history.len()
    }

    /// Get move history
    pub fn history(&self) -> &[(u8, u8)] {
        &self.move_history
    }

    /// Get raw cells for serialization
    pub fn cells(&self) -> &[u8] {
        &self.cells
    }
}

/// Error returned when a move cannot be made
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum InvalidMoveError {
    /// Move is outside the board bounds
    InvalidPosition,
    /// The cell is already occupied by another stone
    CellOccupied,
    /// Move is forbidden by the ruleset (Renju black moves)
    ForbiddenMove,
}

impl fmt::Display for InvalidMoveError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            InvalidMoveError::InvalidPosition => write!(f, "Invalid board position"),
            InvalidMoveError::CellOccupied => write!(f, "Cell is already occupied"),
            InvalidMoveError::ForbiddenMove => write!(f, "Forbidden move in Renju"),
        }
    }
}

impl std::error::Error for InvalidMoveError {}

/// Winning line information
#[derive(Debug, Clone)]
pub struct WinningLine {
    /// Start position
    pub start: (u8, u8),
    /// End position
    pub end: (u8, u8),
    /// Winning player
    pub player: u8,
}

impl Board {
    /// Get the winning line if game is over
    pub fn get_winning_line(&self) -> Option<WinningLine> {
        if self.move_history.is_empty() {
            return None;
        }

        let (last_x, last_y) = self.move_history[self.move_history.len() - 1];
        let player = self.get(last_x, last_y);

        if player == 0 {
            return None;
        }

        Self::find_winning_line_from_board(&self.cells, last_x, last_y, player)
    }

    /// Find winning line from board cells (Vec<u8>) given last move position
    pub fn find_winning_line_from_board(
        cells: &Vec<u8>,
        last_x: u8,
        last_y: u8,
        player: u8,
    ) -> Option<WinningLine> {
        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];

        for (dx, dy) in directions {
            let mut line = vec![(last_x, last_y)];
            let mut x = last_x as i32;
            let mut y = last_y as i32;

            // Positive direction
            x += dx;
            y += dy;
            while x >= 0 && x < BOARD_SIZE as i32 && y >= 0 && y < BOARD_SIZE as i32 {
                let idx = (y as usize) * BOARD_SIZE + (x as usize);
                if cells[idx] == player {
                    line.push((x as u8, y as u8));
                    x += dx;
                    y += dy;
                } else {
                    break;
                }
            }

            // Negative direction
            x = last_x as i32 - dx;
            y = last_y as i32 - dy;
            while x >= 0 && x < BOARD_SIZE as i32 && y >= 0 && y < BOARD_SIZE as i32 {
                let idx = (y as usize) * BOARD_SIZE + (x as usize);
                if cells[idx] == player {
                    line.insert(0, (x as u8, y as u8));
                    x -= dx;
                    y -= dy;
                } else {
                    break;
                }
            }

            if line.len() >= WINNING_LINE {
                return Some(WinningLine { start: line[0], end: line[line.len() - 1], player });
            }
        }

        None
    }
}

/// Game state
#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct GameState {
    /// Board state
    board: Board,
    /// Game rules
    rules: Ruleset,
    /// Whether game is over
    is_game_over: bool,
    /// Winner if game is over
    winner: Option<u8>,
}

impl Default for GameState {
    fn default() -> Self {
        Self::new()
    }
}

impl GameState {
    /// Create new game state
    pub fn new() -> Self {
        Self {
            board: Board::new(),
            rules: Ruleset::default(),
            is_game_over: false,
            winner: None,
        }
    }

    /// Create with specific ruleset
    pub fn with_rules(rules: Ruleset) -> Self {
        Self { board: Board::new(), rules, is_game_over: false, winner: None }
    }

    /// Make a move
    pub fn make_move(&mut self, x: u8, y: u8, player: u8) -> Result<bool, InvalidMoveError> {
        if self.is_game_over {
            return Err(InvalidMoveError::InvalidPosition);
        }

        // Check for forbidden moves in Renju when black moves
        if self.rules.has_forbidden_moves && player == 1 {
            if self.board.is_forbidden_move(x, y) {
                return Err(InvalidMoveError::ForbiddenMove);
            }
        }

        self.board.make_move(x, y, player)?;

        if let Some(winner) = self.board.check_winner() {
            self.is_game_over = true;
            self.winner = Some(winner);
            return Ok(true);
        }

        if self.board.is_full() {
            self.is_game_over = true;
            self.winner = None; // Draw
            return Ok(true);
        }

        Ok(false)
    }

    /// Get board reference
    pub fn board(&self) -> &Board {
        &self.board
    }

    /// Get rules reference
    pub fn rules(&self) -> &Ruleset {
        &self.rules
    }

    /// Check if game is over
    pub fn is_game_over(&self) -> bool {
        self.is_game_over
    }

    /// Get winner
    pub fn winner(&self) -> Option<u8> {
        self.winner
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_new_board() {
        let board = Board::new();
        assert_eq!(board.size(), BOARD_SIZE);
        assert_eq!(board.move_count(), 0);
        assert_eq!(board.current_player(), 1);
    }

    #[test]
    fn test_make_move() {
        let mut board = Board::new();
        assert!(board.make_move(7, 7, 1).is_ok());
        assert_eq!(board.get(7, 7), 1);
        assert_eq!(board.current_player(), 2);
    }

    #[test]
    fn test_invalid_move() {
        let mut board = Board::new();
        let _ = board.make_move(7, 7, 1);
        assert_eq!(board.make_move(7, 7, 2), Err(InvalidMoveError::CellOccupied));
        assert_eq!(board.make_move(15, 15, 1), Err(InvalidMoveError::InvalidPosition));
    }

    #[test]
    fn test_horizontal_win() {
        let mut board = Board::new();
        for i in 3..=7 {
            let _ = board.make_move(i, 7, 1);
        }
        assert_eq!(board.check_winner(), Some(1));
    }

    #[test]
    fn test_vertical_win() {
        let mut board = Board::new();
        for i in 3..=7 {
            let _ = board.make_move(7, i, 1);
        }
        assert_eq!(board.check_winner(), Some(1));
    }

    #[test]
    fn test_diagonal_win() {
        let mut board = Board::new();
        for i in 0..5 {
            let _ = board.make_move(7 + i, 7 + i, 1);
        }
        assert_eq!(board.check_winner(), Some(1));
    }

    #[test]
    fn test_anti_diagonal_win() {
        let mut board = Board::new();
        for i in 0..5 {
            let _ = board.make_move(11 - i, 7 + i, 1);
        }
        assert_eq!(board.check_winner(), Some(1));
    }

    #[test]
    fn test_no_win() {
        let mut board = Board::new();
        for i in 0..4 {
            let _ = board.make_move(7 + i, 7, 1);
        }
        assert_eq!(board.check_winner(), None);
    }

    #[test]
    fn test_freestyle_ruleset() {
        let rules = Ruleset::freestyle();
        assert_eq!(rules.variant, Variant::Freestyle);
        assert!(rules.is_overline_win);
        assert!(!rules.has_forbidden_moves);
    }

    #[test]
    fn test_renju_ruleset() {
        let rules = Ruleset::renju();
        assert_eq!(rules.variant, Variant::Renju);
        assert!(!rules.is_overline_win);
        assert!(rules.has_forbidden_moves);
    }

    #[test]
    fn test_game_state() {
        let mut state = GameState::new();
        assert!(!state.is_game_over());

        for i in 3..=7 {
            let _ = state.make_move(i, 7, 1);
        }

        assert!(state.is_game_over());
        assert_eq!(state.winner(), Some(1));
    }
}
