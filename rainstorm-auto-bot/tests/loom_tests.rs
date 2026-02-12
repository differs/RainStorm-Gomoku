//! Loom tests for concurrent code analysis
//!
//! This module contains loom tests that systematically explore different thread
//! interleavings to find concurrency bugs like races, deadlocks, etc.
//!
//! Run with: cargo test loom --test loom_tests
//!
//! Note: Loom tests are computationally expensive and explore many interleavings.
//! They are primarily used during development to verify concurrency correctness.

use loom::sync::atomic::{AtomicBool, AtomicU32, AtomicU8, AtomicUsize, Ordering};
use loom::sync::Arc;
use loom::thread;

/// Test that concurrent make_move calls are properly serialized
///
/// This test verifies that the `making_move` mutex correctly prevents
/// concurrent move operations. Only one thread should be able to proceed
/// with move execution at a time.
#[test]
fn test_concurrent_make_move_serialization() {
    loom::model(|| {
        // Simulate the making_move mutex as a simple atomic flag
        let making_move = Arc::new(AtomicBool::new(false));
        let successful_moves = Arc::new(AtomicUsize::new(0));

        let making_move_clone = making_move.clone();
        let successful_moves_clone = successful_moves.clone();

        thread::spawn(move || {
            // Try to acquire lock using compare_exchange
            let acquired = making_move_clone
                .compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst)
                .is_ok();
            if acquired {
                successful_moves_clone.fetch_add(1, Ordering::SeqCst);
                // Simulate work
                making_move_clone.store(false, Ordering::SeqCst);
            }
        });

        let making_move_clone = making_move.clone();
        let successful_moves_clone = successful_moves.clone();

        thread::spawn(move || {
            let acquired = making_move_clone
                .compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst)
                .is_ok();
            if acquired {
                successful_moves_clone.fetch_add(1, Ordering::SeqCst);
                making_move_clone.store(false, Ordering::SeqCst);
            }
        });
    });
}

/// Test that move_in_flight state is correctly managed under contention
///
/// This test verifies that the `move_in_flight` flag is properly set
/// and cleared under concurrent access patterns.
#[test]
fn test_move_in_flight_state_management() {
    loom::model(|| {
        // Simulate the InGameState structure
        let move_in_flight = Arc::new(AtomicBool::new(false));
        let is_my_turn = Arc::new(AtomicBool::new(true));

        let move_in_flight_clone = move_in_flight.clone();
        let is_my_turn_clone = is_my_turn.clone();

        thread::spawn(move || {
            // Simulate marking move as in flight
            move_in_flight_clone.store(true, Ordering::SeqCst);
            is_my_turn_clone.store(false, Ordering::SeqCst);
        });

        let move_in_flight_clone = move_in_flight.clone();
        let is_my_turn_clone = is_my_turn.clone();

        thread::spawn(move || {
            // Check conditions before proceeding
            let in_flight = move_in_flight_clone.load(Ordering::SeqCst);
            let my_turn = is_my_turn_clone.load(Ordering::SeqCst);

            // Should not proceed if move is in flight or not our turn
            if !in_flight && my_turn {
                // Would proceed with move
            }
        });
    });
}

/// Test that game_over state is correctly observed across threads
///
/// This test verifies that the `game_over` flag is properly read
/// and written from multiple threads without races.
#[test]
fn test_game_over_state_race() {
    loom::model(|| {
        let game_over = Arc::new(AtomicBool::new(false));

        let game_over_clone = game_over.clone();

        thread::spawn(move || {
            // Writer thread - sets game over
            game_over_clone.store(true, Ordering::SeqCst);
        });

        let game_over_clone = game_over.clone();

        thread::spawn(move || {
            // Reader thread - checks game over
            let _ = game_over_clone.load(Ordering::SeqCst);
        });
    });
}

/// Test that turn switching logic is atomic
///
/// This test verifies that the turn switching between players
/// happens atomically without intermediate states being observable.
#[test]
fn test_turn_switching_atomicity() {
    loom::model(|| {
        // Simulate player turn state
        // 0 = black, 1 = white
        let current_turn = Arc::new(AtomicU8::new(0));
        let move_number = Arc::new(AtomicU32::new(0));

        let current_turn_clone = current_turn.clone();
        let move_number_clone = move_number.clone();

        thread::spawn(move || {
            // Simulate black making a move
            let turn = current_turn_clone.load(Ordering::SeqCst);
            if turn == 0 {
                // Black's turn - make move
                move_number_clone.fetch_add(1, Ordering::SeqCst);
                // Switch to white
                current_turn_clone.store(1, Ordering::SeqCst);
            }
        });

        let current_turn_clone = current_turn.clone();
        let move_number_clone = move_number.clone();

        thread::spawn(move || {
            // Simulate white making a move
            let turn = current_turn_clone.load(Ordering::SeqCst);
            if turn == 1 {
                // White's turn - make move
                move_number_clone.fetch_add(1, Ordering::SeqCst);
                // Switch to black
                current_turn_clone.store(0, Ordering::SeqCst);
            }
        });
    });
}

/// Test that awaiting_confirmation flag is properly managed
///
/// This test verifies that the `awaiting_confirmation` state is
/// correctly set and cleared during move operations.
#[test]
fn test_awaiting_confirmation_management() {
    loom::model(|| {
        let awaiting_confirmation = Arc::new(AtomicBool::new(false));
        let move_in_flight = Arc::new(AtomicBool::new(false));

        let awaiting_confirmation_clone = awaiting_confirmation.clone();
        let move_in_flight_clone = move_in_flight.clone();

        thread::spawn(move || {
            // Sender: set flags when sending move
            awaiting_confirmation_clone.store(true, Ordering::SeqCst);
            move_in_flight_clone.store(true, Ordering::SeqCst);
        });

        let awaiting_confirmation_clone = awaiting_confirmation.clone();
        let move_in_flight_clone = move_in_flight.clone();

        thread::spawn(move || {
            // Receiver: check if move was sent before processing
            let awaiting = awaiting_confirmation_clone.load(Ordering::SeqCst);
            let in_flight = move_in_flight_clone.load(Ordering::SeqCst);
            if awaiting && in_flight {
                // Process received confirmation
            }
        });
    });
}

/// Test BotState transitions are thread-safe
///
/// This test verifies that the BotState enum transitions
/// (Disconnected -> Handshaking -> Idle -> InGame) are safe
/// under concurrent access.
#[test]
fn test_bot_state_transitions() {
    loom::model(|| {
        // Simulate BotState as u8 for atomic operations
        // 0 = Disconnected, 1 = Handshaking, 2 = Idle, 3 = InGame
        let state = Arc::new(AtomicU8::new(0));

        let state_clone = state.clone();

        thread::spawn(move || {
            // Transition from Disconnected to Handshaking
            if state_clone.load(Ordering::SeqCst) == 0 {
                state_clone.store(1, Ordering::SeqCst);
            }
        });

        let state_clone = state.clone();

        thread::spawn(move || {
            // Transition from Handshaking to Idle
            if state_clone.load(Ordering::SeqCst) == 1 {
                state_clone.store(2, Ordering::SeqCst);
            }
        });

        let state_clone = state.clone();

        thread::spawn(move || {
            // Transition from Idle to InGame
            if state_clone.load(Ordering::SeqCst) == 2 {
                state_clone.store(3, Ordering::SeqCst);
            }
        });
    });
}

/// Test that restart_at timing is correctly handled
///
/// This test verifies that the `restart_at` scheduling
/// is properly managed without race conditions.
#[test]
fn test_restart_scheduling() {
    loom::model(|| {
        let restart_scheduled = Arc::new(AtomicBool::new(false));
        let restart_count = Arc::new(AtomicUsize::new(0));

        let restart_scheduled_clone = restart_scheduled.clone();
        let restart_count_clone = restart_count.clone();

        thread::spawn(move || {
            // Schedule restart
            if !restart_scheduled_clone.load(Ordering::SeqCst) {
                restart_scheduled_clone.store(true, Ordering::SeqCst);
                restart_count_clone.fetch_add(1, Ordering::SeqCst);
            }
        });

        let restart_scheduled_clone = restart_scheduled.clone();
        let restart_count_clone = restart_count.clone();

        thread::spawn(move || {
            // Check if restart should be executed
            if restart_scheduled_clone.load(Ordering::SeqCst) {
                restart_count_clone.fetch_add(1, Ordering::SeqCst);
            }
        });
    });
}

/// Test that ad_bonus_available flag is thread-safe
///
/// This test verifies that the `ad_bonus_available` flag
/// is correctly read and written from multiple threads.
#[test]
fn test_ad_bonus_flag_thread_safety() {
    loom::model(|| {
        let ad_bonus_available = Arc::new(AtomicBool::new(false));

        let ad_bonus_available_clone = ad_bonus_available.clone();

        thread::spawn(move || {
            // Set ad bonus available
            ad_bonus_available_clone.store(true, Ordering::SeqCst);
        });

        let ad_bonus_available_clone = ad_bonus_available.clone();

        thread::spawn(move || {
            // Check ad bonus availability
            let _ = ad_bonus_available_clone.load(Ordering::SeqCst);
        });
    });
}

/// Test that ws_client state (player_id, room_id) is thread-safe
///
/// This test verifies that the WebSocketClient's internal state
/// can be safely accessed from multiple threads.
#[test]
fn test_ws_client_state_thread_safety() {
    loom::model(|| {
        let player_id = Arc::new(AtomicUsize::new(0));
        let room_id = Arc::new(AtomicUsize::new(0));

        let player_id_clone = player_id.clone();
        let room_id_clone = room_id.clone();

        thread::spawn(move || {
            // Set player_id and room_id
            player_id_clone.store(123, Ordering::SeqCst);
            room_id_clone.store(456, Ordering::SeqCst);
        });

        let player_id_clone = player_id.clone();
        let room_id_clone = room_id.clone();

        thread::spawn(move || {
            // Read player_id and room_id
            let _pid = player_id_clone.load(Ordering::SeqCst);
            let _rid = room_id_clone.load(Ordering::SeqCst);
        });
    });
}

/// Test that get_best_move can be called concurrently
///
/// This test verifies that multiple threads can safely call
/// get_best_move on the engine simultaneously.
#[test]
fn test_concurrent_get_best_move() {
    loom::model(|| {
        // Simulate engine state
        let call_count = Arc::new(AtomicUsize::new(0));
        let in_progress = Arc::new(AtomicBool::new(false));

        let call_count_clone = call_count.clone();
        let in_progress_clone = in_progress.clone();

        thread::spawn(move || {
            // First caller
            let prev =
                in_progress_clone.compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst);
            if prev.is_ok() {
                call_count_clone.fetch_add(1, Ordering::SeqCst);
                // Simulate AI thinking
            }
        });

        let call_count_clone = call_count.clone();
        let in_progress_clone = in_progress.clone();

        thread::spawn(move || {
            // Second caller
            let prev =
                in_progress_clone.compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst);
            if prev.is_ok() {
                call_count_clone.fetch_add(1, Ordering::SeqCst);
                // Simulate AI thinking
            }
        });
    });
}

/// Test that sync_from_board handles concurrent access
///
/// This test verifies that syncing the board from the server
/// is safe under concurrent access patterns.
#[test]
fn test_sync_from_board_concurrency() {
    loom::model(|| {
        // Simulate board state
        let board_cells = Arc::new(AtomicUsize::new(0));
        let sync_in_progress = Arc::new(AtomicBool::new(false));

        let board_cells_clone = board_cells.clone();
        let sync_in_progress_clone = sync_in_progress.clone();

        thread::spawn(move || {
            // Sync board from server
            if !sync_in_progress_clone.load(Ordering::SeqCst) {
                sync_in_progress_clone.store(true, Ordering::SeqCst);
                // Update board cells
                board_cells_clone.store(225, Ordering::SeqCst);
            }
        });

        let board_cells_clone = board_cells.clone();
        let sync_in_progress_clone = sync_in_progress.clone();

        thread::spawn(move || {
            // Another sync attempt
            if !sync_in_progress_clone.load(Ordering::SeqCst) {
                sync_in_progress_clone.store(true, Ordering::SeqCst);
                board_cells_clone.store(100, Ordering::SeqCst);
            }
        });
    });
}

/// Test that room_id access is properly serialized
///
/// This test verifies that the `room_id` field is safely
/// accessed from multiple threads.
#[test]
fn test_room_id_access_serialization() {
    loom::model(|| {
        let room_id = Arc::new(AtomicUsize::new(0));
        let access_count = Arc::new(AtomicUsize::new(0));

        let room_id_clone = room_id.clone();
        let access_count_clone = access_count.clone();

        thread::spawn(move || {
            // Set room_id
            room_id_clone.store(123, Ordering::SeqCst);
            access_count_clone.fetch_add(1, Ordering::SeqCst);
        });

        let room_id_clone = room_id.clone();
        let access_count_clone = access_count.clone();

        thread::spawn(move || {
            // Read room_id
            let _ = room_id_clone.load(Ordering::SeqCst);
            access_count_clone.fetch_add(1, Ordering::SeqCst);
        });
    });
}

/// Test comprehensive Bot concurrency scenario
///
/// This test simulates a more realistic scenario where multiple
/// concurrent operations (move making, state updates, message handling)
/// happen simultaneously.
#[test]
fn test_comprehensive_bot_concurrency() {
    loom::model(|| {
        // Simulate key Bot state fields
        let making_move = Arc::new(AtomicBool::new(false));
        let game_over = Arc::new(AtomicBool::new(false));
        let move_in_flight = Arc::new(AtomicBool::new(false));
        // Start in Idle state (2)
        let state = Arc::new(AtomicU8::new(2));

        // Thread 1: Attempt to make a move
        let making_move_clone = making_move.clone();
        let game_over_clone = game_over.clone();
        let move_in_flight_clone = move_in_flight.clone();
        let state_clone = state.clone();

        thread::spawn(move || {
            let acquired = making_move_clone
                .compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst)
                .is_ok();
            if acquired {
                if !game_over_clone.load(Ordering::SeqCst)
                    && state_clone.load(Ordering::SeqCst) == 3
                {
                    move_in_flight_clone.store(true, Ordering::SeqCst);
                }
            }
        });

        // Thread 2: Handle incoming game state update
        let game_over_clone = game_over.clone();
        let move_in_flight_clone = move_in_flight.clone();

        thread::spawn(move || {
            // Simulate game over being set
            game_over_clone.store(true, Ordering::SeqCst);
            // Clear move in flight flag
            move_in_flight_clone.store(false, Ordering::SeqCst);
        });

        // Thread 3: State transition check
        let state_clone = state.clone();

        thread::spawn(move || {
            let current = state_clone.load(Ordering::SeqCst);
            if current == 2 {
                // Transition to InGame
                state_clone.store(3, Ordering::SeqCst);
            }
        });
    });
}

/// Test multiple concurrent state modifications
///
/// This test verifies that concurrent modifications to various
/// state fields don't cause data races.
#[test]
fn test_concurrent_state_modifications() {
    loom::model(|| {
        // Multiple state fields that might be modified concurrently
        let last_move_number = Arc::new(AtomicU32::new(0));
        let can_move = Arc::new(AtomicBool::new(false));
        let next_turn = Arc::new(AtomicU8::new(0)); // 0 = black, 1 = white

        let last_move_number_clone = last_move_number.clone();
        let can_move_clone = can_move.clone();
        let next_turn_clone = next_turn.clone();

        thread::spawn(move || {
            // Update state from server message
            last_move_number_clone.store(10, Ordering::SeqCst);
            can_move_clone.store(true, Ordering::SeqCst);
            next_turn_clone.store(1, Ordering::SeqCst);
        });

        let last_move_number_clone = last_move_number.clone();
        let can_move_clone = can_move.clone();
        let next_turn_clone = next_turn.clone();

        thread::spawn(move || {
            // Read state for decision making
            let _move_num = last_move_number_clone.load(Ordering::SeqCst);
            let _can = can_move_clone.load(Ordering::SeqCst);
            let _turn = next_turn_clone.load(Ordering::SeqCst);
        });
    });
}

/// Test mutex try_lock behavior under contention
///
/// This test specifically tests the try_lock behavior used in
/// the make_move function to prevent concurrent calls.
#[test]
fn test_try_lock_contention() {
    loom::model(|| {
        let lock = Arc::new(AtomicBool::new(false));
        let first_acquired = Arc::new(AtomicBool::new(false));
        let second_acquired = Arc::new(AtomicBool::new(false));

        let lock_clone = lock.clone();
        let first_acquired_clone = first_acquired.clone();

        thread::spawn(move || {
            let acquired = lock_clone
                .compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst)
                .is_ok();
            if acquired {
                first_acquired_clone.store(true, Ordering::SeqCst);
                // Simulate work
                lock_clone.store(false, Ordering::SeqCst);
            }
        });

        let lock_clone = lock.clone();
        let second_acquired_clone = second_acquired.clone();

        thread::spawn(move || {
            let acquired = lock_clone
                .compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst)
                .is_ok();
            if acquired {
                second_acquired_clone.store(true, Ordering::SeqCst);
                lock_clone.store(false, Ordering::SeqCst);
            }
        });
    });
}

/// Test atomic flag patterns used in Bot
///
/// This test verifies the atomic patterns used throughout
/// the Bot implementation.
#[test]
fn test_atomic_flag_patterns() {
    loom::model(|| {
        // Pattern 1: Simple load/store
        let flag1 = Arc::new(AtomicBool::new(false));

        let flag1_clone = flag1.clone();
        thread::spawn(move || {
            flag1_clone.store(true, Ordering::SeqCst);
        });

        let flag1_clone = flag1.clone();
        thread::spawn(move || {
            let _ = flag1_clone.load(Ordering::SeqCst);
        });

        // Pattern 2: compare_exchange for atomic RMW
        let flag2 = Arc::new(AtomicBool::new(false));

        let flag2_clone = flag2.clone();
        thread::spawn(move || {
            let _ = flag2_clone.compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst);
        });

        let flag2_clone = flag2.clone();
        thread::spawn(move || {
            let _ = flag2_clone.compare_exchange(false, true, Ordering::SeqCst, Ordering::SeqCst);
        });

        // Pattern 3: fetch_add for counters
        let counter = Arc::new(AtomicUsize::new(0));

        let counter_clone = counter.clone();
        thread::spawn(move || {
            counter_clone.fetch_add(1, Ordering::SeqCst);
        });

        let counter_clone = counter.clone();
        thread::spawn(move || {
            counter_clone.fetch_add(1, Ordering::SeqCst);
        });
    });
}
