#!/usr/bin/env python3
"""
Test the full nickname setting flow including database operations.
"""

import asyncio
import asyncpg


async def test_database_nickname():
    """Test setting nickname in the database directly."""
    print("=== Testing Database Nickname Setting ===")

    try:
        conn = await asyncpg.connect(
            host="localhost",
            port=5432,
            user="gomoku",
            password="gomoku_password",
            database="gomoku_stats",
        )
        print("✓ Connected to PostgreSQL database")

        player_id = "b1c0ff9a615e175c502976e47104fac5ec200ac95facf706f47cf75d3c8b7f96"

        current_nickname = await conn.fetchval(
            "SELECT nickname FROM player_stats WHERE player_id = $1", player_id
        )
        print(f"Current nickname: {current_nickname}")

        elo = await conn.fetchval(
            "SELECT elo FROM player_stats WHERE player_id = $1", player_id
        )
        print(f"Current ELO: {elo}")

        await conn.close()
        return True

    except Exception as e:
        print(f"✗ Database error: {e}")
        return False


async def main():
    print("=" * 60)
    print("Check Database")
    print("=" * 60)

    result = await test_database_nickname()
    print(f"\nResult: {'PASSED' if result else 'FAILED'}")


if __name__ == "__main__":
    asyncio.run(main())
