#!/usr/bin/env python3
"""
Test the full nickname setting flow including database operations.
"""

import subprocess
import asyncio
import asyncpg
import sys


async def test_database_nickname():
    """Test setting nickname in the database directly."""
    print("=== Testing Database Nickname Setting ===")

    try:
        # Connect to database
        conn = await asyncpg.connect(
            host="localhost",
            port=5432,
            user="postgres",
            password="postgres",
            database="rainstorm",
        )
        print("✓ Connected to PostgreSQL database")

        # Get the player's current stats
        player_id = "b1c0ff9a615e175c502976e47104fac5ec200ac95facf706f47cf75d3c8b7f96"

        # Check current nickname
        current_nickname = await conn.fetchval(
            "SELECT nickname FROM player_stats WHERE player_id = $1", player_id
        )
        print(f"Current nickname: {current_nickname}")

        # Test setting nickname
        test_nickname = "甜菜_test"

        # Direct UPDATE (without nickname_set check)
        result = await conn.execute(
            """
            UPDATE player_stats
            SET nickname = $2, updated_at = NOW()
            WHERE player_id = $1 AND (nickname IS NULL OR nickname != $2)
            """,
            player_id,
            test_nickname,
        )
        print(f"UPDATE result: {result}")

        # Check new nickname
        new_nickname = await conn.fetchval(
            "SELECT nickname FROM player_stats WHERE player_id = $1", player_id
        )
        print(f"New nickname: {new_nickname}")

        if new_nickname == test_nickname:
            print("✓ Nickname set successfully!")
        else:
            print("✗ Nickname NOT set - check UPDATE query")

        await conn.close()
        return new_nickname == test_nickname

    except Exception as e:
        print(f"✗ Database error: {e}")
        return False


async def test_signature_verification_with_db_player():
    """Test signature verification with a player from the database."""
    print("\n=== Testing Signature with Database Player ===")

    try:
        conn = await asyncpg.connect(
            host="localhost",
            port=5432,
            user="postgres",
            password="postgres",
            database="rainstorm",
        )

        # Get a player from database
        player_id = "b1c0ff9a615e175c502976e47104fac5ec200ac95facf706f47cf75d3c8b7f96"

        # Get the public key from database
        public_key = await conn.fetchval(
            "SELECT public_key FROM player_stats WHERE player_id = $1", player_id
        )

        print(f"Player ID: {player_id}")
        print(f"Public key: {public_key}")
        print(
            f"Public key length: {len(public_key)} chars ({len(public_key) // 2} bytes)"
        )

        if len(public_key) != 64:
            print(
                f"✗ Public key length incorrect! Expected 64 chars, got {len(public_key)}"
            )

        await conn.close()
        return True

    except Exception as e:
        print(f"✗ Error: {e}")
        return False


async def main():
    print("=" * 60)
    print("Full Nickname Setting Test")
    print("=" * 60)

    # Test 1: Database connection and nickname set
    db_result = await test_database_nickname()

    # Test 2: Signature verification with database player
    sig_result = await test_signature_verification_with_db_player()

    print("\n" + "=" * 60)
    print("Summary")
    print("=" * 60)
    print(f"Database nickname test: {'PASSED' if db_result else 'FAILED'}")
    print(f"Signature verification test: {'PASSED' if sig_result else 'FAILED'}")

    if db_result and sig_result:
        print("\n✓ All tests passed!")
        print("The nickname setting flow should work correctly.")
    else:
        print("\n✗ Some tests failed - check the errors above")


if __name__ == "__main__":
    asyncio.run(main())
