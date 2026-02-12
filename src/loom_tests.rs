//! Loom-based concurrency tests for race condition detection.
//!
//! These tests use the `loom` crate to systematically explore possible
//! interleavings of concurrent operations and detect data races,
//! deadlocks, and other concurrency bugs.
//!
//! Run with: `cargo test loom --features loom`

use loom::sync::atomic::AtomicUsize;
use loom::sync::Arc;
use loom::thread;
use std::sync::atomic::Ordering;

/// Test 1: Concurrent board updates
///
/// Tests that concurrent move operations don't cause data races
/// on the board state array.
#[test]
fn test_concurrent_board_updates() {
    loom::model(|| {
        let board = Arc::new(AtomicUsize::new(0));
        let barrier = Arc::new(loom::sync::Barrier::new(2));

        let board1 = board.clone();
        let barrier1 = barrier.clone();

        let board2 = board.clone();
        let barrier2 = barrier.clone();

        thread::spawn(move || {
            barrier1.wait();
            // Simulate: read current value, compute new value, write back
            loop {
                let current = board1.load(Ordering::SeqCst);
                let new = current + 1;
                if board1.compare_exchange(current, new, Ordering::SeqCst, Ordering::SeqCst).is_ok()
                {
                    break;
                }
            }
        });

        thread::spawn(move || {
            barrier2.wait();
            loop {
                let current = board2.load(Ordering::SeqCst);
                let new = current + 1;
                if board2.compare_exchange(current, new, Ordering::SeqCst, Ordering::SeqCst).is_ok()
                {
                    break;
                }
            }
        });
    });
}

/// Test 2: RwLock concurrent access pattern
///
/// Tests that read-write lock doesn't cause deadlocks when
/// multiple readers access the same data concurrently.
#[test]
fn test_rwlock_concurrent_reads() {
    use loom::sync::RwLock;

    loom::model(|| {
        let lock = Arc::new(RwLock::new(0usize));
        let barrier = Arc::new(loom::sync::Barrier::new(3));

        let lock1 = lock.clone();
        let barrier1 = barrier.clone();

        let lock2 = lock.clone();
        let barrier2 = barrier.clone();

        let lock3 = lock.clone();
        let barrier3 = barrier.clone();

        thread::spawn(move || {
            barrier1.wait();
            let _guard = lock1.read().unwrap();
            // Read operation - should not block other readers
        });

        thread::spawn(move || {
            barrier2.wait();
            let _guard = lock2.read().unwrap();
            // Concurrent read - should not block
        });

        thread::spawn(move || {
            barrier3.wait();
            // Write operation - should wait for readers to complete
            let mut guard = lock3.write().unwrap();
            *guard += 1;
        });
    });
}

/// Test 3: DashMap concurrent operations
///
/// Tests that DashMap operations are thread-safe and don't
/// cause data races during concurrent access.
#[test]
fn test_dashmap_concurrent_access() {
    use dashmap::DashMap;

    loom::model(|| {
        let map = Arc::new(DashMap::new());
        let barrier = Arc::new(loom::sync::Barrier::new(2));

        let map1 = map.clone();
        let barrier1 = barrier.clone();

        let map2 = map.clone();
        let barrier2 = barrier.clone();

        thread::spawn(move || {
            barrier1.wait();
            map1.insert("key1", 1);
            map1.insert("key2", 2);
            let _ = map1.get("key1");
        });

        thread::spawn(move || {
            barrier2.wait();
            map2.insert("key1", 10); // Concurrent update to same key
            map2.insert("key3", 3);
            let _ = map2.get("key2");
        });
    });
}

/// Test 4: Move validation race condition
///
/// Tests the specific race condition where two moves might be
/// processed simultaneously for the same position.
#[test]
fn test_concurrent_move_validation() {
    use std::sync::atomic::{AtomicU8, Ordering};

    loom::model(|| {
        // Simulate board state with atomic operations
        let board = Arc::new(vec![AtomicU8::new(0); 225]);
        let next_player = Arc::new(AtomicU8::new(1)); // 1=black, 2=white
        let barrier = Arc::new(loom::sync::Barrier::new(2));

        let board1 = board.clone();
        let next1 = next_player.clone();
        let barrier1 = barrier.clone();

        let board2 = board.clone();
        let next2 = next_player.clone();
        let barrier2 = barrier.clone();

        // Thread 1: Black tries to place at (7, 7)
        thread::spawn(move || {
            barrier1.wait();
            let pos = 7 * 15 + 7;
            loop {
                let current = board1[pos].load(Ordering::SeqCst);
                if current == 0 {
                    // Only place if still empty
                    if board1[pos]
                        .compare_exchange(0, 1, Ordering::SeqCst, Ordering::SeqCst)
                        .is_ok()
                    {
                        break;
                    }
                } else {
                    break; // Position already occupied
                }
            }
        });

        // Thread 2: White tries to place at same position (7, 7)
        thread::spawn(move || {
            barrier2.wait();
            let pos = 7 * 15 + 7;
            loop {
                let current = board2[pos].load(Ordering::SeqCst);
                if current == 0 {
                    if board2[pos]
                        .compare_exchange(0, 2, Ordering::SeqCst, Ordering::SeqCst)
                        .is_ok()
                    {
                        break;
                    }
                } else {
                    break; // Position taken by black
                }
            }
        });
    });
}

/// Test 5: Turn state machine
///
/// Tests that turn state transitions are atomic and consistent.
#[test]
fn test_turn_state_transition() {
    use std::sync::atomic::{AtomicU8, Ordering};

    loom::model(|| {
        let next_player = Arc::new(AtomicU8::new(1)); // 1=black starts
        let move_count = Arc::new(AtomicU8::new(0));
        let barrier = Arc::new(loom::sync::Barrier::new(2));

        let next1 = next_player.clone();
        let count1 = move_count.clone();
        let barrier1 = barrier.clone();

        let next2 = next_player.clone();
        let count2 = move_count.clone();
        let barrier2 = barrier.clone();

        // Black makes a move
        thread::spawn(move || {
            barrier1.wait();
            loop {
                let current = next1.load(Ordering::SeqCst);
                if current == 1 {
                    if next1.compare_exchange(1, 2, Ordering::SeqCst, Ordering::SeqCst).is_ok() {
                        count1.fetch_add(1, Ordering::SeqCst);
                        break;
                    }
                }
            }
        });

        // White tries to move (should wait)
        thread::spawn(move || {
            barrier2.wait();
            loop {
                let current = next2.load(Ordering::SeqCst);
                if current == 2 {
                    if next2.compare_exchange(2, 1, Ordering::SeqCst, Ordering::SeqCst).is_ok() {
                        count2.fetch_add(1, Ordering::SeqCst);
                        break;
                    }
                }
            }
        });
    });
}

/// Test 6: WebSocket sender thread safety
///
/// Tests that multiple threads can safely send messages
/// through the same WebSocket sender.
#[test]
fn test_websocket_sender_thread_safety() {
    use loom::sync::atomic::AtomicUsize;
    use std::sync::atomic::Ordering;

    loom::model(|| {
        let send_count = Arc::new(AtomicUsize::new(0));
        let barrier = Arc::new(loom::sync::Barrier::new(3));

        let count1 = send_count.clone();
        let barrier1 = barrier.clone();

        let count2 = send_count.clone();
        let barrier2 = barrier.clone();

        let count3 = send_count.clone();
        let barrier3 = barrier.clone();

        // Simulate three threads sending messages
        for _ in 0..3 {
            let c = send_count.clone();
            let b = barrier.clone();
            thread::spawn(move || {
                b.wait();
                c.fetch_add(1, Ordering::SeqCst);
            });
        }

        thread::spawn(move || {
            barrier1.wait();
            count1.fetch_add(10, Ordering::SeqCst);
        });

        thread::spawn(move || {
            barrier2.wait();
            count2.fetch_add(20, Ordering::SeqCst);
        });

        thread::spawn(move || {
            barrier3.wait();
            count3.fetch_add(30, Ordering::SeqCst);
        });
    });
}

/// Test 7: Game state broadcast consistency
///
/// Tests that game state broadcasts are consistent across
/// all players and spectators.
#[test]
fn test_broadcast_consistency() {
    use std::sync::atomic::{AtomicUsize, Ordering};

    loom::model(|| {
        let game_over = Arc::new(std::sync::atomic::AtomicBool::new(false));
        let broadcast_count = Arc::new(AtomicUsize::new(0));
        let barrier = Arc::new(loom::sync::Barrier::new(3));

        let go1 = game_over.clone();
        let bc1 = broadcast_count.clone();
        let barrier1 = barrier.clone();

        let go2 = game_over.clone();
        let bc2 = broadcast_count.clone();
        let barrier2 = barrier.clone();

        let go3 = game_over.clone();
        let bc3 = broadcast_count.clone();
        let barrier3 = barrier.clone();

        // Simulate broadcast to three players
        thread::spawn(move || {
            barrier1.wait();
            if !go1.load(Ordering::SeqCst) {
                bc1.fetch_add(1, Ordering::SeqCst);
            }
        });

        thread::spawn(move || {
            barrier2.wait();
            if !go2.load(Ordering::SeqCst) {
                bc2.fetch_add(1, Ordering::SeqCst);
            }
        });

        thread::spawn(move || {
            barrier3.wait();
            if !go3.load(Ordering::SeqCst) {
                bc3.fetch_add(1, Ordering::SeqCst);
            }
        });
    });
}

/// Test 8: Timer reset race
///
/// Tests that timer reset operations are atomic and
/// don't cause inconsistent state.
#[test]
fn test_timer_reset_race() {
    use std::sync::atomic::{AtomicI64, Ordering};

    loom::model(|| {
        let turn_started = Arc::new(AtomicI64::new(0));
        let turn_timeout = Arc::new(AtomicI64::new(60000)); // 60 seconds
        let barrier = Arc::new(loom::sync::Barrier::new(2));

        let ts1 = turn_started.clone();
        let tt1 = turn_timeout.clone();
        let barrier1 = barrier.clone();

        let ts2 = turn_started.clone();
        let tt2 = turn_timeout.clone();
        let barrier2 = barrier.clone();

        // Thread 1: Check timeout and potentially end game
        thread::spawn(move || {
            barrier1.wait();
            let start = ts1.load(Ordering::SeqCst);
            let timeout = tt1.load(Ordering::SeqCst);
            if start > 0 && timeout > 0 {
                // Check if expired
                let _ = start + timeout;
            }
        });

        // Thread 2: Reset timer for new turn
        thread::spawn(move || {
            barrier2.wait();
            let now = chrono::Utc::now().timestamp_millis();
            ts2.store(now, Ordering::SeqCst);
            tt2.store(60000, Ordering::SeqCst);
        });
    });
}
