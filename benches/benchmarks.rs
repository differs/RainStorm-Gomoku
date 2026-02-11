//! Performance benchmarks for core game logic
//!
//! Run with: cargo bench
//!
//! Benchmarks cover:
//! - ELO calculation performance
//! - Win detection algorithms
//! - Board state operations
//! - Message serialization

use criterion::{black_box, criterion_group, criterion_main, Criterion};
use std::time::Duration;

/// ELO Calculation Benchmarks
fn elo_benchmarks(c: &mut Criterion) {
    c.bench_function("elo_expected_score_1000_vs_1000", |b| {
        b.iter(|| rainstorm::EloCalculator::expected_score(black_box(1000.0), black_box(1000.0)))
    });

    c.bench_function("elo_expected_score_1500_vs_1000", |b| {
        b.iter(|| rainstorm::EloCalculator::expected_score(black_box(1500.0), black_box(1000.0)))
    });

    c.bench_function("elo_calculate_new_ratings", |b| {
        b.iter(|| {
            rainstorm::EloCalculator::calculate_new_ratings(
                black_box(1000.0),
                black_box(1000.0),
                black_box(1.0),
                black_box(0.0),
            )
        })
    });

    c.bench_function("elo_calculate_with_ad_bonus", |b| {
        b.iter(|| {
            rainstorm::EloCalculator::calculate_with_ad_bonus(
                black_box(1000i32),
                black_box(1000i32),
                black_box(false),
                black_box(2.0),
                black_box(0.5),
            )
        })
    });

    c.bench_function("elo_get_rank", |b| {
        b.iter(|| rainstorm::EloCalculator::get_rank(black_box(1500)))
    });
}

/// Game Board Benchmarks
fn board_benchmarks(c: &mut Criterion) {
    c.bench_function("board_new", |b| {
        b.iter(|| {
            let board = rainstorm::game::Board::new();
            black_box(board);
        })
    });

    c.bench_function("board_make_move_center", |b| {
        b.iter(|| {
            let mut board = rainstorm::game::Board::new();
            let _ = board.make_move(7, 7, 1);
            black_box(board);
        })
    });

    c.bench_function("board_check_winner_no_win", |b| {
        b.iter(|| {
            let board = black_box(create_empty_board());
            black_box(board.check_winner());
        })
    });

    c.bench_function("board_check_winner_with_win", |b| {
        b.iter(|| {
            let board = black_box(create_win_board());
            black_box(board.check_winner());
        })
    });

    c.bench_function("board_clone", |b| {
        b.iter(|| {
            let board = black_box(create_win_board());
            black_box(board.clone());
        })
    });
}

/// Serialization Benchmarks
fn serialization_benchmarks(c: &mut Criterion) {
    use rainstorm::messages::{ClientMessage, ServerMessage};

    c.bench_function("serialize_client_handshake", |b| {
        let msg = ClientMessage::Handshake {
            public_key: "abcdef1234567890".to_string(),
            timestamp: 1234567890,
        };
        b.iter(|| serde_json::to_string(&black_box(&msg)))
    });

    c.bench_function("deserialize_client_handshake", |b| {
        let json = r#"{"type":"handshake","public_key":"abcdef1234567890","timestamp":1234567890}"#;
        b.iter(|| serde_json::from_str::<ClientMessage>(black_box(json)))
    });

    c.bench_function("serialize_server_handshake_ok", |b| {
        let msg = ServerMessage::HandshakeOk {
            server_public_key: "server_pub_key_here".to_string(),
            your_id: "player_123".to_string(),
            your_elo: 1500,
        };
        b.iter(|| serde_json::to_string(&black_box(&msg)))
    });

    c.bench_function("serialize_game_state", |b| {
        let msg = ServerMessage::GameState {
            room_id: "room_abc".to_string(),
            board: vec![0u8; 225],
            next_player: 1,
            last_move: Some((7, 7)),
            move_number: 50,
            player_black: "black_player".to_string(),
            player_white: "white_player".to_string(),
            black_elo: 1500,
            white_elo: 1450,
            game_over: false,
            winner: None,
        };
        b.iter(|| serde_json::to_string(&black_box(&msg)))
    });
}

/// Hashing Benchmarks
fn hashing_benchmarks(c: &mut Criterion) {
    use fxhash::hash64;

    c.bench_function("hash64_short_string", |b| {
        b.iter(|| {
            let s = black_box("player_id_12345");
            black_box(hash64(s))
        })
    });

    c.bench_function("hash64_long_string", |b| {
        b.iter(|| {
            let s =
                black_box("a_very_long_player_identifier_that_might_be_a_public_key_hex_string");
            black_box(hash64(s))
        })
    });
}

/// Player Registry Benchmarks
fn player_registry_benchmarks(c: &mut Criterion) {
    use rainstorm::state::{create_player_hot_registry, PlayerHotData};
    use tokio::sync::mpsc;

    c.bench_function("create_player_registry", |b| {
        b.iter(|| {
            let registry = create_player_hot_registry();
            black_box(registry);
        })
    });

    c.bench_function("insert_player", |b| {
        b.iter(|| {
            let registry = create_player_hot_registry();
            let (tx, _) = mpsc::unbounded_channel();
            let player = PlayerHotData {
                id: "player_bench".to_string(),
                elo: 1500,
                public_key: "pk_bench".to_string(),
                country: Some("US".to_string()),
                nickname: None,
                current_room: None,
                ws_tx: tx,
            };
            black_box(registry[0].insert("player_bench".to_string(), player));
        })
    });

    c.bench_function("get_player", |b| {
        let registry = create_player_hot_registry();
        let (tx, _) = mpsc::unbounded_channel();
        registry[0].insert(
            "player_bench".to_string(),
            PlayerHotData {
                id: "player_bench".to_string(),
                elo: 1500,
                public_key: "pk_bench".to_string(),
                country: Some("US".to_string()),
                nickname: None,
                current_room: None,
                ws_tx: tx,
            },
        );

        b.iter(|| {
            black_box(registry[0].get("player_bench"));
        })
    });
}

/// Helper functions for creating test data
fn create_empty_board() -> rainstorm::game::Board {
    rainstorm::game::Board::new()
}

fn create_win_board() -> rainstorm::game::Board {
    let mut board = rainstorm::game::Board::new();
    // Create a horizontal winning line
    for i in 3..=7 {
        let _ = board.make_move(i, 7, 1);
    }
    board
}

// Message benchmark groups
criterion_group!(
    name = elo;
    config = Criterion::default()
        .measurement_time(Duration::from_secs(2))
        .sample_size(100)
        .warm_up_time(Duration::from_millis(500));
    targets = elo_benchmarks
);

criterion_group!(
    name = board;
    config = Criterion::default()
        .measurement_time(Duration::from_secs(2))
        .sample_size(100)
        .warm_up_time(Duration::from_millis(500));
    targets = board_benchmarks
);

criterion_group!(
    name = serialization;
    config = Criterion::default()
        .measurement_time(Duration::from_secs(1))
        .sample_size(50);
    targets = serialization_benchmarks
);

criterion_group!(
    name = hashing;
    config = Criterion::default()
        .measurement_time(Duration::from_secs(1))
        .sample_size(100);
    targets = hashing_benchmarks
);

criterion_group!(
    name = registry;
    config = Criterion::default()
        .measurement_time(Duration::from_secs(1))
        .sample_size(100);
    targets = player_registry_benchmarks
);

criterion_main!(elo, board, serialization, hashing, registry);
