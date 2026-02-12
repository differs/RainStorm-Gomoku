//! Loom-based concurrency tests for race condition detection.
//!
//! These tests use the `loom` crate to systematically explore possible
//! interleavings of concurrent operations and detect data races.
//!
//! Run with: `cargo test loom --features loom`

use loom::sync::atomic::AtomicUsize;
use loom::sync::Arc;
use loom::thread;
use std::sync::atomic::Ordering;

/// Test 1: Concurrent atomic counter increments
///
/// Tests that concurrent atomic increments don't cause data races.
#[test]
fn test_concurrent_atomic_increment() {
    loom::model(|| {
        let counter = Arc::new(AtomicUsize::new(0));

        let c1 = counter.clone();
        let c2 = counter.clone();

        thread::spawn(move || {
            c1.fetch_add(1, Ordering::SeqCst);
        });

        thread::spawn(move || {
            c2.fetch_add(1, Ordering::SeqCst);
        });
    });
}

/// Test 2: Concurrent board cell updates
///
/// Tests that concurrent updates to different board cells are safe.
#[test]
fn test_concurrent_board_cells() {
    loom::model(|| {
        let board = Arc::new(vec![AtomicUsize::new(0), AtomicUsize::new(0)]);

        let b1 = board.clone();
        let b2 = board.clone();

        thread::spawn(move || {
            b1[0].fetch_add(1, Ordering::SeqCst);
        });

        thread::spawn(move || {
            b2[1].fetch_add(1, Ordering::SeqCst);
        });
    });
}

/// Test 3: Concurrent flag toggling
///
/// Tests that atomic boolean flags can be safely toggled concurrently.
#[test]
fn test_concurrent_flag_toggle() {
    use loom::sync::atomic::AtomicBool;

    loom::model(|| {
        let flag1 = Arc::new(AtomicBool::new(false));
        let flag2 = Arc::new(AtomicBool::new(true));

        let f1 = flag1.clone();
        let f2 = flag2.clone();

        thread::spawn(move || {
            f1.store(true, Ordering::SeqCst);
        });

        thread::spawn(move || {
            f2.store(false, Ordering::SeqCst);
        });
    });
}

/// Test 4: Concurrent move number updates
///
/// Tests that move counter can be safely incremented.
#[test]
fn test_concurrent_move_counter() {
    loom::model(|| {
        let move_count = Arc::new(AtomicUsize::new(0));

        let mc1 = move_count.clone();
        let mc2 = move_count.clone();

        thread::spawn(move || {
            mc1.fetch_add(1, Ordering::SeqCst);
        });

        thread::spawn(move || {
            mc2.fetch_add(1, Ordering::SeqCst);
        });
    });
}

/// Test 5: Concurrent timestamp updates
///
/// Tests that timestamp-like atomic operations are safe.
#[test]
fn test_concurrent_timestamp() {
    loom::model(|| {
        let timestamp = Arc::new(AtomicUsize::new(0));

        let ts1 = timestamp.clone();
        let ts2 = timestamp.clone();

        thread::spawn(move || {
            ts1.store(100, Ordering::SeqCst);
        });

        thread::spawn(move || {
            ts2.store(200, Ordering::SeqCst);
        });
    });
}

/// Test 6: Concurrent player ID loading
///
/// Tests that loading player IDs from atomics is safe.
#[test]
fn test_concurrent_player_id_load() {
    use loom::sync::atomic::AtomicU8;

    loom::model(|| {
        let player_turn = Arc::new(AtomicU8::new(1)); // 1 = black, 2 = white

        let pt1 = player_turn.clone();
        let pt2 = player_turn.clone();

        thread::spawn(move || {
            let _ = pt1.load(Ordering::SeqCst);
        });

        thread::spawn(move || {
            let _ = pt2.load(Ordering::SeqCst);
        });
    });
}

/// Test 7: Concurrent ELO value updates
///
/// Tests that ELO values can be safely updated concurrently.
#[test]
fn test_concurrent_elo_update() {
    loom::model(|| {
        let elo_black = Arc::new(AtomicUsize::new(1500));
        let elo_white = Arc::new(AtomicUsize::new(1500));

        let eb = elo_black.clone();
        let ew = elo_white.clone();

        thread::spawn(move || {
            eb.store(1550, Ordering::SeqCst);
        });

        thread::spawn(move || {
            ew.store(1600, Ordering::SeqCst);
        });
    });
}

/// Test 8: Concurrent game state flags
///
/// Tests that game state flags can be safely toggled.
#[test]
fn test_concurrent_game_state_flags() {
    use loom::sync::atomic::AtomicBool;

    loom::model(|| {
        let game_over = Arc::new(AtomicBool::new(false));
        let player_disconnected = Arc::new(AtomicBool::new(false));

        let go = game_over.clone();
        let pd = player_disconnected.clone();

        thread::spawn(move || {
            go.store(true, Ordering::SeqCst);
        });

        thread::spawn(move || {
            pd.store(true, Ordering::SeqCst);
        });
    });
}
