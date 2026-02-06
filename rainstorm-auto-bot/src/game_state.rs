use gomoku_ai::Player;
use serde_json::Value;
use thiserror::Error;

const BOARD_SIZE: usize = 15;
const BOARD_CELLS: usize = BOARD_SIZE * BOARD_SIZE;

#[derive(Debug, Error, Clone, PartialEq)]
pub enum GameStateError {
    #[error("Invalid board coordinates: row={row}, col={col}")]
    InvalidCoordinates { row: u8, col: u8 },
    #[error("Position already occupied: ({row}, {col})")]
    PositionOccupied { row: u8, col: u8 },
}

#[derive(Debug, Clone)]
pub struct GameState {
    match_id: Option<String>,
    moves: Vec<(u8, u8, Player)>,
    next_player: String,
    game_over: bool,
}

impl GameState {
    pub fn new() -> Self {
        Self {
            match_id: None,
            moves: Vec::with_capacity(BOARD_CELLS),
            next_player: "black".to_string(),
            game_over: false,
        }
    }

    pub fn reset(&mut self) {
        self.moves.clear();
        self.next_player = "black".to_string();
        self.game_over = false;
        self.match_id = None;
    }

    pub fn set_match_id(&mut self, match_id: String) {
        self.match_id = Some(match_id);
    }

    pub fn match_id(&self) -> Option<&str> {
        self.match_id.as_deref()
    }

    pub fn add_move(&mut self, row: u8, col: u8, player: Player) -> Result<(), GameStateError> {
        if row >= BOARD_SIZE as u8 || col >= BOARD_SIZE as u8 {
            return Err(GameStateError::InvalidCoordinates { row, col });
        }

        if self.is_position_occupied(row, col) {
            return Err(GameStateError::PositionOccupied { row, col });
        }

        self.moves.push((row, col, player));
        Ok(())
    }

    fn is_position_occupied(&self, row: u8, col: u8) -> bool {
        self.moves.iter().any(|(r, c, _)| *r == row && *c == col)
    }

    pub fn set_next_player(&mut self, player: String) {
        self.next_player = player;
    }

    pub fn next_player(&self) -> &str {
        &self.next_player
    }

    pub fn is_game_over(&self) -> bool {
        self.game_over
    }

    pub fn set_game_over(&mut self) {
        self.game_over = true;
    }

    pub fn board(&self) -> Vec<Option<(u8, u8)>> {
        let mut board = vec![None; BOARD_CELLS];
        for (row, col, _) in &self.moves {
            let idx = (*row as usize) * BOARD_SIZE + (*col as usize);
            if idx < BOARD_CELLS {
                board[idx] = Some((*row, *col));
            }
        }
        board
    }

    pub fn move_count(&self) -> usize {
        self.moves.len()
    }

    pub fn sync_from_server_board(&mut self, board: &[Value]) {
        self.moves.clear();

        for (idx, cell) in board.iter().enumerate().take(BOARD_CELLS) {
            if let Some(value) = cell.as_u64() {
                if value > 0 {
                    let row = (idx / BOARD_SIZE) as u8;
                    let col = (idx % BOARD_SIZE) as u8;
                    let player = if value == 1 { Player::Black } else { Player::White };
                    self.moves.push((row, col, player));
                }
            }
        }
    }
}

impl Default for GameState {
    fn default() -> Self {
        Self::new()
    }
}
