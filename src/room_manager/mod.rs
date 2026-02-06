//! Room lifecycle management and cleanup
//!
//! This module provides room manager services for:
//! - Room registry and lookup
//! - Idle room detection and cleanup
//! - Periodic room state verification

/// Room manager service implementation for room lifecycle handling
pub mod service;

pub use service::{RoomManagerHandle, RoomManagerService};
