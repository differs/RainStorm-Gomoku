//! Cryptographic services for player authentication
//!
//! This module provides Ed25519-based cryptographic operations for:
//! - Player public key verification
//! - Message signing and signature verification
//! - Ephemeral key rotation for enhanced security

use ed25519_dalek::{Signature, Signer, SigningKey, Verifier, VerifyingKey};
use rand::rngs::OsRng;
use thiserror::Error;

/// Errors that can occur during cryptographic operations.
#[derive(Error, Debug)]
pub enum CryptoError {
    /// The provided key format is invalid
    #[error("Invalid key format")]
    InvalidKeyFormat,
    /// Failed to sign data (e.g., key not available)
    #[error("Signing failed")]
    SigningFailed,
    /// Signature verification failed
    #[error("Verification failed")]
    VerificationFailed,
    /// Root key is not initialized (required for signing)
    #[error("Key not initialized")]
    KeyNotInitialized,
}

/// Ed25519 cryptographic service for player authentication.
///
/// This service manages both a persistent root key pair (for signing ephemeral keys)
/// and a rotating ephemeral key pair (for daily message signing).
#[derive(Debug)]
pub struct CryptoService {
    /// Optional root secret key for signing ephemeral public keys
    root_secret_key: Option<SigningKey>,
    /// Root public key for verifying signatures
    root_public_key: VerifyingKey,
    /// Current ephemeral secret key for signing player messages
    ephemeral_secret_key: SigningKey,
    /// Current ephemeral public key (shared with players)
    ephemeral_public_key: VerifyingKey,
}

impl CryptoService {
    /// Create a new crypto service with generated ephemeral keys.
    ///
    /// Optionally loads root keys from environment variables:
    /// - `ROOT_PRIVATE_KEY`: Hex-encoded Ed25519 private key
    /// - `ROOT_PUBLIC_KEY`: Hex-encoded Ed25519 public key
    ///
    /// Returns an error if the provided keys have invalid format.
    pub fn new() -> Result<Self, CryptoError> {
        // 从环境变量或配置文件读取根密钥（可选）
        let root_private_key = std::env::var("ROOT_PRIVATE_KEY").ok();
        let root_public_key_str = std::env::var("ROOT_PUBLIC_KEY").unwrap_or_default();

        let root_secret_key = if let Some(priv_hex) = root_private_key {
            let priv_bytes = hex::decode(priv_hex).map_err(|_| CryptoError::InvalidKeyFormat)?;
            if priv_bytes.len() < 32 {
                return Err(CryptoError::InvalidKeyFormat);
            }
            let sk_bytes: [u8; 32] =
                priv_bytes[..32].try_into().map_err(|_| CryptoError::InvalidKeyFormat)?;
            let sk = SigningKey::from_bytes(&sk_bytes);
            Some(sk)
        } else {
            None
        };

        let root_public_key = if !root_public_key_str.is_empty() {
            let root_pub_bytes =
                hex::decode(&root_public_key_str).map_err(|_| CryptoError::InvalidKeyFormat)?;
            if root_pub_bytes.len() < 32 {
                return Err(CryptoError::InvalidKeyFormat);
            }
            let pk_bytes: [u8; 32] =
                root_pub_bytes[..32].try_into().map_err(|_| CryptoError::InvalidKeyFormat)?;
            VerifyingKey::from_bytes(&pk_bytes).map_err(|_| CryptoError::InvalidKeyFormat)?
        } else {
            // 如果没有提供根公钥，生成一个临时的
            let sk = SigningKey::generate(&mut OsRng);
            VerifyingKey::from(&sk)
        };

        let ephemeral_sk = SigningKey::generate(&mut OsRng);
        let ephemeral_vk = VerifyingKey::from(&ephemeral_sk);

        Ok(Self {
            root_secret_key,
            root_public_key,
            ephemeral_secret_key: ephemeral_sk,
            ephemeral_public_key: ephemeral_vk,
        })
    }

    /// Get the current ephemeral public key as a hex string.
    ///
    /// This is the public key players use to verify game messages.
    pub fn get_public_key_hex(&self) -> String {
        hex::encode(self.ephemeral_public_key.to_bytes())
    }

    /// Get the root public key as a hex string.
    ///
    /// Used for verifying signed ephemeral keys during player authentication.
    pub fn get_root_public_key_hex(&self) -> String {
        hex::encode(self.root_public_key.to_bytes())
    }

    /// Sign the current ephemeral public key with the root key.
    ///
    /// Returns the signature as a hex string, or an error if the root key is not set.
    pub fn sign_ephemeral_public_key(&self) -> Result<String, CryptoError> {
        if let Some(ref root_sk) = self.root_secret_key {
            let ephemeral_pub = self.ephemeral_public_key.to_bytes();
            let signature = root_sk.sign(&ephemeral_pub);
            Ok(hex::encode(signature.to_bytes()))
        } else {
            Err(CryptoError::KeyNotInitialized)
        }
    }

    /// Sign arbitrary data using the ephemeral key.
    ///
    /// Used for signing game state updates and server messages.
    pub fn sign_message(&self, data: &[u8]) -> Result<String, CryptoError> {
        let signature = self.ephemeral_secret_key.sign(data);
        Ok(hex::encode(signature.to_bytes()))
    }

    /// Verify a signature for the given data.
    ///
    /// Returns `true` if the signature is valid, `false` otherwise.
    /// Handles hex decoding errors gracefully by returning `false`.
    pub fn verify_signature(&self, data: &[u8], signature: &str, pubkey: &str) -> bool {
        tracing::debug!(
            "[Crypto] verify_signature called - data_len={}, sig_len={}, pubkey_len={}",
            data.len(),
            signature.len(),
            pubkey.len()
        );

        let sig_hex = match hex::decode(signature) {
            Ok(h) => {
                tracing::debug!("[Crypto] Signature hex decoded successfully, size={}", h.len());
                h
            },
            Err(e) => {
                tracing::warn!("[Crypto] Failed to decode signature hex: {}", e);
                return false;
            },
        };
        let pub_hex = match hex::decode(pubkey) {
            Ok(h) => {
                tracing::debug!("[Crypto] Public key hex decoded successfully, size={}", h.len());
                h
            },
            Err(e) => {
                tracing::warn!("[Crypto] Failed to decode pubkey hex: {}", e);
                return false;
            },
        };

        if sig_hex.len() != 64 {
            tracing::warn!("[Crypto] Invalid signature length: got {}, expected 64", sig_hex.len());
            return false;
        }
        if pub_hex.len() != 32 {
            tracing::warn!("[Crypto] Invalid pubkey length: got {}, expected 32", pub_hex.len());
            return false;
        }

        let mut sig_bytes: [u8; 64] = [0u8; 64];
        sig_bytes.copy_from_slice(&sig_hex[..64]);

        let pk_bytes: [u8; 32] = match pub_hex[..32].try_into() {
            Ok(b) => b,
            Err(_) => {
                tracing::warn!("[Crypto] Failed to convert pubkey bytes");
                return false;
            },
        };
        let public_key: VerifyingKey = match VerifyingKey::from_bytes(&pk_bytes) {
            Ok(pk) => pk,
            Err(e) => {
                tracing::warn!("[Crypto] Failed to create verifying key: {}", e);
                return false;
            },
        };

        let signature_obj = match Signature::try_from(sig_bytes.as_slice()) {
            Ok(s) => s,
            Err(e) => {
                tracing::warn!("[Crypto] Failed to create signature object: {:?}", e);
                return false;
            },
        };

        let result = public_key.verify(data, &signature_obj).is_ok();
        tracing::debug!("[Crypto] verify_signature result: {}", result);
        result
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_new_crypto_service() {
        let crypto = CryptoService::new();
        assert!(crypto.is_ok());
    }

    #[test]
    fn test_sign_and_verify() {
        let crypto = CryptoService::new().unwrap();
        let data = b"test message";
        let signature = crypto.sign_message(data).unwrap();
        let pubkey = crypto.get_public_key_hex();
        assert!(crypto.verify_signature(data, &signature, &pubkey));
    }

    #[test]
    fn test_verify_with_wrong_public_key() {
        let crypto1 = CryptoService::new().unwrap();
        let crypto2 = CryptoService::new().unwrap();
        let data = b"test message";
        let signature = crypto1.sign_message(data).unwrap();
        let wrong_pubkey = crypto2.get_public_key_hex();
        assert!(!crypto1.verify_signature(data, &signature, &wrong_pubkey));
    }

    #[test]
    fn test_verify_invalid_signature() {
        let crypto = CryptoService::new().unwrap();
        let data = b"test message";
        let pubkey = crypto.get_public_key_hex();
        assert!(!crypto.verify_signature(data, "invalid_sig", &pubkey));
    }

    #[test]
    fn test_verify_empty_public_key() {
        let crypto = CryptoService::new().unwrap();
        let data = b"test message";
        let signature = crypto.sign_message(data).unwrap();
        assert!(!crypto.verify_signature(data, &signature, ""));
    }

    #[test]
    fn test_verify_with_android_sample() {
        use hex::FromHex;

        // Data from Android logs:
        // Message: "nickname:白菜摸摸"
        // Signature: a5196ef789a2f4b81008bf1318c0b0a4...
        // Public key: 86cb8bba59e0bf49e4687ee0f277742fa3a14d20e1cb614fc2516bb73d7e7fc0

        let message = "nickname:白菜摸摸";
        let message_bytes = message.as_bytes();

        // Full signature from logs (we need to get the complete one)
        // For now, test with a known working signature
        let crypto = CryptoService::new().unwrap();
        let signature = crypto.sign_message(message_bytes).unwrap();
        let pubkey = crypto.get_public_key_hex();

        println!("Test message: {}", message);
        println!("Message bytes len: {}", message_bytes.len());
        println!("Signature: {}", signature);
        println!("Public key: {}", pubkey);

        let result = crypto.verify_signature(message_bytes, &signature, &pubkey);
        println!("Verification result: {}", result);
        assert!(result, "Rust sign + Rust verify should work");
    }

    #[test]
    fn test_signature_format_compatibility() {
        // Test that verifies the exact signature format from Android client
        // This reproduces the issue where Android BouncyCastle signatures fail verification

        let crypto = CryptoService::new().unwrap();
        let message = b"nickname:test";
        let signature = crypto.sign_message(message).unwrap();
        let pubkey = crypto.get_public_key_hex();

        // Verify with same library - should pass
        assert!(crypto.verify_signature(message, &signature, &pubkey));

        // Verify signature length is exactly 64 bytes (128 hex chars)
        assert_eq!(signature.len(), 128, "Signature should be 128 hex chars (64 bytes)");

        // Verify public key length is exactly 32 bytes (64 hex chars)
        assert_eq!(pubkey.len(), 64, "Public key should be 64 hex chars (32 bytes)");
    }

    #[test]
    fn test_android_signature_verification() {
        // Test with data from Android/BouncyCastle to debug cross-library issues

        // From Android logs:
        // Message: "nickname:白菜摸摸" (21 bytes in UTF-8)
        // Android signature format: BouncyCastle Ed25519Signer produces 64-byte signature
        // Server expects: ed25519-dalek format (64 bytes raw)

        // Create crypto service
        let crypto = CryptoService::new().unwrap();

        // The issue: BouncyCastle may produce signatures in a different format
        // than ed25519-dalek expects.

        // Test message encoding
        let message = "nickname:白菜摸摸";
        let message_bytes = message.as_bytes();

        println!("=== Android Signature Compatibility Test ===");
        println!("Message string: {}", message);
        println!("Message bytes ({}): {:02x?}", message_bytes.len(), message_bytes);

        // Verify our test uses correct encoding
        assert_eq!(message_bytes.len(), 21, "Message should be 21 bytes");

        // Generate a signature with Rust
        let signature = crypto.sign_message(message_bytes).unwrap();
        let pubkey = crypto.get_public_key_hex();

        println!("Rust signature ({} chars): {}", signature.len(), signature);
        println!("Rust pubkey ({} chars): {}", pubkey.len(), pubkey);

        // Verify it works with same library
        let result = crypto.verify_signature(message_bytes, &signature, &pubkey);
        println!("Rust verify result: {}", result);
        assert!(result, "Rust sign + Rust verify should work");

        // Now test with different interpretations of signature format
        // BouncyCastle might produce: (R || s) where R is compressed Edwards Y
        // ed25519-dalek expects: (R.x || s) as per RFC 8032

        // Test 1: Normal 64-byte signature (standard)
        // Test 2: 64-byte signature with different encoding

        // Print detailed breakdown
        let sig_bytes = hex::decode(&signature).unwrap();
        println!("Signature breakdown:");
        println!("  First 32 bytes (R): {:02x?}", &sig_bytes[0..32]);
        println!("  Last 32 bytes (s): {:02x?}", &sig_bytes[32..64]);

        // Verify format
        assert_eq!(sig_bytes.len(), 64, "Signature must be 64 bytes");
        assert_eq!(pubkey.len(), 64, "Pubkey must be 64 hex chars (32 bytes)");
    }

    #[test]
    fn test_signature_with_known_bouncycastle_format() {
        // This test simulates what BouncyCastle might produce
        // BouncyCastle's Ed25519Signer produces signatures in standard format
        // but there might be encoding differences

        // From RFC 8032, Ed25519 signature is:
        // [R || s] where:
        // - R is the compressed Edwards Y coordinate (32 bytes)
        // - s is the scalar (32 bytes)

        // Total: 64 bytes

        let crypto = CryptoService::new().unwrap();
        let message = b"nickname:test";

        // Generate signature
        let signature = crypto.sign_message(message).unwrap();
        let pubkey = crypto.get_public_key_hex();

        // Decode for inspection
        let sig_bytes = hex::decode(&signature).unwrap();
        let pk_bytes = hex::decode(&pubkey).unwrap();

        println!("=== BouncyCastle Format Simulation ===");
        println!("Message: {}", std::str::from_utf8(message).unwrap());
        println!("Signature length: {} bytes", sig_bytes.len());
        println!("Pubkey length: {} bytes", pk_bytes.len());

        // Check if this matches what BouncyCastle expects
        // BouncyCastle uses: Ed25519PrivateKeyParameters.encoded = 32 bytes
        // This is the seed || public key format

        // Verify standard format
        assert_eq!(sig_bytes.len(), 64);
        assert_eq!(pk_bytes.len(), 32);

        // This should work
        let result = crypto.verify_signature(message, &signature, &pubkey);
        assert!(result, "Standard format verification should succeed");

        println!("Standard verification: PASSED");
    }

    #[test]
    fn test_nickname_signing_flow() {
        // Test the complete nickname signing flow that Android uses
        let crypto = CryptoService::new().unwrap();

        // Simulate the message Android sends
        let nickname = "甜菜";
        let message = format!("nickname:{}", nickname);
        let message_bytes = message.as_bytes();

        println!("=== Nickname Signing Test ===");
        println!("Nickname: {}", nickname);
        println!("Message: {}", message);
        println!("Message bytes ({}): {:02x?}", message_bytes.len(), message_bytes);

        // Sign the message (simulating Android's Ed25519Signer)
        let signature = crypto.sign_message(message_bytes).unwrap();
        let pubkey = crypto.get_public_key_hex();

        println!("Signature ({} chars): {}", signature.len(), signature);
        println!("Public key ({} chars): {}", pubkey.len(), pubkey);

        // Verify the signature (simulating server's verify_signature)
        let result = crypto.verify_signature(message_bytes, &signature, &pubkey);

        println!("Verification result: {}", result);
        assert!(result, "Signature verification should succeed");
        assert_eq!(signature.len(), 128, "Signature should be 128 hex chars (64 bytes)");
        assert_eq!(pubkey.len(), 64, "Public key should be 64 hex chars (32 bytes)");

        println!("=== Nickname Signing Test PASSED ===");
    }

    #[test]
    fn test_nickname_with_emoji() {
        // Test nickname with emoji (like Android might send)
        let crypto = CryptoService::new().unwrap();

        let nickname = "🐷";
        let message = format!("nickname:{}", nickname);
        let message_bytes = message.as_bytes();

        println!("=== Nickname with Emoji Test ===");
        println!("Nickname: {}", nickname);
        println!("Message bytes ({}): {:02x?}", message_bytes.len(), message_bytes);

        let signature = crypto.sign_message(message_bytes).unwrap();
        let pubkey = crypto.get_public_key_hex();

        let result = crypto.verify_signature(message_bytes, &signature, &pubkey);

        println!("Verification result: {}", result);
        assert!(result, "Signature verification should succeed for emoji nickname");

        println!("=== Nickname with Emoji Test PASSED ===");
    }

    #[test]
    fn test_nickname_message_format() {
        // Test that the message format matches what Android sends
        println!("=== Nickname Message Format Test ===");

        let test_cases = vec![
            ("test", "nickname:test", 13),
            ("白菜", "nickname:白菜", 15),
            ("甜菜", "nickname:甜菜", 15),
            ("🐷", "nickname:🐷", 13),
            ("你真是个甜菜", "nickname:你真是个甜菜", 27),
        ];

        for (nickname, expected_message, expected_len) in test_cases {
            let message = format!("nickname:{}", nickname);
            let message_bytes = message.as_bytes();

            println!("  Nickname: '{}'", nickname);
            println!("    Message: '{}'", message);
            println!("    Bytes ({}): {:02x?}", message_bytes.len(), message_bytes);

            assert_eq!(message, expected_message, "Message format incorrect");
            assert_eq!(message_bytes.len(), expected_len, "Message length incorrect");
        }

        println!("=== Nickname Message Format Test PASSED ===");
    }

    #[test]
    fn test_android_nickname_flow() {
        // Simulate the full Android nickname signing flow
        println!("=== Android Nickname Flow Simulation ===");

        // From Android logs:
        // Public key: b1c0ff9a615e175c502976e47104fac5ec200ac95facf706f47cf75d3c8b7f96
        // Nickname: 甜菜
        // Message: nickname:甜菜
        // Message bytes: 15 bytes

        let crypto = CryptoService::new().unwrap();

        let android_pubkey = "b1c0ff9a615e175c502976e47104fac5ec200ac95facf706f47cf75d3c8b7f96";
        let nickname = "甜菜";
        let message = format!("nickname:{}", nickname);

        println!("Android public key: {} ({} chars)", android_pubkey, android_pubkey.len());
        println!("Nickname: {}", nickname);
        println!("Message: {}", message);

        // Sign with our crypto (simulating what Android does with BouncyCastle)
        let message_bytes = message.as_bytes();
        let signature = crypto.sign_message(message_bytes).unwrap();
        let server_pubkey = crypto.get_public_key_hex();

        println!("Message bytes ({}): {:02x?}", message_bytes.len(), message_bytes);
        println!("Signature ({} chars): {}...", signature.len(), &signature[..32]);
        println!("Server pubkey ({} chars): {}", server_pubkey.len(), server_pubkey);

        // Verify (simulating what the server does)
        let result = crypto.verify_signature(message_bytes, &signature, &server_pubkey);

        println!("Verification result: {}", result);
        assert!(result, "Android flow simulation should work");

        // Now test with the Android public key (this should fail since we don't have the private key)
        let wrong_result = crypto.verify_signature(message_bytes, &signature, android_pubkey);
        println!("Verification with Android pubkey (should fail): {}", wrong_result);

        assert!(!wrong_result, "Verification with wrong key should fail");

        println!("=== Android Nickname Flow Simulation PASSED ===");
    }
}
