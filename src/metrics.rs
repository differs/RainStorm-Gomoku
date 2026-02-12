//! Metrics collection and reporting for the Rainstorm Gomoku server.
//!
//! This module provides metrics tracking for server performance monitoring,
//! including connection counts, game statistics, ELO tracking, and message latency.

use std::sync::Arc;
use std::time::Instant;
use tokio::sync::Mutex;

/// Server metrics container tracking all performance indicators.
///
/// This struct holds atomic counters and gauges for monitoring server health
/// and performance. All fields are wrapped in `Arc<Mutex<T>>` for thread-safe
/// concurrent access from multiple async tasks.
#[derive(Clone)]
pub struct Metrics {
    /// Number of currently active WebSocket connections
    pub active_connections: Arc<Mutex<u32>>,
    /// Total number of WebSocket connections since server start
    pub total_connections: Arc<Mutex<u64>>,
    /// Number of currently active games in progress
    pub active_games: Arc<Mutex<u32>>,
    /// Total number of completed games since server start
    pub completed_games: Arc<Mutex<u64>>,
    /// Total games won by black player
    pub games_black_wins: Arc<Mutex<u64>>,
    /// Total games won by white player
    pub games_white_wins: Arc<Mutex<u64>>,
    /// Total games that ended in a draw
    pub games_draws: Arc<Mutex<u64>>,
    /// Total WebSocket messages sent to clients
    pub messages_sent: Arc<Mutex<u64>>,
    /// Total WebSocket messages received from clients
    pub messages_received: Arc<Mutex<u64>>,
    /// Sum of all message latencies in seconds
    pub message_latency_sum: Arc<Mutex<f64>>,
    /// Count of latency measurements for calculating average
    pub message_latency_count: Arc<Mutex<u64>>,
    /// Running average ELO of black players
    pub elo_black_avg: Arc<Mutex<f64>>,
    /// Count of black player ELO measurements
    pub elo_black_count: Arc<Mutex<u64>>,
    /// Running average ELO of white players
    pub elo_white_avg: Arc<Mutex<f64>>,
    /// Count of white player ELO measurements
    pub elo_white_count: Arc<Mutex<u64>>,
    /// Sum of all game durations in seconds
    pub game_duration_sum: Arc<Mutex<f64>>,
    /// Count of completed games for calculating average duration
    pub game_duration_count: Arc<Mutex<u64>>,
    /// Sum of all move counts across games
    pub move_count_sum: Arc<Mutex<u64>>,
    /// Count of games with move data
    pub move_count_games: Arc<Mutex<u64>>,
    /// Server start time for calculating uptime
    pub start_time: Instant,
}

/// Shared reference to metrics with clone capability.
///
/// This wrapper allows the metrics to be easily shared across multiple
/// components of the server while maintaining thread safety.
#[derive(Clone)]
pub struct SharedMetrics(pub Arc<Metrics>);

impl SharedMetrics {
    /// Creates a new metrics instance and returns both the shared wrapper and the owned Metrics.
    ///
    /// Returns a tuple of `(SharedMetrics, Metrics)` where the `SharedMetrics` can be
    /// cloned and distributed to different components, and the owned `Metrics` can
    /// be used for reporting or persisting metrics data.
    pub fn new() -> (Self, Metrics) {
        let metrics = Metrics {
            active_connections: Arc::new(Mutex::new(0)),
            total_connections: Arc::new(Mutex::new(0)),
            active_games: Arc::new(Mutex::new(0)),
            completed_games: Arc::new(Mutex::new(0)),
            games_black_wins: Arc::new(Mutex::new(0)),
            games_white_wins: Arc::new(Mutex::new(0)),
            games_draws: Arc::new(Mutex::new(0)),
            messages_sent: Arc::new(Mutex::new(0)),
            messages_received: Arc::new(Mutex::new(0)),
            message_latency_sum: Arc::new(Mutex::new(0.0)),
            message_latency_count: Arc::new(Mutex::new(0)),
            elo_black_avg: Arc::new(Mutex::new(0.0)),
            elo_black_count: Arc::new(Mutex::new(0)),
            elo_white_avg: Arc::new(Mutex::new(0.0)),
            elo_white_count: Arc::new(Mutex::new(0)),
            game_duration_sum: Arc::new(Mutex::new(0.0)),
            game_duration_count: Arc::new(Mutex::new(0)),
            move_count_sum: Arc::new(Mutex::new(0)),
            move_count_games: Arc::new(Mutex::new(0)),
            start_time: Instant::now(),
        };

        (SharedMetrics(Arc::new(metrics.clone())), metrics)
    }

    /// Increments the active connections counter by one.
    ///
    /// Called when a new WebSocket connection is established.
    pub async fn inc_active_connections(&self) {
        let mut val = self.0.active_connections.lock().await;
        *val += 1;
    }

    /// Decrements the active connections counter by one.
    ///
    /// Called when a WebSocket connection is closed.
    pub async fn dec_active_connections(&self) {
        let mut val = self.0.active_connections.lock().await;
        *val -= 1;
    }

    /// Increments the total connections counter by one.
    ///
    /// Tracks cumulative connections regardless of current state.
    pub async fn inc_total_connections(&self) {
        let mut val = self.0.total_connections.lock().await;
        *val += 1;
    }

    /// Increments the active games counter by one.
    ///
    /// Called when a new game is started between two players.
    pub async fn inc_active_games(&self) {
        let mut val = self.0.active_games.lock().await;
        *val += 1;
    }

    /// Decrements the active games counter by one.
    ///
    /// Called when a game completes or is terminated.
    pub async fn dec_active_games(&self) {
        let mut val = self.0.active_games.lock().await;
        *val -= 1;
    }

    /// Records a completed game and updates win/draw counters.
    ///
    /// # Arguments
    ///
    /// * `winner` - The winning color: "black", "white", or "draw"
    pub async fn inc_completed_games(&self, winner: &str) {
        let mut completed = self.0.completed_games.lock().await;
        *completed += 1;
        drop(completed);

        match winner {
            "black" => {
                let mut val = self.0.games_black_wins.lock().await;
                *val += 1;
            },
            "white" => {
                let mut val = self.0.games_white_wins.lock().await;
                *val += 1;
            },
            "draw" => {
                let mut val = self.0.games_draws.lock().await;
                *val += 1;
            },
            _ => {},
        }
    }

    /// Increments the messages sent counter by one.
    ///
    /// Tracks messages sent from server to clients.
    pub async fn inc_messages_sent(&self) {
        let mut val = self.0.messages_sent.lock().await;
        *val += 1;
    }

    /// Increments the messages received counter by one.
    ///
    /// Tracks messages received from clients.
    pub async fn inc_messages_received(&self) {
        let mut val = self.0.messages_received.lock().await;
        *val += 1;
    }

    /// Records a message latency measurement.
    ///
    /// # Arguments
    ///
    /// * `latency` - The latency in seconds
    pub async fn record_message_latency(&self, latency: f64) {
        let mut sum = self.0.message_latency_sum.lock().await;
        let mut count = self.0.message_latency_count.lock().await;
        *sum += latency;
        *count += 1;
    }

    /// Records an ELO rating for a player.
    ///
    /// # Arguments
    ///
    /// * `role` - The player role: "black" or "white"
    /// * `elo` - The player's ELO rating
    pub async fn record_elo(&self, role: &str, elo: i32) {
        match role {
            "black" => {
                let sum = *self.0.elo_black_avg.lock().await
                    * *self.0.elo_black_count.lock().await as f64
                    + elo as f64;
                let mut count = self.0.elo_black_count.lock().await;
                *count += 1;
                drop(count);
                let mut avg = self.0.elo_black_avg.lock().await;
                *avg = sum / *self.0.elo_black_count.lock().await as f64;
            },
            "white" => {
                let sum = *self.0.elo_white_avg.lock().await
                    * *self.0.elo_white_count.lock().await as f64
                    + elo as f64;
                let mut count = self.0.elo_white_count.lock().await;
                *count += 1;
                drop(count);
                let mut avg = self.0.elo_white_avg.lock().await;
                *avg = sum / *self.0.elo_white_count.lock().await as f64;
            },
            _ => {},
        }
    }

    /// Records statistics for a completed game.
    ///
    /// # Arguments
    ///
    /// * `duration` - Game duration in seconds
    /// * `moves` - Total number of moves in the game
    pub async fn record_game_completed(&self, duration: f64, moves: u32) {
        let mut duration_sum = self.0.game_duration_sum.lock().await;
        let mut duration_count = self.0.game_duration_count.lock().await;
        *duration_sum += duration;
        *duration_count += 1;

        let mut move_sum = self.0.move_count_sum.lock().await;
        let mut move_games = self.0.move_count_games.lock().await;
        *move_sum += moves as u64;
        *move_games += 1;
    }
}

impl Default for SharedMetrics {
    fn default() -> Self {
        Self::new().0
    }
}

/// Formats metrics into Prometheus-compatible text format.
///
/// # Arguments
///
/// * `metrics` - Reference to the Metrics struct to encode
///
/// Returns a string containing all metrics in Prometheus exposition format.
pub async fn encode_metrics(metrics: &Metrics) -> String {
    let uptime = metrics.start_time.elapsed().as_secs();
    let message_latency_count = *metrics.message_latency_count.lock().await;
    let message_latency_sum = *metrics.message_latency_sum.lock().await;
    let message_latency_avg = if message_latency_count > 0 {
        message_latency_sum / message_latency_count as f64
    } else {
        0.0
    };

    let game_duration_count = *metrics.game_duration_count.lock().await;
    let game_duration_sum = *metrics.game_duration_sum.lock().await;
    let game_duration_avg =
        if game_duration_count > 0 { game_duration_sum / game_duration_count as f64 } else { 0.0 };

    let move_count_games = *metrics.move_count_games.lock().await;
    let move_count_sum = *metrics.move_count_sum.lock().await;
    let move_count_avg =
        if move_count_games > 0 { move_count_sum as f64 / move_count_games as f64 } else { 0.0 };

    format!(
        r#"# HELP rainstorm_active_connections Number of active WebSocket connections
# TYPE rainstorm_active_connections gauge
rainstorm_active_connections {}
# HELP rainstorm_total_connections_total Total number of WebSocket connections since start
# TYPE rainstorm_total_connections_total counter
rainstorm_total_connections_total {}
# HELP rainstorm_active_games Number of active games
# TYPE rainstorm_active_games gauge
rainstorm_active_games {}
# HELP rainstorm_completed_games_total Total number of completed games
# TYPE rainstorm_completed_games_total counter
rainstorm_completed_games_total {}
# HELP rainstorm_games_black_wins_total Total number of games won by black
# TYPE rainstorm_games_black_wins_total counter
rainstorm_games_black_wins_total {}
# HELP rainstorm_games_white_wins_total Total number of games won by white
# TYPE rainstorm_games_white_wins_total counter
rainstorm_games_white_wins_total {}
# HELP rainstorm_games_draws_total Total number of drawn games
# TYPE rainstorm_games_draws_total counter
rainstorm_games_draws_total {}
# HELP rainstorm_messages_sent_total Total number of messages sent
# TYPE rainstorm_messages_sent_total counter
rainstorm_messages_sent_total {}
# HELP rainstorm_messages_received_total Total number of messages received
# TYPE rainstorm_messages_received_total counter
rainstorm_messages_received_total {}
# HELP rainstorm_message_latency_seconds Average message latency in seconds
# TYPE rainstorm_message_latency_seconds gauge
rainstorm_message_latency_seconds {:.6}
# HELP rainstorm_elo_black_average Average ELO of black players
# TYPE rainstorm_elo_black_average gauge
rainstorm_elo_black_average {:.2}
# HELP rainstorm_elo_white_average Average ELO of white players
# TYPE rainstorm_elo_white_average gauge
rainstorm_elo_white_average {:.2}
# HELP rainstorm_game_duration_seconds Average game duration in seconds
# TYPE rainstorm_game_duration_seconds gauge
rainstorm_game_duration_seconds {:.2}
# HELP rainstorm_move_count_average Average number of moves per game
# TYPE rainstorm_move_count_average gauge
rainstorm_move_count_average {:.2}
# HELP rainstorm_uptime_seconds Server uptime in seconds
# TYPE rainstorm_uptime_seconds gauge
rainstorm_uptime_seconds {}
"#,
        *metrics.active_connections.lock().await,
        *metrics.total_connections.lock().await,
        *metrics.active_games.lock().await,
        *metrics.completed_games.lock().await,
        *metrics.games_black_wins.lock().await,
        *metrics.games_white_wins.lock().await,
        *metrics.games_draws.lock().await,
        *metrics.messages_sent.lock().await,
        *metrics.messages_received.lock().await,
        message_latency_avg,
        *metrics.elo_black_avg.lock().await,
        *metrics.elo_white_avg.lock().await,
        game_duration_avg,
        move_count_avg,
        uptime,
    )
}
