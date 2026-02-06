//! Game room management
//!
//! This module provides room-based game management including:
//! - Room creation and player joining
//! - Move validation and game state updates
//! - Spectator support
//! - Room cleanup and timeout handling

/// Room service implementation for handling game room logic
pub mod service;

pub use service::{
    RoomCommand, RoomConfig, RoomDetailInfo, RoomHandle, RoomRegistry, RoomService, RoomState,
};
