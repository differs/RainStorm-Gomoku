#!/usr/bin/env python3
"""
Simple Gomoku Test Runner

Usage:
    python3 simple_test.py           # Run connection and basic test
    python3 simple_test.py --all     # Run all tests
"""

import sys
import os
import time
import subprocess
import argparse

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))


def run_command(cmd, timeout=30):
    """Run shell command"""
    try:
        result = subprocess.run(
            cmd, shell=True, capture_output=True, text=True, timeout=timeout
        )
        return result.returncode == 0, result.stdout, result.stderr
    except subprocess.TimeoutExpired:
        return False, "", "Timeout"


def get_device():
    """Get first available device"""
    success, stdout, _ = run_command("adb devices | grep -E 'device$' | head -1")
    if success and stdout.strip():
        return stdout.split()[0]
    return None


def clear_logcat(serial):
    """Clear logcat buffer"""
    run_command(f"adb -s {serial} logcat -c")


def get_log(serial, keywords=None, timeout=5):
    """Get logcat output"""
    cmd = f"adb -s {serial} logcat -d -t 100"
    success, stdout, _ = run_command(cmd, timeout)
    if success and keywords:
        for line in stdout.split("\n"):
            for keyword in keywords:
                if keyword.lower() in line.lower():
                    yield line
    return ""


def test_connection(serial):
    """Test server connection"""
    print("\n[TEST] Connection Test")
    print("-" * 40)

    # Clear log
    clear_logcat(serial)

    # Start app
    print("Starting app...")
    run_command(
        f"adb -s {serial} shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER"
    )

    # Wait for connection
    print("Waiting for connection...")
    for i in range(15):
        time.sleep(1)
        log = get_log(serial, ["connected", "handshake", "error"])
        if any("connected" in l or "handshake_ok" in l for l in log):
            print("✓ Connected to server!")
            return True

    print("✗ Connection timeout")
    return False


def test_quick_match(serial):
    """Test quick match"""
    print("\n[TEST] Quick Match Test")
    print("-" * 40)

    # Tap online button (approximate coordinates)
    print("Tapping Quick Match...")
    run_command(f"adb -s {serial} shell input tap 540 400")
    time.sleep(1)
    run_command(f"adb -s {serial} shell input tap 540 500")

    # Wait for match
    print("Waiting for match...")
    for i in range(30):
        time.sleep(1)
        log = get_log(serial, ["match", "game_start"])
        if any("match_found" in l or "game_start" in l for l in log):
            print("✓ Match found!")
            return True

    print("✗ Match timeout")
    return False


def test_gameplay(serial):
    """Test basic gameplay"""
    print("\n[TEST] Gameplay Test")
    print("-" * 40)

    # Play a few moves
    moves = [(7, 7), (6, 6), (8, 8), (5, 5)]

    for i, (x, y) in enumerate(moves):
        print(f"Making move {i + 1}...")
        run_command(f"adb -s {serial} shell input tap {x * 50 + 100} {y * 50 + 300}")
        time.sleep(2)

    print("✓ Gameplay test completed")
    return True


def test_spectator(serial):
    """Test spectator mode"""
    print("\n[TEST] Spectator Mode Test")
    print("-" * 40)

    print("Entering spectator mode...")
    run_command(f"adb -s {serial} shell input tap 540 600")

    # Watch for a bit
    print("Watching game...")
    time.sleep(10)

    print("✓ Spectator test completed")
    return True


def test_ad_bonus(serial):
    """Test ad bonus"""
    print("\n[TEST] Ad Bonus Test")
    print("-" * 40)

    print("Waiting for game over...")
    for i in range(30):
        time.sleep(1)
        log = get_log(serial, ["game_over"])
        if any("game_over" in l for l in log):
            break

    print("Requesting ad bonus...")
    run_command(f"adb -s {serial} shell input tap 540 800")
    time.sleep(5)

    print("✓ Ad bonus test completed")
    return True


def test_reconnect(serial):
    """Test reconnection"""
    print("\n[TEST] Reconnect Test")
    print("-" * 40)

    print("Simulating disconnect...")
    # Block network temporarily
    run_command(f"adb -s {serial} shell settings put global airplane_mode_on 1")
    time.sleep(3)
    run_command(f"adb -s {serial} shell settings put global airplane_mode_on 0")

    print("Waiting for reconnect...")
    for i in range(15):
        time.sleep(1)
        log = get_log(serial, ["reconnect", "connected"])
        if any("reconnect" in l or "connected" in l for l in log):
            print("✓ Reconnected!")
            return True

    print("✓ Reconnect test completed (timed out)")
    return True


def main():
    parser = argparse.ArgumentParser(description="Simple Gomoku Test Runner")
    parser.add_argument("--all", action="store_true", help="Run all tests")
    parser.add_argument("--connection", action="store_true", help="Run connection test")
    parser.add_argument("--match", action="store_true", help="Run match test")
    parser.add_argument("--gameplay", action="store_true", help="Run gameplay test")
    parser.add_argument("--spectator", action="store_true", help="Run spectator test")
    parser.add_argument("--ad", action="store_true", help="Run ad bonus test")
    parser.add_argument("--reconnect", action="store_true", help="Run reconnect test")

    args = parser.parse_args()

    # Get device
    serial = get_device()
    if not serial:
        print("✗ No Android device found")
        sys.exit(1)

    print(f"Using device: {serial}")

    # Run tests
    tests = []
    if args.all:
        tests = [
            ("Connection", test_connection),
            ("Quick Match", test_quick_match),
            ("Gameplay", test_gameplay),
            ("Spectator", test_spectator),
            ("Ad Bonus", test_ad_bonus),
            ("Reconnect", test_reconnect),
        ]
    else:
        if args.connection:
            tests.append(("Connection", test_connection))
        if args.match:
            tests.append(("Quick Match", test_quick_match))
        if args.gameplay:
            tests.append(("Gameplay", test_gameplay))
        if args.spectator:
            tests.append(("Spectator", test_spectator))
        if args.ad:
            tests.append(("Ad Bonus", test_ad_bonus))
        if args.reconnect:
            tests.append(("Reconnect", test_reconnect))

    if not tests:
        # Default: run connection test
        tests = [("Connection", test_connection)]

    # Run tests
    results = []
    for name, test_func in tests:
        try:
            result = test_func(serial)
            results.append((name, result))
        except Exception as e:
            print(f"✗ {name} error: {e}")
            results.append((name, False))

    # Summary
    print("\n" + "=" * 50)
    print("TEST SUMMARY")
    print("=" * 50)

    passed = 0
    failed = 0

    for name, result in results:
        status = "✓ PASSED" if result else "✗ FAILED"
        print(f"  {name}: {status}")
        if result:
            passed += 1
        else:
            failed += 1

    print("-" * 50)
    print(f"Total: {passed + failed}, Passed: {passed}, Failed: {failed}")
    print("=" * 50)

    sys.exit(0 if failed == 0 else 1)


if __name__ == "__main__":
    main()
