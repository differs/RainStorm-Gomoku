use std::fmt;

pub const BOARD_SIZE: usize = 15;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Player {
    None,
    Black,
    White,
}

impl Player {
    pub fn opponent(self) -> Self {
        match self {
            Player::None => Player::None,
            Player::Black => Player::White,
            Player::White => Player::Black,
        }
    }
}

impl fmt::Display for Player {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Player::None => write!(f, "."),
            Player::Black => write!(f, "X"),
            Player::White => write!(f, "O"),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Rule {
    Freestyle,
    Renju,
    Standard,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Bitboard {
    low: u128,
    high: u128,
}

impl Bitboard {
    pub fn new() -> Self {
        Self { low: 0, high: 0 }
    }
    pub fn is_empty(&self) -> bool {
        self.low == 0 && self.high == 0
    }
    pub fn set(&mut self, idx: usize) {
        if idx < 128 {
            self.low |= 1u128 << idx;
        } else {
            self.high |= 1u128 << (idx - 128);
        }
    }
    pub fn get(&self, idx: usize) -> bool {
        if idx < 128 {
            (self.low >> idx) & 1 != 0
        } else {
            (self.high >> (idx - 128)) & 1 != 0
        }
    }
    pub fn unset(&mut self, idx: usize) {
        if idx < 128 {
            self.low &= !(1u128 << idx);
        } else {
            self.high &= !(1u128 << (idx - 128));
        }
    }
    pub fn union(&self, other: Bitboard) -> Bitboard {
        Bitboard {
            low: self.low | other.low,
            high: self.high | other.high,
        }
    }
    pub fn intersect(&self, other: Bitboard) -> Bitboard {
        Bitboard {
            low: self.low & other.low,
            high: self.high & other.high,
        }
    }

    fn shl(&self, shift: usize) -> Bitboard {
        if shift == 0 {
            return *self;
        }
        if shift >= 128 {
            Bitboard {
                low: 0,
                high: self.low << (shift - 128),
            }
        } else if shift >= 64 {
            Bitboard {
                low: 0,
                high: (self.low << (shift - 64)) | (self.high >> (128 - shift)),
            }
        } else {
            Bitboard {
                low: self.low << shift,
                high: (self.high << shift) | (self.low >> (64 - shift)),
            }
        }
    }

    fn shr(&self, shift: usize) -> Bitboard {
        if shift == 0 {
            return *self;
        }
        if shift >= 128 {
            Bitboard {
                low: self.high >> (shift - 128),
                high: 0,
            }
        } else if shift >= 64 {
            Bitboard {
                low: (self.high >> (shift - 64)) | (self.low << (128 - shift)),
                high: 0,
            }
        } else {
            Bitboard {
                low: (self.low >> shift) | (self.high << (64 - shift)),
                high: self.high >> shift,
            }
        }
    }
}

impl Default for Bitboard {
    fn default() -> Self {
        Self::new()
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Board {
    black: Bitboard,
    white: Bitboard,
    last_move: Option<(u8, u8)>,
    move_count: u8,
}

impl Board {
    pub fn new() -> Self {
        Self {
            black: Bitboard::new(),
            white: Bitboard::new(),
            last_move: None,
            move_count: 0,
        }
    }

    pub fn get(&self, row: u8, col: u8) -> Player {
        let idx = (row * 15 + col) as usize;
        if self.black.get(idx) {
            Player::Black
        } else if self.white.get(idx) {
            Player::White
        } else {
            Player::None
        }
    }

    pub fn is_empty(&self, row: u8, col: u8) -> bool {
        self.get(row, col) == Player::None
    }

    pub fn make_move(&mut self, row: u8, col: u8, player: Player) -> Result<(), String> {
        let idx = (row * 15 + col) as usize;

        if self.black.get(idx) || self.white.get(idx) {
            return Err("Position already occupied".to_string());
        }

        match player {
            Player::Black => self.black.set(idx),
            Player::White => self.white.set(idx),
            Player::None => return Err("Invalid player".to_string()),
        }

        self.last_move = Some((row, col));
        self.move_count += 1;
        Ok(())
    }

    pub fn undo_move(&mut self) {
        if let Some((row, col)) = self.last_move {
            let idx = (row * 15 + col) as usize;
            self.black.unset(idx);
            self.white.unset(idx);
            self.last_move = None;
            self.move_count = self.move_count.saturating_sub(1);
        }
    }

    pub fn check_winner(&self) -> Option<Player> {
        let last = self.last_move?;
        let (row, col) = last;
        let player = self.get(row, col);
        if player == Player::None {
            return None;
        }

        let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];

        for (dr, dc) in directions {
            let count = self.count_consecutive(row, col, dr, dc, player);
            if count >= 5 {
                return Some(player);
            }
        }
        None
    }

    fn count_consecutive(&self, row: u8, col: u8, dr: i8, dc: i8, player: Player) -> i32 {
        let mut count = 1;

        let mut r = row as i8 + dr;
        let mut c = col as i8 + dc;
        while r >= 0 && r < 15 && c >= 0 && c < 15 {
            if self.get(r as u8, c as u8) != player {
                break;
            }
            count += 1;
            r += dr;
            c += dc;
        }

        r = row as i8 - dr;
        c = col as i8 - dc;
        while r >= 0 && r < 15 && c >= 0 && c < 15 {
            if self.get(r as u8, c as u8) != player {
                break;
            }
            count += 1;
            r -= dr;
            c -= dc;
        }

        count
    }

    pub fn get_neighboring_positions(&self) -> Vec<(u8, u8)> {
        let mut neighbors = Vec::new();
        let occupied = self.black.union(self.white);

        for row in 0..15 {
            for col in 0..15 {
                let idx = (row * 15 + col) as usize;
                if occupied.get(idx) {
                    continue;
                }

                let mut has_neighbor = false;
                for dr in -2..=2 {
                    for dc in -2..=2 {
                        if dr == 0 && dc == 0 {
                            continue;
                        }
                        let nr = row as i8 + dr;
                        let nc = col as i8 + dc;
                        if nr >= 0 && nr < 15 && nc >= 0 && nc < 15 {
                            let nidx = (nr as u8 * 15 + nc as u8) as usize;
                            if occupied.get(nidx) {
                                has_neighbor = true;
                                break;
                            }
                        }
                    }
                    if has_neighbor {
                        break;
                    }
                }

                if has_neighbor {
                    neighbors.push((row, col));
                }
            }
        }

        neighbors
    }

    pub fn get_neighboring_positions_with_distance(&self, distance: i32) -> Vec<(u8, u8)> {
        let mut neighbors = Vec::new();
        let occupied = self.black.union(self.white);

        for row in 0..15 {
            for col in 0..15 {
                let idx = (row * 15 + col) as usize;
                if occupied.get(idx) {
                    continue;
                }

                let mut has_neighbor = false;
                for dr in -distance..=distance {
                    for dc in -distance..=distance {
                        if dr == 0 && dc == 0 {
                            continue;
                        }
                        let nr = row as i32 + dr;
                        let nc = col as i32 + dc;
                        if nr >= 0 && nr < 15 && nc >= 0 && nc < 15 {
                            let nidx = (nr * 15 + nc) as usize;
                            if occupied.get(nidx) {
                                has_neighbor = true;
                                break;
                            }
                        }
                    }
                    if has_neighbor {
                        break;
                    }
                }

                if has_neighbor {
                    neighbors.push((row, col));
                }
            }
        }

        neighbors
    }

    pub fn count_consecutive_bidirectional(
        &self,
        row: u8,
        col: u8,
        dr: i8,
        dc: i8,
        player: Player,
    ) -> i32 {
        let mut count = 0;

        let mut r = row as i8;
        let mut c = col as i8;
        while r >= 0 && r < 15 && c >= 0 && c < 15 {
            if self.get(r as u8, c as u8) == player {
                count += 1;
                r += dr;
                c += dc;
            } else {
                break;
            }
        }

        r = row as i8 - dr;
        c = col as i8 - dc;
        while r >= 0 && r < 15 && c >= 0 && c < 15 {
            if self.get(r as u8, c as u8) == player {
                count += 1;
                r -= dr;
                c -= dc;
            } else {
                break;
            }
        }

        count
    }

    pub fn get_move_history(&self) -> Vec<(u8, u8)> {
        let mut moves = Vec::new();

        for row in 0..15 {
            for col in 0..15 {
                let player = self.get(row, col);
                if player != Player::None {
                    moves.push((row, col));
                }
            }
        }

        moves
    }

    pub fn last_move(&self) -> Option<(u8, u8)> {
        self.last_move
    }

    pub fn move_count(&self) -> u8 {
        self.move_count
    }

    pub fn stones(&self) -> Vec<(u8, u8, Player)> {
        let mut stones = Vec::new();
        for row in 0..15 {
            for col in 0..15 {
                let player = self.get(row, col);
                if player != Player::None {
                    stones.push((row, col, player));
                }
            }
        }
        stones
    }

    pub fn is_board_full(&self) -> bool {
        self.move_count >= 225
    }

    pub fn is_draw(&self) -> bool {
        if self.is_board_full() {
            return true;
        }
        if self.move_count < 9 {
            return false;
        }
        if !self.has_winning_moves(Player::Black) && !self.has_winning_moves(Player::White) {
            return true;
        }
        false
    }

    fn has_winning_moves(&self, player: Player) -> bool {
        let neighbors = self.get_neighboring_positions();
        if neighbors.is_empty() {
            return false;
        }
        for (row, col) in neighbors {
            let idx = (row * 15 + col) as usize;
            let mut test_board = self.clone();
            match player {
                Player::Black => test_board.black.set(idx),
                Player::White => test_board.white.set(idx),
                Player::None => continue,
            }
            if test_board.check_winner() == Some(player) {
                return true;
            }
        }
        false
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_is_board_full_empty() {
        let board = Board::new();
        assert!(!board.is_board_full());
    }

    #[test]
    fn test_is_draw_empty_board() {
        let board = Board::new();
        assert!(!board.is_draw());
    }

    #[test]
    fn test_is_draw_no_winning_moves_early() {
        let mut board = Board::new();
        for i in 0..14 {
            board.make_move(i, 0, Player::Black).unwrap();
            board.make_move(i, 1, Player::White).unwrap();
            board.make_move(i, 2, Player::Black).unwrap();
            board.make_move(i, 3, Player::White).unwrap();
        }
        assert!(!board.is_draw());
    }

    #[test]
    fn test_check_winner_black() {
        let mut board = Board::new();
        for i in 0..5 {
            board.make_move(7, 7 + i, Player::Black).unwrap();
        }
        assert_eq!(board.check_winner(), Some(Player::Black));
    }

    #[test]
    fn test_check_winner_white() {
        let mut board = Board::new();
        for i in 0..5 {
            board.make_move(5, 5 + i, Player::White).unwrap();
        }
        assert_eq!(board.check_winner(), Some(Player::White));
    }

    #[test]
    fn test_check_winner_none() {
        let board = Board::new();
        assert_eq!(board.check_winner(), None);
    }
}

impl Default for Board {
    fn default() -> Self {
        Self::new()
    }
}

impl fmt::Display for Board {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        writeln!(f)?;
        for row in 0..15 {
            for col in 0..15 {
                write!(f, "{} ", self.get(row, col))?;
            }
            writeln!(f)?;
        }
        Ok(())
    }
}
