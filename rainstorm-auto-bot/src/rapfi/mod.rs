pub mod engine;

pub use engine::RapfiEngine;

use gomoku_ai::{AIProfile, Move as AiMove, Player, AI};

pub trait GameEngine {
    fn get_best_move(&mut self, player: Player) -> Option<AiMove>;
    fn make_move(&mut self, row: u8, col: u8, player: Player) -> Result<(), String>;
    fn reset(&mut self);
}

pub struct NativeEngine {
    ai: AI,
}

impl NativeEngine {
    pub fn new(profile: AIProfile) -> Self {
        Self { ai: AI::new(Some(profile)) }
    }
}

impl GameEngine for NativeEngine {
    fn get_best_move(&mut self, _player: Player) -> Option<AiMove> {
        self.ai.get_best_move(_player)
    }

    fn make_move(&mut self, row: u8, col: u8, player: Player) -> Result<(), String> {
        self.ai.make_move(row, col, player).map_err(|e| e.to_string())
    }

    fn reset(&mut self) {
        self.ai.reset();
    }
}

pub struct RapfiGameEngine {
    engine: RapfiEngine,
}

impl RapfiGameEngine {
    pub fn new(nnue_path: &std::path::Path, threads: usize) -> Result<Self, std::io::Error> {
        let engine = RapfiEngine::new(nnue_path, threads)?;
        Ok(Self { engine })
    }
}

impl GameEngine for RapfiGameEngine {
    fn get_best_move(&mut self, _player: Player) -> Option<AiMove> {
        self.engine
            .search_best_move(5000)
            .ok()
            .flatten()
            .map(|(x, y)| AiMove::new(y as u8, x as u8))
    }

    fn make_move(&mut self, row: u8, col: u8, player: Player) -> Result<(), String> {
        let color = match player {
            Player::Black => 0,
            Player::White => 1,
            Player::None => return Err("Invalid player".to_string()),
        };
        self.engine.make_move(col as i32, row as i32, color);
        Ok(())
    }

    fn reset(&mut self) {
        let _ = self.engine.reset();
    }
}
