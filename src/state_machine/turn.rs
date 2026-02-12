//! Turn state machine for game turns.
//!
//! Lifecycle: BlackTurn → WhiteTurn → BlackTurn → ... → GameOver

use sm::sm;

sm! {
    TurnMachine {
        InitialStates { BlackTurn, GameOver }

        MakeMove {
            BlackTurn => WhiteTurn
            WhiteTurn => BlackTurn
        }

        Resign {
            BlackTurn => GameOver
            WhiteTurn => GameOver
        }

        Timeout {
            BlackTurn => GameOver
            WhiteTurn => GameOver
        }

        Forfeit {
            BlackTurn => GameOver
            WhiteTurn => GameOver
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use TurnMachine::*;

    #[test]
    fn test_turn_alternation() {
        let turn = Machine::new(BlackTurn);
        assert_eq!(turn.state(), BlackTurn);

        let turn = turn.transition(MakeMove);
        assert_eq!(turn.state(), WhiteTurn);

        let turn = turn.transition(MakeMove);
        assert_eq!(turn.state(), BlackTurn);
    }

    #[test]
    fn test_game_over() {
        let turn = Machine::new(BlackTurn);
        let game_over = turn.transition(Resign);
        assert_eq!(game_over.state(), GameOver);
    }
}
