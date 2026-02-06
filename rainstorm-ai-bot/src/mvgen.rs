use super::{board::Board, Move, Player};

pub struct MoveGenerator;

impl MoveGenerator {
    pub fn new() -> Self {
        Self
    }

    pub fn generate_moves(&self, board: &Board, _distance: u8) -> Vec<Move> {
        let positions = board.get_neighboring_positions();
        let mut moves: Vec<_> = positions
            .into_iter()
            .map(|(row, col)| Move::new(row, col))
            .collect();

        self.score_moves(board, &mut moves);

        moves.sort_by(|a, b| b.score.cmp(&a.score));
        moves
    }

    fn score_moves(&self, board: &Board, moves: &mut [Move]) {
        let mut move_scores = Vec::with_capacity(moves.len());

        for mv in moves.iter_mut() {
            let attack_score =
                self.evaluate_move(board, mv.row, mv.col, board.get(7, 7).opponent());
            let defense_score = self.evaluate_move(board, mv.row, mv.col, board.get(7, 7));
            mv.score = attack_score + defense_score;
            move_scores.push(mv.score);
        }

        let max_score = move_scores.iter().max().copied().unwrap_or(1);

        for mv in moves.iter_mut() {
            if max_score > 0 {
                mv.score = (mv.score * 100) / max_score;
            }
        }
    }

    fn evaluate_move(&self, board: &Board, row: u8, col: u8, player: Player) -> i32 {
        let mut score = 0;
        let directions = [(0, 1), (1, 0), (1, 1), (1, -1)];

        for &(dr, dc) in &directions {
            score += self.evaluate_direction(board, row, col, dr, dc, player);
        }

        score
    }

    fn evaluate_direction(
        &self,
        board: &Board,
        row: u8,
        col: u8,
        dr: i8,
        dc: i8,
        player: Player,
    ) -> i32 {
        let mut count = 1;
        let mut blocked = 0;
        let mut open_ends = 0;

        let (mut r1, mut c1) = (row as i8 - dr, col as i8 - dc);
        let (mut r2, mut c2) = (row as i8 + dr, col as i8 + dc);

        while r1 >= 0 && c1 >= 0 && r1 < 15 && c1 < 15 {
            match board.get(r1 as u8, c1 as u8) {
                p if p == player => {
                    count += 1;
                    r1 -= dr;
                    c1 -= dc;
                }
                Player::None => {
                    open_ends += 1;
                    break;
                }
                _ => {
                    blocked += 1;
                    break;
                }
            }
        }

        while r2 >= 0 && c2 >= 0 && r2 < 15 && c2 < 15 {
            match board.get(r2 as u8, c2 as u8) {
                p if p == player => {
                    count += 1;
                    r2 += dr;
                    c2 += dc;
                }
                Player::None => {
                    open_ends += 1;
                    break;
                }
                _ => {
                    blocked += 1;
                    break;
                }
            }
        }

        match (count, blocked, open_ends) {
            (5, _, _) => 100000,
            (4, 0, 2) => 10000,
            (4, 1, 1) => 1000,
            (3, 0, 2) => 1000,
            (3, 1, 1) => 100,
            (2, 0, 2) => 100,
            (2, 1, 1) => 10,
            (1, 0, 2) => 10,
            _ => 0,
        }
    }
}

impl Default for MoveGenerator {
    fn default() -> Self {
        Self::new()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_generate_moves_empty_board() {
        let board = Board::new();
        let generator = MoveGenerator::new();
        let moves = generator.generate_moves(&board, 2);
        assert!(moves.is_empty());
    }

    #[test]
    fn test_generate_moves_with_stones() {
        let mut board = Board::new();
        board.make_move(7, 7, Player::Black).unwrap();
        board.make_move(8, 8, Player::White).unwrap();

        let generator = MoveGenerator::new();
        let moves = generator.generate_moves(&board, 2);

        assert!(!moves.is_empty());
        for mv in &moves {
            assert!(board.is_empty(mv.row, mv.col));
        }
    }

    #[test]
    fn test_moves_sorted_by_score() {
        let mut board = Board::new();
        board.make_move(7, 7, Player::Black).unwrap();

        let generator = MoveGenerator::new();
        let moves = generator.generate_moves(&board, 3);

        if moves.len() > 1 {
            for i in 0..moves.len() - 1 {
                assert!(moves[i].score >= moves[i + 1].score);
            }
        }
    }
}
