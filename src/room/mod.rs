//! Game room management
//!
//! This module provides room-based game management including:
//! - Room creation and player joining
//! - Move validation and game state updates
//! - Spectator support
//! - Room cleanup and timeout handling

/// Room service implementation
pub mod service;
#[cfg(test)]
mod tests;

pub use service::{
    RoomCommand, RoomConfig, RoomDetailInfo, RoomHandle, RoomRegistry, RoomService, RoomState,
};
