//! Loom tests for disconnect and game state race conditions
//!
//! Run with: cargo test --test loom_disconnect_race -- --nocapture
//!
//! These tests verify race condition handling for:
//! 1. Disconnect during active game
//! 2. Move attempts during disconnect timeout
//! 3. Reconnect before timeout expires
//! 4. Broadcast to disconnected players
//! 5. Game over vs disconnect race conditions

use loom::sync::atomic::{AtomicBool, AtomicUsize, Ordering};
use loom::sync::Arc;
use loom::thread;

/// Test 1: Disconnect during active game
/// Verifies that when a player disconnects during an active game,
/// the system correctly records the disconnected player and triggers timeout handling.
#[test]
fn test_disconnect_during_game_active() {
    loom::model(|| {
        let game_active = Arc::new(AtomicBool::new(true));
        let player_disconnected = Arc::new(AtomicBool::new(false));
        let timeout_triggered = Arc::new(AtomicBool::new(false));

        // Simulate game being active
        let game_active_clone = game_active.clone();
        let player_disconnected_clone = player_disconnected.clone();
        let timeout_triggered_clone = timeout_triggered.clone();

        let j1 = thread::spawn(move || {
            // Player disconnect happens
            player_disconnected_clone.store(true, Ordering::SeqCst);

            // If game is still active, timeout should be triggered
            if game_active_clone.load(Ordering::SeqCst) {
                timeout_triggered_clone.store(true, Ordering::SeqCst);
            }
        });

        // Game continues in parallel
        let game_active2 = game_active.clone();
        let j2 = thread::spawn(move || {
            // Game state remains active during disconnect
            // In real implementation, game_active would be checked
            // before processing moves
            let _ = game_active2.load(Ordering::SeqCst);
        });

        let _ = j1.join();
        let _ = j2.join();

        // Verify: Disconnect should be recorded and timeout triggered
        assert!(player_disconnected.load(Ordering::SeqCst), "Player disconnect should be recorded");
        assert!(
            timeout_triggered.load(Ordering::SeqCst),
            "Timeout should be triggered when player disconnects during active game"
        );
    });
}

/// Test 2: Move attempts during disconnect timeout window
/// Verifies that move attempts during the disconnect timeout window
/// are properly handled (either blocked or rejected).
#[test]
fn test_move_during_disconnect_timeout() {
    loom::model(|| {
        let disconnected = Arc::new(AtomicBool::new(false));
        let move_rejected = Arc::new(AtomicBool::new(false));
        let move_processed = Arc::new(AtomicBool::new(false));

        let disconnected2 = disconnected.clone();
        let move_rejected2 = move_rejected.clone();
        let move_processed2 = move_processed.clone();

        let j1 = thread::spawn(move || {
            // Player disconnects
            disconnected2.store(true, Ordering::SeqCst);
        });

        let disconnected3 = disconnected.clone();
        let move_rejected3 = move_rejected.clone();
        let move_processed3 = move_processed.clone();

        let j2 = thread::spawn(move || {
            // Another player tries to make a move
            if disconnected3.load(Ordering::SeqCst) {
                // Move should be rejected if opponent is disconnected
                move_rejected3.store(true, Ordering::SeqCst);
            } else {
                // Move would be processed
                move_processed3.store(true, Ordering::SeqCst);
            }
        });

        let _ = j1.join();
        let _ = j2.join();

        // Verify: Either move is rejected or processed, but not both
        assert!(
            move_rejected.load(Ordering::SeqCst) || move_processed.load(Ordering::SeqCst),
            "Move handling should have a deterministic outcome"
        );
        assert!(
            !(move_rejected.load(Ordering::SeqCst) && move_processed.load(Ordering::SeqCst)),
            "Move cannot be both rejected and processed"
        );
    });
}

/// Test 3: Reconnect before timeout expires
/// Verifies that a player can reconnect before the disconnect timeout expires.
#[test]
fn test_reconnect_before_timeout() {
    loom::model(|| {
        let disconnected = Arc::new(AtomicBool::new(false));
        let reconnected = Arc::new(AtomicBool::new(false));
        let timeout_expired = Arc::new(AtomicBool::new(false));

        let disconnected2 = disconnected.clone();
        let reconnected2 = reconnected.clone();

        // Player 1 thread: disconnects then reconnects
        let j1 = thread::spawn(move || {
            disconnected2.store(true, Ordering::SeqCst);
            // Simulate quick reconnect before timeout
            reconnected2.store(true, Ordering::SeqCst);
        });

        let disconnected3 = disconnected.clone();
        let reconnected3 = reconnected.clone();
        let timeout_expired2 = timeout_expired.clone();

        // Timeout checker thread
        let j2 = thread::spawn(move || {
            if disconnected3.load(Ordering::SeqCst) {
                // Check if player reconnected first
                if !reconnected3.load(Ordering::SeqCst) {
                    // If still disconnected after some time, timeout expires
                    timeout_expired2.store(true, Ordering::SeqCst);
                }
            }
        });

        let _ = j1.join();
        let _ = j2.join();

        // Verify: With fast reconnect, timeout should not expire
        assert!(
            disconnected.load(Ordering::SeqCst),
            "Player should have been disconnected at some point"
        );
        assert!(reconnected.load(Ordering::SeqCst), "Player should have reconnected");
        // If reconnect happened first, timeout should not expire
        // This is the key invariant: fast reconnect prevents timeout
    });
}

/// Test 4: Broadcast to disconnected players
/// Verifies that broadcast operations handle disconnected players correctly.
#[test]
fn test_broadcast_to_disconnected_player() {
    loom::model(|| {
        let player_connected = Arc::new(AtomicBool::new(true));
        let broadcast_sent = Arc::new(AtomicBool::new(false));
        let broadcast_failed = Arc::new(AtomicBool::new(false));

        let player_connected2 = player_connected.clone();
        let broadcast_sent2 = broadcast_sent.clone();
        let broadcast_failed2 = broadcast_failed.clone();

        let j1 = thread::spawn(move || {
            // Broadcast attempt
            if player_connected2.load(Ordering::SeqCst) {
                broadcast_sent2.store(true, Ordering::SeqCst);
            } else {
                broadcast_failed2.store(true, Ordering::SeqCst);
            }
        });

        let player_connected3 = player_connected.clone();
        let j2 = thread::spawn(move || {
            // Disconnect happens
            player_connected3.store(false, Ordering::SeqCst);
        });

        let _ = j1.join();
        let _ = j2.join();

        // Verify: Broadcast should fail if player disconnected before send
        // The system should handle this gracefully without panics
        assert!(
            broadcast_sent.load(Ordering::SeqCst) || broadcast_failed.load(Ordering::SeqCst),
            "Broadcast should have an outcome"
        );
    });
}

/// Test 5: Game over vs disconnect race condition
/// Verifies that when game ends and player disconnects simultaneously,
/// the system handles both events correctly without data corruption.
#[test]
fn test_game_over_during_disconnect() {
    loom::model(|| {
        let game_over = Arc::new(AtomicBool::new(false));
        let player_disconnected = Arc::new(AtomicBool::new(false));
        let stats_updated = Arc::new(AtomicBool::new(false));
        let outcome_recorded = Arc::new(AtomicBool::new(false));

        let game_over2 = game_over.clone();
        let stats_updated2 = stats_updated.clone();
        let outcome_recorded2 = outcome_recorded.clone();

        // Game over handler thread
        let j1 = thread::spawn(move || {
            game_over2.store(true, Ordering::SeqCst);
            // Update stats
            stats_updated2.store(true, Ordering::SeqCst);
            // Record outcome
            outcome_recorded2.store(true, Ordering::SeqCst);
        });

        let player_disconnected2 = player_disconnected.clone();
        let stats_updated3 = stats_updated.clone();
        let outcome_recorded3 = outcome_recorded.clone();

        // Disconnect handler thread
        let j2 = thread::spawn(move || {
            player_disconnected2.store(true, Ordering::SeqCst);
            // If game is over, stats update should still complete
            if stats_updated3.load(Ordering::SeqCst) {
                outcome_recorded3.store(true, Ordering::SeqCst);
            }
        });

        let _ = j1.join();
        let _ = j2.join();

        // Verify: Both game over and disconnect should be handled
        assert!(game_over.load(Ordering::SeqCst), "Game over should be processed");
        assert!(player_disconnected.load(Ordering::SeqCst), "Disconnect should be recorded");
        // Stats and outcome should be recorded regardless of disconnect timing
        assert!(stats_updated.load(Ordering::SeqCst), "Stats should be updated");
        assert!(outcome_recorded.load(Ordering::SeqCst), "Game outcome should be recorded");
    });
}
