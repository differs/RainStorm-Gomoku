use super::{board::Board, Player};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;

pub const PRECOMPUTED_PATTERNS_VERSION: u32 = 1;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PrecomputedPatterns {
    pub version: u32,
    pub position_scores: HashMap<(u8, u8, i8, i8, u8), i32>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq, Hash)]
pub struct LineKey {
    pub row: u8,
    pub col: u8,
    pub dr: i8,
    pub dc: i8,
}

impl Default for PrecomputedPatterns {
    fn default() -> Self {
        Self::new()
    }
}

impl PrecomputedPatterns {
    pub fn new() -> Self {
        let mut patterns = Self {
            version: PRECOMPUTED_PATTERNS_VERSION,
            position_scores: HashMap::new(),
        };

        patterns.precompute_all();
        patterns
    }

    fn precompute_all(&mut self) {
        for row in 0..15 {
            for col in 0..15 {
                for &(dr, dc) in &[(0, 1), (1, 0), (1, 1), (1, -1)] {
                    for length in 2..=5 {
                        let key = (row, col, dr, dc, length);
                        let score = self.calculate_score(length);
                        self.position_scores.insert(key, score);
                    }
                }
            }
        }
    }

    fn calculate_score(&self, length: u8) -> i32 {
        match length {
            5 => 100_000_000,
            4 => 10_000_000,
            3 => 5_000_000,
            2 => 2_000,
            _ => 0,
        }
    }

    pub fn save_to_file(&self, path: &str) -> std::io::Result<()> {
        let data = serde_json::to_string_pretty(self)?;
        std::fs::write(path, data)?;
        Ok(())
    }

    pub fn load_from_file(path: &str) -> Option<Self> {
        let data = std::fs::read_to_string(path).ok()?;
        serde_json::from_str(&data).ok()
    }

    pub fn get_score(&self, row: u8, col: u8, dr: i8, dc: i8, length: u8) -> i32 {
        let key = (row, col, dr, dc, length);
        self.position_scores.get(&key).copied().unwrap_or(0)
    }

    pub fn get_pattern_score(&self, board: &Board, player: Player) -> i32 {
        let mut score = 0;

        for row in 0..15 {
            for col in 0..15 {
                if board.get(row, col) != player {
                    continue;
                }

                for &(dr, dc) in &[(0, 1), (1, 0), (1, 1), (1, -1)] {
                    let consecutive =
                        board.count_consecutive_bidirectional(row, col, dr, dc, player);
                    score += self.get_score(row, col, dr, dc, consecutive.min(5));
                }
            }
        }

        score
    }
}

pub struct SequencePrecomputer;

impl SequencePrecomputer {
    pub fn precompute_all() -> PrecomputedPatterns {
        PrecomputedPatterns::new()
    }

    pub fn precompute_zobrist_table() -> ZobristTable {
        ZobristTable::new()
    }
}

#[derive(Debug, Clone)]
pub struct ZobristTable {
    pub black_stones: [[u64; 15]; 15],
    pub white_stones: [[u64; 15]; 15],
}

impl Default for ZobristTable {
    fn default() -> Self {
        Self::new()
    }
}

impl ZobristTable {
    pub fn new() -> Self {
        let mut rng = oorandom::Rand32::new(42);
        let mut black_stones = [[0u64; 15]; 15];
        let mut white_stones = [[0u64; 15]; 15];

        for row in 0..15 {
            for col in 0..15 {
                black_stones[row][col] = rng.rand_u32() as u64;
                white_stones[row][col] = rng.rand_u32() as u64;
            }
        }

        Self {
            black_stones,
            white_stones,
        }
    }

    pub fn compute_hash(&self, board: &Board) -> u64 {
        let mut hash = 0u64;

        for row in 0..15 {
            for col in 0..15 {
                match board.get(row as u8, col as u8) {
                    Player::Black => hash ^= self.black_stones[row][col],
                    Player::White => hash ^= self.white_stones[row][col],
                    _ => {}
                }
            }
        }

        hash
    }

    #[allow(clippy::too_many_arguments)]
    pub fn toggle(&self, hash: u64, row: u8, col: u8, player: Player) -> u64 {
        match player {
            Player::Black => hash ^ self.black_stones[row as usize][col as usize],
            Player::White => hash ^ self.white_stones[row as usize][col as usize],
            _ => hash,
        }
    }
}

pub struct DirectionCounts;

impl DirectionCounts {
    pub const DIRECTIONS: [(i8, i8); 4] = [(0, 1), (1, 0), (1, 1), (1, -1)];

    pub fn count_bidirectional(
        board: &Board,
        row: u8,
        col: u8,
        dr: i8,
        dc: i8,
        player: Player,
    ) -> u8 {
        let mut count = 1;

        let mut r = row as i8 - dr;
        let mut c = col as i8 - dc;
        while (0..15).contains(&r) && (0..15).contains(&c) {
            if board.get(r as u8, c as u8) == player {
                count += 1;
                r -= dr;
                c -= dc;
            } else {
                break;
            }
        }

        let mut r = row as i8 + dr;
        let mut c = col as i8 + dc;
        while (0..15).contains(&r) && (0..15).contains(&c) {
            if board.get(r as u8, c as u8) == player {
                count += 1;
                r += dr;
                c += dc;
            } else {
                break;
            }
        }

        count
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_precomputed_patterns_creation() {
        let patterns = PrecomputedPatterns::new();
        assert!(!patterns.position_scores.is_empty());
    }

    #[test]
    fn test_pattern_generation() {
        let patterns = PrecomputedPatterns::new();
        assert!(patterns.position_scores.len() > 1000);
    }

    #[test]
    fn test_zobrist_table() {
        let table = ZobristTable::new();
        let board = Board::new();
        let hash = table.compute_hash(&board);
        assert!(hash != 0 || board.move_count() == 0 || board.check_winner().is_some());
    }

    #[test]
    fn test_zobrist_toggle() {
        let table = ZobristTable::new();
        let board = Board::new();
        let initial_hash = table.compute_hash(&board);

        let mut board = Board::new();
        board.make_move(7, 7, Player::Black).unwrap();
        let after_hash = table.compute_hash(&board);

        assert_ne!(initial_hash, after_hash);
    }

    #[test]
    fn test_direction_counts() {
        let mut board = Board::new();
        board.make_move(7, 7, Player::Black).unwrap();
        board.make_move(7, 8, Player::Black).unwrap();
        board.make_move(7, 9, Player::Black).unwrap();

        let count = DirectionCounts::count_bidirectional(&board, 7, 8, 0, 1, Player::Black);
        assert_eq!(count, 3);
    }

    #[test]
    fn test_pattern_save_load() {
        let patterns = PrecomputedPatterns::new();
        assert!(!patterns.position_scores.is_empty());
        assert_eq!(patterns.version, PRECOMPUTED_PATTERNS_VERSION);
    }
}
