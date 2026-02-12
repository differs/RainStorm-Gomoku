//! Room state machine
//!
//! Lifecycle: Waiting → InProgress → GameOver

use sm::sm;

sm! {
    RoomMachine {
        InitialStates { Waiting, GameOver }

        StartGame {
            Waiting => InProgress
        }

        EndGame {
            Waiting => GameOver
            InProgress => GameOver
        }

        Reset {
            GameOver => Waiting
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use RoomMachine::*;

    #[test]
    fn test_room_transitions() {
        let room = Machine::new(Waiting);
        assert_eq!(room.state(), Waiting);

        let room = room.transition(StartGame);
        assert_eq!(room.state(), InProgress);

        let room = room.transition(EndGame);
        assert_eq!(room.state(), GameOver);
    }

    #[test]
    fn test_game_over_reset() {
        let room = Machine::new(GameOver);
        let room = room.transition(Reset);
        assert_eq!(room.state(), Waiting);
    }
}
