mod board;
mod ffi;

pub use board::{Board, Player, Rule};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Move {
    pub row: u8,
    pub col: u8,
}

impl Move {
    pub fn new(row: u8, col: u8) -> Self {
        Self { row, col }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum GameResult {
    Winner(Player),
    Draw,
    Continue,
}

use std::os::raw::c_int;

const BOARD_SIZE: usize = 15;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Cell {
    Empty,
    Occupied(Player),
}

impl Default for Cell {
    fn default() -> Self {
        Cell::Empty
    }
}

#[derive(Debug, Clone)]
pub struct AI {
    board: [[Cell; BOARD_SIZE]; BOARD_SIZE],
    last_move: Option<(usize, usize)>,
}

impl AI {
    pub fn new() -> Self {
        Self {
            board: [[Cell::Empty; BOARD_SIZE]; BOARD_SIZE],
            last_move: None,
        }
    }

    pub fn reset(&mut self) {
        self.board = [[Cell::Empty; BOARD_SIZE]; BOARD_SIZE];
        self.last_move = None;
    }

    pub fn make_move(&mut self, row: usize, col: usize, player: Player) -> bool {
        if row >= BOARD_SIZE || col >= BOARD_SIZE {
            return false;
        }
        if self.board[row][col] != Cell::Empty {
            return false;
        }
        self.board[row][col] = Cell::Occupied(player);
        self.last_move = Some((row, col));
        true
    }

    pub fn is_empty(&self, row: usize, col: usize) -> bool {
        if row >= BOARD_SIZE || col >= BOARD_SIZE {
            false
        } else {
            self.board[row][col] == Cell::Empty
        }
    }

    pub fn best_move(&mut self, player: Player) -> (usize, usize) {
        let ai_player = player;
        let human_player = match player {
            Player::Black => Player::White,
            Player::White => Player::Black,
            Player::None => return (7, 7),
        };

        let mut best_score = i32::MIN;
        let mut best_moves: Vec<(usize, usize)> = Vec::new();

        for row in 0..BOARD_SIZE {
            for col in 0..BOARD_SIZE {
                if self.board[row][col] == Cell::Empty {
                    let attack_score = self.evaluate_position(row, col, ai_player);
                    let defend_score = self.evaluate_position(row, col, human_player);
                    let score = attack_score * 2 + defend_score;

                    if score > best_score {
                        best_score = score;
                        best_moves.clear();
                        best_moves.push((row, col));
                    } else if score == best_score {
                        best_moves.push((row, col));
                    }
                }
            }
        }

        if best_moves.is_empty() {
            return (7, 7);
        }

        use rand::Rng;
        let mut rng = rand::thread_rng();
        best_moves[rng.gen_range(0..best_moves.len())]
    }

    fn evaluate_position(&self, row: usize, col: usize, player: Player) -> i32 {
        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];
        let mut total_score = 0;

        for (dr, dc) in directions {
            let line_score = self.evaluate_line(row, col, dr, dc, player);
            total_score += line_score;
        }

        total_score
    }

    fn evaluate_line(&self, row: usize, col: usize, dr: i32, dc: i32, player: Player) -> i32 {
        let mut count = 1;
        let mut open_ends = 0;

        let mut r = row as i32 + dr;
        let mut c = col as i32 + dc;
        while r >= 0 && r < BOARD_SIZE as i32 && c >= 0 && c < BOARD_SIZE as i32 {
            match self.board[r as usize][c as usize] {
                Cell::Occupied(p) if p == player => count += 1,
                Cell::Empty => {
                    open_ends += 1;
                    break;
                }
                _ => break,
            }
            r += dr;
            c += dc;
        }

        r = row as i32 - dr;
        c = col as i32 - dc;
        while r >= 0 && r < BOARD_SIZE as i32 && c >= 0 && c < BOARD_SIZE as i32 {
            match self.board[r as usize][c as usize] {
                Cell::Occupied(p) if p == player => count += 1,
                Cell::Empty => {
                    open_ends += 1;
                    break;
                }
                _ => break,
            }
            r -= dr;
            c -= dc;
        }

        match (count, open_ends) {
            (5, _) => 100000,
            (4, 2) => 10000,
            (4, 1) => 1000,
            (3, 2) => 1000,
            (3, 1) => 100,
            (2, 2) => 100,
            (2, 1) => 10,
            _ => count,
        }
    }
}

impl Default for AI {
    fn default() -> Self {
        Self::new()
    }
}

#[no_mangle]
pub extern "C" fn gomoku_ai_version() -> *const std::os::raw::c_char {
    "v2.0.0-simple\0".as_ptr() as *const c_int as *const std::os::raw::c_char
}
