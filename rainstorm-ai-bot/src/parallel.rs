use super::{board::Board, evaluate::Evaluator, AIProfile, Move, Player};
use rayon::prelude::*;
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

pub struct ParallelSearcher {
    evaluator: Evaluator,
    num_threads: usize,
}

impl ParallelSearcher {
    pub fn new() -> Self {
        Self::with_threads(num_cpus::get().max(2).min(4))
    }

    pub fn with_threads(num_threads: usize) -> Self {
        Self {
            evaluator: Evaluator::with_config(EvalConfig::standard()),
            num_threads: num_threads.min(num_cpus::get()),
        }
    }

    pub fn with_profile(profile: AIProfile) -> Self {
        let config = profile.eval_config.unwrap_or_default();
        Self {
            evaluator: Evaluator::with_config(config),
            num_threads: num_cpus::get().max(2).min(4),
        }
    }

    pub fn parallel_evaluate_moves(
        &self,
        board: &Board,
        moves: &[Move],
        player: Player,
        opponent: Player,
    ) -> Vec<(Move, i32)> {
        let board = Arc::new(board.clone());
        let player = Arc::new(player);
        let opponent = Arc::new(opponent);

        let results: Mutex<Vec<(Move, i32)>> = Mutex::new(Vec::new());

        moves.par_iter().for_each(|mv| {
            let test_board = (*board).clone();
            let _ = test_board.make_move(mv.row, mv.col, *player);

            let score = self.evaluator.evaluate(&test_board, *player)
                - self.evaluator.evaluate(&test_board, *opponent) * 80 / 100;

            let mut guard = results.lock().unwrap();
            guard.push((*mv, score));
        });

        let mut results = results.into_inner().unwrap();
        results.sort_by(|a, b| b.1.cmp(&a.1));
        results
    }

    pub fn parallel_search(
        &self,
        board: &Board,
        moves: &[Move],
        player: Player,
        opponent: Player,
        depth: u8,
        start: Instant,
        limit: Duration,
    ) -> Option<Move> {
        if moves.is_empty() {
            return None;
        }

        if depth <= 1 || start.elapsed() > limit {
            let scored = self.parallel_evaluate_moves(board, moves, player, opponent);
            return scored.first().map(|(mv, _)| *mv);
        }

        let board = Arc::new(board.clone());
        let player = Arc::new(player);
        let opponent = Arc::new(opponent);
        let limit = Arc::new(limit);
        let start = Arc::new(start);

        let results: Mutex<Vec<(Move, i32, u64)>> = Mutex::new(Vec::new());

        moves
            .par_iter()
            .filter(|mv| start.elapsed() < *limit)
            .for_each(|mv| {
                let mut test_board = board.clone();
                let _ = test_board.make_move(mv.row, mv.col, *player);

                let score = self.search_recursive(
                    &test_board,
                    depth - 1,
                    *opponent,
                    *player,
                    *start,
                    *limit,
                );

                let mut guard = results.lock().unwrap();
                guard.push((*mv, score, 0));
            });

        let mut results = results.into_inner().unwrap();
        results.sort_by(|a, b| b.1.cmp(&a.1));

        results.first().map(|(mv, _, _)| *mv)
    }

    fn search_recursive(
        &self,
        board: &Board,
        depth: u8,
        player: Player,
        opponent: Player,
        start: Instant,
        limit: Duration,
    ) -> i32 {
        if start.elapsed() > limit {
            return 0;
        }

        if let Some(winner) = board.check_winner() {
            return match winner {
                _ if winner == player => i32::MAX,
                _ => i32::MIN,
            };
        }

        if depth == 0 {
            return self.evaluator.evaluate(board, player)
                - self.evaluator.evaluate(board, opponent) * 80 / 100;
        }

        let positions = board.get_neighboring_positions();
        if positions.is_empty() {
            return 0;
        }

        let mut moves: Vec<_> = positions
            .into_iter()
            .map(|(row, col)| Move::new(row, col))
            .collect();

        moves.sort_by(|a, b| {
            let score_a = self.heuristic_score(board, a.row, a.col, player);
            let score_b = self.heuristic_score(board, b.row, b.col, player);
            score_b.cmp(&score_a)
        });

        let best_score = if player == board.get(0, 0).opponent() {
            let mut max_eval = i32::MIN;
            for mv in moves.iter().take(8) {
                let mut new_board = board.clone();
                let _ = new_board.make_move(mv.row, mv.col, player);
                let score =
                    self.search_recursive(&new_board, depth - 1, opponent, player, start, limit);
                max_eval = max_eval.max(score);
            }
            max_eval
        } else {
            let mut min_eval = i32::MAX;
            for mv in moves.iter().take(8) {
                let mut new_board = board.clone();
                let _ = new_board.make_move(mv.row, mv.col, player);
                let score =
                    self.search_recursive(&new_board, depth - 1, opponent, player, start, limit);
                min_eval = min_eval.min(score);
            }
            min_eval
        };

        best_score
    }

    fn heuristic_score(&self, board: &Board, row: u8, col: u8, player: Player) -> i32 {
        let opponent = player.opponent();
        let mut score = 0;
        let directions = [(0, 1), (1, 0), (1, 1), (1, -1)];

        for &(dr, dc) in &directions {
            let consecutive = board.count_consecutive_bidirectional(row, col, dr, dc, player);
            if consecutive >= 4 {
                score += 10000;
            } else if consecutive == 3 {
                score += 1000;
            } else if consecutive == 2 {
                score += 100;
            }

            let opp_consecutive = board.count_consecutive_bidirectional(row, col, dr, dc, opponent);
            if opp_consecutive >= 4 {
                score += 50000;
            } else if opp_consecutive == 3 {
                score += 5000;
            }
        }

        score
    }

    pub fn parallel_iterative_deepening(
        &self,
        board: &Board,
        player: Player,
        opponent: Player,
        max_depth: u8,
        start: Instant,
        limit: Duration,
    ) -> Option<Move> {
        let positions = board.get_neighboring_positions();
        if positions.is_empty() {
            return Some(Move::new(7, 7));
        }

        let mut moves: Vec<_> = positions
            .into_iter()
            .map(|(row, col)| Move::new(row, col))
            .collect();

        let mut best_move = moves[0];
        let mut alpha = i32::MIN;

        for depth in 1..=max_depth {
            if start.elapsed() > limit {
                break;
            }

            let scored = self.parallel_evaluate_moves(board, &moves, player, opponent);

            let mut new_best = best_move;
            let mut new_alpha = alpha;

            for (mv, score) in scored.iter() {
                if *score > new_alpha {
                    new_alpha = *score;
                    new_best = *mv;
                }
            }

            alpha = new_alpha;
            best_move = new_best;
        }

        Some(best_move)
    }

    pub fn evaluate_board(&self, board: &Board, player: Player) -> i32 {
        let opponent = player.opponent();
        self.evaluator.evaluate(board, player) - self.evaluator.evaluate(board, opponent) * 80 / 100
    }
}

impl Default for ParallelSearcher {
    fn default() -> Self {
        Self::new()
    }
}

use super::evaluate::EvalConfig;

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parallel_searcher_creation() {
        let searcher = ParallelSearcher::new();
        assert!(searcher.num_threads >= 2);
    }

    #[test]
    fn test_parallel_searcher_with_threads() {
        let searcher = ParallelSearcher::with_threads(2);
        assert_eq!(searcher.num_threads, 2);
    }

    #[test]
    fn test_evaluate_moves() {
        let mut board = Board::new();
        board.make_move(7, 7, Player::Black).unwrap();

        let searcher = ParallelSearcher::new();
        let moves = board.get_neighboring_positions();
        let move_list: Vec<_> = moves.into_iter().map(|(r, c)| Move::new(r, c)).collect();

        let results =
            searcher.parallel_evaluate_moves(&board, &move_list, Player::White, Player::Black);

        assert!(!results.is_empty());
        for (mv, score) in &results {
            assert!(board.is_empty(mv.row, mv.col));
        }
    }

    #[test]
    fn test_parallel_search() {
        let mut board = Board::new();
        board.make_move(7, 7, Player::Black).unwrap();

        let searcher = ParallelSearcher::new();
        let moves = board.get_neighboring_positions();
        let move_list: Vec<_> = moves.into_iter().map(|(r, c)| Move::new(r, c)).collect();

        let result = searcher.parallel_search(
            &board,
            &move_list,
            Player::White,
            Player::Black,
            2,
            Instant::now(),
            Duration::from_secs(1),
        );

        assert!(result.is_some());
    }

    #[test]
    fn test_iterative_deepening() {
        let mut board = Board::new();
        board.make_move(7, 7, Player::Black).unwrap();
        board.make_move(8, 8, Player::White).unwrap();

        let searcher = ParallelSearcher::new();
        let result = searcher.parallel_iterative_deepening(
            &board,
            Player::Black,
            Player::White,
            3,
            Instant::now(),
            Duration::from_secs(2),
        );

        assert!(result.is_some());
    }
}
