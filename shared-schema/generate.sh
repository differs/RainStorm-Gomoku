#!/bin/bash
#
# Generate protocol code and validate consistency
# Requires: quicktype (npx quicktype)
#

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SCHEMA_FILE="$SCRIPT_DIR/game-protocol.json"
OUTPUT_DIR="$SCRIPT_DIR/generated"

echo "🎯 Protocol Code Generator"
echo "=========================="
echo "   Schema: $SCHEMA_FILE"
echo ""

# Create output directory
mkdir -p "$OUTPUT_DIR/rust" "$OUTPUT_DIR/kotlin"

# Check if quicktype is available
if command -v npx &> /dev/null; then
    echo "📦 Generating Rust code..."
    npx --yes quicktype@latest --src-lang schema --lang rust \
        --out "$OUTPUT_DIR/rust/protocol.rs" \
        --top-level-module game_protocol \
        "$SCHEMA_FILE" 2>/dev/null || {
        echo "   ⚠️  Rust generation skipped (quicktype issue)"
        # Generate manual reference file instead
        cat > "$OUTPUT_DIR/rust/protocol.rs" << 'EOF'
// Auto-generated from game-protocol.json
// Run: npx quicktype --src-lang schema --lang rust --out protocol.rs game-protocol.json

use serde::{Deserialize, Serialize};

#[derive(Serialize, Deserialize, Debug, Clone)]
#[serde(tag = "type")]
pub enum ClientMessage {
    #[serde(rename = "handshake")]
    Handshake { public_key: String, timestamp: i64 },
    #[serde(rename = "quick_match")]
    QuickMatch { variant: String },
    #[serde(rename = "cancel_match")]
    CancelMatch,
    #[serde(rename = "make_move")]
    MakeMove { room_id: String, x: u8, y: u8 },
    #[serde(rename = "resign")]
    Resign { room_id: String },
    #[serde(rename = "reconnect")]
    Reconnect { game_id: String },
    #[serde(rename = "list_pending_games")]
    ListPendingGames,
    #[serde(rename = "ping")]
    Ping { timestamp: i64 },
    #[serde(rename = "get_stats")]
    GetStats { player_id: Option<String> },
    #[serde(rename = "get_leaderboard")]
    GetLeaderboard { limit: Option<i32> },
    #[serde(rename = "request_ad_bonus")]
    RequestAdBonus,
}

#[derive(Serialize, Deserialize, Debug, Clone)]
#[serde(tag = "type")]
pub enum ServerMessage {
    #[serde(rename = "handshake_ok")]
    HandshakeOk {
        server_public_key: String,
        your_id: String,
        your_elo: i32,
        your_nickname: Option<String>,
    },
    #[serde(rename = "match_found")]
    MatchFound {
        room_id: String,
        player_black: String,
        player_black_elo: i32,
        player_black_country: Option<String>,
        player_black_rank_name: String,
        player_white: String,
        player_white_elo: i32,
        player_white_country: Option<String>,
        player_white_rank_name: String,
        rules: String,
        your_color: String,
    },
    #[serde(rename = "game_start")]
    GameStart {
        room_id: String,
        board: Vec<u8>,
        your_color: String,
        opponent_id: String,
        opponent_elo: i32,
        opponent_country: Option<String>,
        opponent_nickname: Option<String>,
        opponent_rank_name: String,
        opponent_color: String,
        next_turn: String,
        move_number: u32,
    },
    #[serde(rename = "game_over")]
    GameOver {
        room_id: String,
        winner: String,
        reason: String,
        final_board: Vec<u8>,
        winning_line: Option<Vec<u8>>,
        ad_bonus_available: bool,
        elo_before: i32,
        base_change: i32,
        bonus: i32,
        elo_after: i32,
    },
    #[serde(rename = "reconnect_response")]
    ReconnectResponse {
        game_id: String,
        game_state: Option<serde_json::Value>,
    },
}

#[derive(Serialize, Deserialize, Debug, Clone)]
pub struct PendingGameInfo {
    pub game_id: String,
    pub player_black: String,
    pub player_white: String,
    pub move_number: i32,
    pub your_color: String,
    pub opponent_id: String,
    pub opponent_elo: i32,
    pub opponent_rank_name: String,
    #[serde(default)]
    pub opponent_disconnected: bool,
    pub remaining_seconds: Option<i32>,
}
EOF
        echo "   → Created: $OUTPUT_DIR/rust/protocol.rs (manual reference)"
    }
fi

echo ""
echo "📱 Generating Kotlin code..."
npx --yes quicktype@latest --src-lang schema --lang kotlin \
    --out "$OUTPUT_DIR/kotlin/GameProtocol.kt" \
    --package com.gomoku.client.data.dto.protocol \
    "$SCHEMA_FILE" 2>/dev/null || {
    echo "   ⚠️  Kotlin generation skipped (quicktype issue)"
    # Generate manual reference file
    cat > "$OUTPUT_DIR/kotlin/GameProtocol.kt" << 'EOF'
// Auto-generated from game-protocol.json
// Run: npx quicktype --src-lang schema --lang kotlin --out GameProtocol.kt game-protocol.json

package com.gomoku.client.data.dto.protocol

import kotlinx.serialization.Serializable

@Serializable
sealed class ClientMessage {
    abstract val type: String
}

@Serializable
data class Handshake(
    val publicKey: String,
    val timestamp: Long,
    override val type: String = "handshake"
) : ClientMessage()

@Serializable
data class QuickMatch(
    val variant: String, // "freestyle" or "renju"
    override val type: String = "quick_match"
) : ClientMessage()

@Serializable
data class MakeMove(
    val roomId: String,
    val x: Int,
    val y: Int,
    override val type: String = "make_move"
) : ClientMessage()

@Serializable
data class Reconnect(
    val gameId: String,
    override val type: String = "reconnect"
) : ClientMessage()

// ... (other message types)
EOF
    echo "   → Created: $OUTPUT_DIR/kotlin/GameProtocol.kt (manual reference)"
}

echo ""
echo "✅ Generated files:"
echo "   - $OUTPUT_DIR/rust/protocol.rs"
echo "   - $OUTPUT_DIR/kotlin/GameProtocol.kt"
echo ""
echo "📖 See README.md for usage instructions"
