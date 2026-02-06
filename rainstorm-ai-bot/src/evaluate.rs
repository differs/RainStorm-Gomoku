use super::{board::Board, AIProfile, Player};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct EvalConfig {
    pub five: i32,
    pub open_four: i32,
    pub four: i32,
    pub open_three: i32,
    pub three: i32,
    pub open_two: i32,
    pub two: i32,
    pub double_three: i32,
    pub double_four: i32,
    pub broken_four: i32,
}

impl Default for EvalConfig {
    fn default() -> Self {
        Self::standard()
    }
}

impl EvalConfig {
    pub fn standard() -> Self {
        Self {
            five: 100_000_000,
            open_four: 90_000_000,    // 活四是必胜形，必须极高，高于双三
            four: 100_000,
            open_three: 5_000_000,
            three: 10_000,
            open_two: 2_000,
            two: 500,
            double_three: 50_000_000, // 双三是次级杀招
            double_four: 90_000_000,  // 双四也是必胜形
            broken_four: 20_000,
        }
    }

    pub fn aggressive() -> Self {
        Self {
            five: 200_000_000,
            open_four: 100_000_000,
            four: 200_000,
            open_three: 15_000_000,
            three: 25_000,
            open_two: 5_000,
            two: 1_200,
            double_three: 100_000_000,
            double_four: 150_000_000,
            broken_four: 50_000,
        }
    }

    pub fn defensive() -> Self {
        Self {
            five: 100_000_000,
            open_four: 90_000_000,
            four: 80_000,
            open_three: 6_000_000,
            three: 8_000,
            open_two: 2_500,
            two: 400,
            double_three: 50_000_000,
            double_four: 90_000_000,
            broken_four: 15_000,
        }
    }

    pub fn balanced() -> Self {
        Self::standard()
    }
}

#[derive(Debug, Clone, Default)]
pub struct PlayerEval {
    pub score: i32,
    pub five: u32,
    pub open_four: u32,
    pub four: u32,
    pub open_three: u32,
    pub three: u32,
    pub open_two: u32,
    pub two: u32,
}

#[derive(Debug, Clone)]
pub struct Evaluator {
    config: EvalConfig,
    profile: AIProfile,
}

impl Evaluator {
    pub fn new(profile: AIProfile) -> Self {
        let config = profile.eval_config.unwrap_or_default();
        Self { config, profile }
    }

    pub fn with_config(config: EvalConfig) -> Self {
        Self {
            config,
            profile: AIProfile::default(),
        }
    }

    pub fn set_config(&mut self, config: EvalConfig) {
        self.config = config;
    }

    pub fn evaluate(&self, board: &Board, player: Player) -> i32 {
        let my_eval = self.evaluate_player(board, player);
        let opp_eval = self.evaluate_player(board, player.opponent());

        let my_score = my_eval.score as i64;
        let opp_score = opp_eval.score as i64;
        let diff = my_score - opp_score;

        if diff > i32::MAX as i64 {
            i32::MAX
        } else if diff < i32::MIN as i64 {
            i32::MIN
        } else {
            diff as i32
        }
    }

    fn evaluate_player(&self, board: &Board, player: Player) -> PlayerEval {
        let mut eval = PlayerEval::default();

        let directions = [(0, 1), (1, 0), (1, 1), (1, -1)];

        for row in 0..15 {
            for col in 0..15 {
                if board.get(row, col) != player {
                    continue;
                }
                for &(dr, dc) in &directions {
                    let shape = self.analyze_shape(board, row, col, dr, dc, player);

                    match shape {
                        ShapeType::Five => eval.five += 1,
                        ShapeType::OpenFour => eval.open_four += 1,
                        ShapeType::Four => eval.four += 1,
                        ShapeType::OpenThree => eval.open_three += 1,
                        ShapeType::Three => eval.three += 1,
                        ShapeType::OpenTwo => eval.open_two += 1,
                        ShapeType::Two => eval.two += 1,
                        ShapeType::None => {}
                    }
                }
            }
        }

        let mut score: i64 = 0;

        score += eval.five as i64 * self.config.five as i64;
        score += eval.open_four as i64 * self.config.open_four as i64;
        score += eval.four as i64 * self.config.four as i64;
        score += eval.open_three as i64 * self.config.open_three as i64;
        score += eval.three as i64 * self.config.three as i64;
        score += eval.open_two as i64 * self.config.open_two as i64;
        score += eval.two as i64 * self.config.two as i64;

        if eval.five > 0 {
            score += self.config.five as i64;
        }

        if eval.open_four >= 2 {
            score += self.config.double_four as i64;
        }

        if eval.open_four >= 1 && eval.open_three >= 1 {
            score += self.config.double_four as i64;
        }

        if eval.open_three >= 2 {
            score += self.config.double_three as i64;
        }

        eval.score = score as i32;

        eval
    }

    fn analyze_shape(
        &self,
        board: &Board,
        row: u8,
        col: u8,
        dr: i8,
        dc: i8,
        player: Player,
    ) -> ShapeType {
        if board.get(row, col) != player {
            return ShapeType::None;
        }

        let prev_r = row as i8 - dr;
        let prev_c = col as i8 - dc;
        if (0..15).contains(&prev_r)
            && (0..15).contains(&prev_c)
            && board.get(prev_r as u8, prev_c as u8) == player
        {
            return ShapeType::None;
        }

        let consecutive = board.count_consecutive_bidirectional(row, col, dr, dc, player);

        if consecutive >= 5 {
            return ShapeType::Five;
        }

        let (r1, c1) = (row as i8 - dr, col as i8 - dc);
        let (r2, c2) = (
            row as i8 + dr * (consecutive as i8 + 1),
            col as i8 + dc * (consecutive as i8 + 1),
        );

        let open_before = r1 >= 0
            && c1 >= 0
            && r1 < 15
            && c1 < 15
            && board.get(r1 as u8, c1 as u8) == Player::None;

        let open_after = r2 >= 0
            && c2 >= 0
            && r2 < 15
            && c2 < 15
            && board.get(r2 as u8, c2 as u8) == Player::None;

        let blocked_before = r1 >= 0
            && c1 >= 0
            && r1 < 15
            && c1 < 15
            && board.get(r1 as u8, c1 as u8) == player.opponent();

        let blocked_after = r2 >= 0
            && c2 >= 0
            && r2 < 15
            && c2 < 15
            && board.get(r2 as u8, c2 as u8) == player.opponent();

        let open_ends = (open_before as u8) + (open_after as u8);
        let blocked = (blocked_before as u8) + (blocked_after as u8);

        if consecutive == 4 {
            if open_ends == 2 {
                return ShapeType::OpenFour;
            } else if open_ends == 1 {
                return ShapeType::Four;
            }
        }

        if consecutive == 3 {
            if open_ends == 2 {
                return ShapeType::OpenThree;
            } else if open_ends == 1 && blocked == 1 {
                return ShapeType::Three;
            }
        }

        if consecutive == 2 {
            if open_ends == 2 {
                return ShapeType::OpenTwo;
            } else if open_ends == 1 && blocked == 1 {
                return ShapeType::Two;
            }
        }

        ShapeType::None
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ShapeType {
    Five,
    OpenFour,
    Four,
    OpenThree,
    Three,
    OpenTwo,
    Two,
    None,
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_eval_config_defaults() {
        let config = EvalConfig::default();
        assert_eq!(config.five, 100_000_000);
        assert_eq!(config.open_four, 90_000_000);
        assert_eq!(config.open_three, 5_000_000);
    }

    #[test]
    fn test_eval_config_variants() {
        let standard = EvalConfig::standard();
        let aggressive = EvalConfig::aggressive();

        assert!(aggressive.open_three > standard.open_three);
        assert!(aggressive.four > standard.four);
    }

    #[test]
    fn test_evaluator_creation() {
        let evaluator = Evaluator::with_config(EvalConfig::default());
        assert_eq!(evaluator.config.five, 100_000_000);
    }

    #[test]
    fn test_five_in_row_evaluation() {
        let mut board = Board::new();
        for i in 0..5 {
            board.make_move(7, 7 + i, Player::Black).unwrap();
        }

        let evaluator = Evaluator::with_config(EvalConfig::default());
        let score = evaluator.evaluate(&board, Player::Black);

        assert!(
            score > 50_000_000,
            "Score was {} but expected > 50000000",
            score
        );
    }

    #[test]
    fn test_open_four_evaluation() {
        let mut board = Board::new();
        board.make_move(7, 6, Player::Black).unwrap();
        board.make_move(7, 7, Player::Black).unwrap();
        board.make_move(7, 8, Player::Black).unwrap();
        board.make_move(7, 9, Player::Black).unwrap();

        let evaluator = Evaluator::with_config(EvalConfig::default());
        let score = evaluator.evaluate(&board, Player::Black);

        assert!(
            score > 1_000_000,
            "Score was {} but expected > 1000000",
            score
        );
    }

    #[test]
    fn test_double_three_evaluation() {
        let mut board = Board::new();
        board.make_move(7, 4, Player::Black).unwrap();
        board.make_move(7, 5, Player::Black).unwrap();
        board.make_move(7, 6, Player::Black).unwrap();
        board.make_move(10, 4, Player::Black).unwrap();
        board.make_move(10, 5, Player::Black).unwrap();
        board.make_move(10, 6, Player::Black).unwrap();

        let evaluator = Evaluator::with_config(EvalConfig::default());
        let score = evaluator.evaluate(&board, Player::Black);

        assert!(
            score > evaluator.config.open_three as i32 * 2,
            "Double three score {} should be > {}",
            score,
            evaluator.config.open_three as i32 * 2
        );
    }
}
