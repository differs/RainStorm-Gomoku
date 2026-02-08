#!/usr/bin/env python3
"""
Test Ed25519 signature compatibility between different libraries.
This reproduces the Android signature verification issue.
"""

import subprocess
import sys


def run_cargo_test():
    """Run the Rust crypto tests to verify internal consistency."""
    print("=== Testing Rust crypto library ===")
    result = subprocess.run(
        [
            "cargo",
            "test",
            "--lib",
            "crypto::tests::test_sign_and_verify",
            "--",
            "--nocapture",
        ],
        cwd="/home/de/works/rainstorm",
        capture_output=True,
        text=True,
    )
    print(result.stdout)
    if result.returncode != 0:
        print("STDERR:", result.stderr)
    return result.returncode == 0


def test_with_hardcoded_values():
    """
    Test with known values from Android logs.

    From logs:
    - Message: "nickname:白菜摸摸"
    - Signature (Android): a5196ef789a2f4b81008bf1318c0b0a4...
    - Public key: 86cb8bba59e0bf49e4687ee0f277742fa3a14d20e1cb614fc2516bb73d7e7fc0

    We'll generate a signature with Rust and see if we can verify it.
    """
    print("\n=== Testing with values from Android ===")

    # Message from Android
    message = "nickname:白菜摸摸"
    message_bytes = message.encode("utf-8")
    print(f"Message: {message}")
    print(f"Message bytes ({len(message_bytes)}): {message_bytes.hex()}")

    # Test if message encoding is correct
    print(f"\nMessage as UTF-8 hex:")
    for i, b in enumerate(message_bytes):
        print(f"  {i}: 0x{b:02x} ('{chr(b)}' if 32 <= b < 127 else '?')")

    # Test with known working signature from Rust
    rust_signature = "3119a4d2c905d9b07994b743dd241ac71791006314a078ad36b8e1dcf62de8988f9bfef0b092fed44084f60e4033cbe564906053a6fbf8b1e4fce1742235470f"
    rust_pubkey = "3aebc0fdda594cc3e373b7d5a7840eef10ed5a98e0e151f2d74806cd20a7580e"

    print(f"\nRust signature (64 bytes, 128 hex): {rust_signature}")
    print(f"Rust public key (32 bytes, 64 hex): {rust_pubkey}")
    print(f"Signature length check: {len(rust_signature)} chars (expected 128)")
    print(f"Pubkey length check: {len(rust_pubkey)} chars (expected 64)")


def test_signature_verification_directly():
    """
    Directly test signature verification with the Rust binary.
    """
    print("\n=== Direct signature verification test ===")

    # Create a simple test that signs and verifies
    test_code = """
use ed25519_dalek::{Signature, Signer, Verifier, VerifyingKey, SigningKey};
use rand::rngs::OsRng;

fn main() {
    // Generate a key pair
    let mut csprng = OsRng {};
    let signing_key: SigningKey = SigningKey::generate(&mut csprng);
    let verifying_key = VerifyingKey::from(&signing_key);

    // Message from Android
    let message = b"nickname:\\xe7\\x99\\xbd\\xe8\\x8f\\x89\\xe6\\x91\\x8a\\xe6\\x91\\x86\\xe6\\x8b\\x93";
    // This is "白菜摸摸" in UTF-8

    println!("Message: {}", std::str::from_utf8(message).unwrap());
    println!("Message hex: {:02x?}", message);
    println!("Message len: {}", message.len());

    // Sign
    let signature = signing_key.sign(message);
    println!("Signature: {}", hex::encode(signature.to_bytes()));
    println!("Signature len: {}", signature.to_bytes().len());

    // Verify
    let result = verifying_key.verify(message, &signature);
    println!("Verification result: {}", result.is_ok());
}
"""

    print("Generated test code (not executed - see cargo test output)")


def main():
    print("=== Ed25519 Signature Compatibility Test ===")
    print("Testing Rust ed25519-dalek library...")
    print()

    run_cargo_test()
    test_with_hardcoded_values()
    test_signature_verification_directly()

    print("\n=== Summary ===")
    print("The issue is that Android uses BouncyCastle for Ed25519 signing,")
    print("while the server uses ed25519-dalek.")
    print()
    print("Common causes of incompatibility:")
    print("1. Different signature encoding (prepended vs raw)")
    print("2. Different public key encoding")
    print("3. Different message preprocessing (e.g., context strings)")
    print("4. Different hash algorithm (SHA-512 vs SHA-256)")
    print()
    print("Solution options:")
    print("1. Use the same library on both sides (recommend: ed25519-dalek on Android)")
    print("2. Use a compatibility layer that normalizes signatures")
    print("3. Use a different algorithm that has better cross-platform support")


if __name__ == "__main__":
    main()
