//! Matchmaking state machine
//!
//! Lifecycle: Idle → Searching → Matched → Idle

use sm::sm;

sm! {
    MatchMachine {
        InitialStates { Idle, Matched }

        StartSearch {
            Idle => Searching
        }

        MatchFound {
            Searching => Matched
        }

        AcceptMatch {
            Matched => Idle
        }

        CancelSearch {
            Searching => Idle
        }

        Timeout {
            Searching => Idle
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use MatchMachine::*;

    #[test]
    fn test_match_flow() {
        let m = Machine::new(Idle);
        assert_eq!(m.state(), Idle);

        let m = m.transition(StartSearch);
        assert_eq!(m.state(), Searching);

        let m = m.transition(MatchFound);
        assert_eq!(m.state(), Matched);

        let m = m.transition(AcceptMatch);
        assert_eq!(m.state(), Idle);
    }

    #[test]
    fn test_search_cancellation() {
        let m = Machine::new(Idle);
        let m = m.transition(StartSearch);
        let m = m.transition(CancelSearch);
        assert_eq!(m.state(), Idle);
    }
}
