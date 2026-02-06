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
        let sig_hex = match hex::decode(signature) {
            Ok(h) => h,
            Err(_) => return false,
        };
        let pub_hex = match hex::decode(pubkey) {
            Ok(h) => h,
            Err(_) => return false,
        };

        if sig_hex.len() != 64 || pub_hex.len() != 32 {
            return false;
        }

        let mut sig_bytes: [u8; 64] = [0u8; 64];
        sig_bytes.copy_from_slice(&sig_hex[..64]);

        let signature = Signature::from_bytes(&sig_bytes);
        let pk_bytes: [u8; 32] = match pub_hex[..32].try_into() {
            Ok(b) => b,
            Err(_) => return false,
        };
        let public_key: VerifyingKey = match VerifyingKey::from_bytes(&pk_bytes) {
            Ok(pk) => pk,
            Err(_) => return false,
        };

        public_key.verify(data, &signature).is_ok()
    }

    /// Rotate the ephemeral key pair.
    ///
    /// Generates a new ephemeral key pair for enhanced security.
    /// The old key is discarded and cannot be used for new signatures.
    pub fn rotate_ephemeral_key(&mut self) {
        let sk = SigningKey::generate(&mut OsRng);
        let vk = VerifyingKey::from(&sk);
        self.ephemeral_secret_key = sk;
        self.ephemeral_public_key = vk;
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
}
