//! Game state machines using the `sm` library.
//!
//! This module provides compile-time verified state machines for:
//! - Room lifecycle management
//! - Matchmaking process
//! - Game turn progression
//!
//! The `sm` library ensures that illegal state transitions are caught
//! at compile time, preventing runtime errors from incorrect state handling.

pub mod matchmaking;
pub mod room;
pub mod turn;
