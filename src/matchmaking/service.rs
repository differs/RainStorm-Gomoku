//! Matchmaking service implementation
//!
//! Provides the core matchmaking logic for pairing players based on ELO ratings.

use crate::game::Ruleset;
use crate::matchmaking::{
    MatchmakingCommand, MatchmakingConfig, MatchmakingEvent, MatchmakingPlayer, OnlinePlayer,
};
use crate::messages::ServerMessage;
use crate::room_manager::RoomManagerHandle;
use dashmap::DashMap;
use tokio::sync::mpsc;
use tracing::{debug, info, warn};
use uuid::Uuid;

/// Matchmaking service
pub struct MatchmakingService {
    /// Queues grouped by ruleset
    queues: DashMap<Ruleset, Vec<MatchmakingPlayer>>,
    /// Online players
    online_players: DashMap<String, OnlinePlayer>,
    /// Player subscriptions for match events
    subscriptions: DashMap<String, mpsc::UnboundedSender<MatchmakingEvent>>,
    /// Room manager handle
    room_manager: RoomManagerHandle,
    /// Configuration
    config: MatchmakingConfig,
    /// Command receiver
    command_rx: mpsc::UnboundedReceiver<MatchmakingCommand>,
}

impl MatchmakingService {
    /// Create new matchmaking service
    pub fn new(
        config: MatchmakingConfig,
        room_manager: RoomManagerHandle,
    ) -> (Self, mpsc::UnboundedSender<MatchmakingCommand>) {
        let (command_tx, command_rx) = mpsc::unbounded_channel();

        let service = Self {
            queues: DashMap::new(),
            online_players: DashMap::new(),
            subscriptions: DashMap::new(),
            room_manager,
            config,
            command_rx,
        };

        (service, command_tx)
    }

    /// Run the matchmaking service
    pub async fn run(mut self) {
        info!("Matchmaking service started");

        while let Some(cmd) = self.command_rx.recv().await {
            match cmd {
                MatchmakingCommand::Stop => {
                    info!("Matchmaking service received stop command");
                    break;
                },
                _ => {
                    self.handle_command(cmd).await;
                },
            }
        }

        info!("Matchmaking service stopped");
    }

    /// Handle a command
    async fn handle_command(&mut self, cmd: MatchmakingCommand) {
        match cmd {
            MatchmakingCommand::JoinQueue {
                player_id,
                elo,
                public_key,
                country,
                nickname,
                rules,
                tx,
            } => {
                self.handle_join_queue(player_id, elo, public_key, country, nickname, rules, tx)
                    .await;
            },
            MatchmakingCommand::LeaveQueue { player_id, rules } => {
                self.handle_leave_queue(&player_id, &rules).await;
            },
            MatchmakingCommand::SetPlayerOnline { player_id, tx } => {
                self.handle_set_player_online(player_id, tx).await;
            },
            MatchmakingCommand::SetPlayerOffline { player_id } => {
                self.handle_set_player_offline(&player_id).await;
            },
            MatchmakingCommand::Subscribe { player_id, sender } => {
                self.subscriptions.insert(player_id, sender);
            },
            MatchmakingCommand::Unsubscribe { player_id } => {
                self.subscriptions.remove(&player_id);
            },
            MatchmakingCommand::Process => {
                self.process_queue().await;
            },
            MatchmakingCommand::Stop => {
                // Already handled in run loop
            },
        }
    }

    /// Handle player joining queue
    #[allow(clippy::too_many_arguments)]
    async fn handle_join_queue(
        &mut self,
        player_id: String,
        elo: i32,
        public_key: String,
        country: Option<String>,
        nickname: Option<String>,
        rules: Ruleset,
        tx: Option<mpsc::UnboundedSender<ServerMessage>>,
    ) {
        // Use entry API to atomically check and insert
        // This avoids race conditions where a player could be added twice
        let mut queue = match self.queues.entry(rules.clone()) {
            dashmap::Entry::Occupied(entry) => {
                let queue_ref = entry.get();
                // Check if player already in queue
                if queue_ref.iter().any(|p| p.player_id == player_id) {
                    warn!("Player {} already in queue for {:?}", player_id, rules);
                    return;
                }
                entry.into_ref()
            },
            dashmap::Entry::Vacant(entry) => entry.insert(Vec::new()),
        };

        let player = MatchmakingPlayer::new(
            player_id.clone(),
            public_key,
            elo,
            country,
            nickname,
            rules.clone(),
            tx,
        );

        // Add to queue
        queue.push(player);

        info!("Player {} joined queue for {:?}, queue size: {}", player_id, rules, queue.len());

        // Drop the mutable reference before calling process_queue_for_rules
        drop(queue);

        // Try to process match immediately
        self.process_queue_for_rules(&rules).await;
    }

    /// Handle player leaving queue
    async fn handle_leave_queue(&mut self, player_id: &str, rules: &Ruleset) {
        if let Some(mut queue) = self.queues.get_mut(rules) {
            let initial_len = queue.len();
            queue.retain(|p| p.player_id != player_id);
            let removed = initial_len != queue.len();

            if removed {
                info!("Player {} left queue for {:?}", player_id, rules);
            }
        }
    }

    /// Handle player coming online
    async fn handle_set_player_online(
        &mut self,
        player_id: String,
        tx: Option<mpsc::UnboundedSender<ServerMessage>>,
    ) {
        let player = OnlinePlayer { player_id: player_id.clone(), tx, current_room: None };
        self.online_players.insert(player_id.clone(), player);
        debug!("Player {} set online", player_id);
    }

    /// Handle player going offline
    async fn handle_set_player_offline(&mut self, player_id: &str) {
        self.online_players.remove(player_id);

        // Remove from all queues
        for rules in [Ruleset::freestyle(), Ruleset::renju()] {
            if let Some(mut queue) = self.queues.get_mut(&rules) {
                queue.retain(|p| p.player_id != player_id);
            }
        }

        // Remove subscription
        self.subscriptions.remove(player_id);

        info!("Player {} set offline and removed from all queues", player_id);
    }

    /// Process all queues
    async fn process_queue(&mut self) {
        let rules_list: Vec<Ruleset> = self.queues.iter().map(|e| e.key().clone()).collect();
        for rules in rules_list {
            self.process_queue_for_rules(&rules).await;
        }
    }

    /// Process queue for specific rules
    async fn process_queue_for_rules(&mut self, rules: &Ruleset) {
        debug!("[Matchmaking] Processing queue for {:?}", rules);

        let mut matched_pairs = Vec::new();

        // Get mutable reference to queue
        if let Some(mut queue) = self.queues.get_mut(rules) {
            debug!("[Matchmaking] Queue size for {:?}: {}", rules, queue.len());

            if queue.len() < 2 {
                debug!("[Matchmaking] Not enough players in queue (need 2, have {})", queue.len());
                return;
            }

            // Sort by join time
            queue.sort_by(|a, b| a.joined_at.cmp(&b.joined_at));

            debug!("[Matchmaking] Players in queue:");
            for (i, p) in queue.iter().enumerate() {
                debug!("  [{}] {} (ELO: {}, waiting {}s)", i, p.player_id, p.elo, p.wait_seconds());
            }

            // Track matched players
            let mut matched_indices = std::collections::HashSet::new();

            // Try to find matches for each player
            for i in 0..queue.len() {
                if matched_indices.contains(&i) {
                    continue;
                }

                let player1 = &queue[i];
                let wait_seconds = player1.wait_seconds();
                let elo_threshold = self.config.calculate_elo_threshold(wait_seconds);

                // Find best match
                let mut best_match: Option<usize> = None;
                let mut best_elo_diff = elo_threshold;

                for j in (i + 1)..queue.len() {
                    if matched_indices.contains(&j) {
                        continue;
                    }

                    let player2 = &queue[j];
                    let elo_diff = (player1.elo - player2.elo).abs();

                    if elo_diff <= elo_threshold && elo_diff <= best_elo_diff {
                        best_elo_diff = elo_diff;
                        best_match = Some(j);

                        if elo_diff == 0 {
                            break;
                        }
                    }
                }

                // Record matched pair
                if let Some(j) = best_match {
                    debug!(
                        "[Matchmaking] Match found: {} (ELO {}) vs {} (ELO {}, diff: {})",
                        player1.player_id,
                        player1.elo,
                        queue[j].player_id,
                        queue[j].elo,
                        best_elo_diff
                    );

                    matched_indices.insert(i);
                    matched_indices.insert(j);

                    let player1_clone = queue[i].clone();
                    let player2_clone = queue[j].clone();

                    matched_pairs.push((player1_clone, player2_clone));
                } else {
                    debug!(
                        "[Matchmaking] No match found for player {} (ELO {}), threshold: {}",
                        player1.player_id, player1.elo, elo_threshold
                    );
                }
            }

            // Remove matched players (reverse order)
            let mut indices: Vec<usize> = matched_indices.into_iter().collect();
            indices.sort_by(|a, b| b.cmp(a));
            for idx in indices {
                queue.remove(idx);
            }
        }

        // Create rooms for matches
        for (player1, player2) in matched_pairs {
            self.create_room_for_match(player1, player2, rules.clone()).await;
        }
    }

    /// Create room for matched players
    async fn create_room_for_match(
        &mut self,
        player1: MatchmakingPlayer,
        player2: MatchmakingPlayer,
        rules: Ruleset,
    ) {
        let room_id = Uuid::new_v4().to_string();

        info!(
            "[MatchFound] Creating room {} for players {} (ELO {}) vs {} (ELO {})",
            room_id, player1.player_id, player1.elo, player2.player_id, player2.elo
        );

        let result = self
            .room_manager
            .create_room(
                room_id.clone(),
                rules.clone(),
                player1.player_id.clone(),
                player1.public_key.clone(),
                player1.elo,
                player1.country.clone(),
                player1.nickname.clone(),
                player2.player_id.clone(),
                player2.public_key.clone(),
                player2.elo,
                player2.country.clone(),
                player2.nickname.clone(),
            )
            .await;

        match result {
            Ok(_room_handle) => {
                // Update online players' current room
                if let Some(mut p) = self.online_players.get_mut(&player1.player_id) {
                    p.current_room = Some(room_id.clone());
                }
                if let Some(mut p) = self.online_players.get_mut(&player2.player_id) {
                    p.current_room = Some(room_id.clone());
                }

                // Send match found event
                let event = MatchmakingEvent::MatchFound {
                    player1_id: player1.player_id.clone(),
                    player1_public_key: player1.public_key,
                    player1_elo: player1.elo,
                    player1_country: player1.country.clone(),
                    player1_nickname: player1.nickname.clone(),
                    player1_tx: player1.tx.clone(),
                    player2_id: player2.player_id.clone(),
                    player2_public_key: player2.public_key,
                    player2_elo: player2.elo,
                    player2_country: player2.country.clone(),
                    player2_nickname: player2.nickname.clone(),
                    player2_tx: player2.tx.clone(),
                    rules: rules.as_str().to_string(),
                    room_id: room_id.clone(),
                    room_handle: _room_handle.clone(),
                };

                self.notify_match_found(&event).await;

                info!(
                    "Match created in room {} ({} vs {})",
                    room_id, player1.player_id, player2.player_id
                );
            },
            Err(e) => {
                warn!("Failed to create room for match: {}", e);
            },
        }
    }

    /// Notify subscribers of match found
    async fn notify_match_found(&self, event: &MatchmakingEvent) {
        let MatchmakingEvent::MatchFound { player1_id, player2_id, .. } = event;

        // Notify player 1
        if let Some(sub) = self.subscriptions.get(player1_id) {
            let _ = sub.send(event.clone());
        }

        // Notify player 2
        if let Some(sub) = self.subscriptions.get(player2_id) {
            let _ = sub.send(event.clone());
        }
    }

    /// Get queue size for specific rules
    pub fn get_queue_size(&self, rules: &Ruleset) -> usize {
        self.queues.get(rules).map(|q| q.len()).unwrap_or(0)
    }

    /// Get total queue size across all rules
    pub fn get_total_queue_size(&self) -> usize {
        self.queues.iter().map(|e| e.len()).sum()
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_matchmaking_config_default() {
        let config = MatchmakingConfig::default();
        assert_eq!(config.max_wait_seconds, 60);
        assert_eq!(config.max_elo_diff, 500);
        assert_eq!(config.queue_check_interval_ms, 500);
    }

    #[test]
    fn test_calculate_elo_threshold() {
        let config = MatchmakingConfig::default();

        // 0 seconds wait
        assert_eq!(config.calculate_elo_threshold(0), 100);

        // 10 seconds, should increase by 100
        assert_eq!(config.calculate_elo_threshold(10), 200);

        // Exceeds max tolerance
        assert_eq!(config.calculate_elo_threshold(100), 500);
    }
}
