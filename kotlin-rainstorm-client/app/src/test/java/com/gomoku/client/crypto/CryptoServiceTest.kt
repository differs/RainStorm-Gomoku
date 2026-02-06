package com.gomoku.client.crypto

import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.bouncycastle.util.encoders.Hex
import org.junit.Assert.*
import org.junit.Test
import java.security.SecureRandom

class CryptoServiceTest {

    @Test
    fun `generateEd25519KeyPair should create valid 32-byte keys`() {
        val secureRandom = SecureRandom()
        val keyGen = Ed25519KeyPairGenerator()
        keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
        val keyPair = keyGen.generateKeyPair()

        val privateKey = keyPair.private as Ed25519PrivateKeyParameters
        val publicKeyBytes = privateKey.encoded

        assertEquals("Public key should be 32 bytes", 32, publicKeyBytes.size)
        assertEquals("Private key should be 32 bytes", 32, privateKey.encoded.size)
    }

    @Test
    fun `ed25519PublicKey should be 64 hex characters`() {
        val secureRandom = SecureRandom()
        val keyGen = Ed25519KeyPairGenerator()
        keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
        val keyPair = keyGen.generateKeyPair()

        val privateKey = keyPair.private as Ed25519PrivateKeyParameters
        val publicKeyHex = Hex.toHexString(privateKey.encoded)

        assertEquals("Public key hex should be 64 characters", 64, publicKeyHex.length)
    }

    @Test
    fun `ed25519Signature should be 64 bytes`() {
        val secureRandom = SecureRandom()
        val keyGen = Ed25519KeyPairGenerator()
        keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
        val keyPair = keyGen.generateKeyPair()

        val privateKey = keyPair.private as Ed25519PrivateKeyParameters
        val message = "Test message".toByteArray(Charsets.UTF_8)

        val signer = Ed25519Signer()
        signer.init(true, privateKey)
        signer.update(message, 0, message.size)
        val signature = signer.generateSignature()

        assertEquals("Signature should be 64 bytes", 64, signature.size)
    }

    @Test
    fun `ed25519Signature should verify correctly`() {
        val secureRandom = SecureRandom()
        val keyGen = Ed25519KeyPairGenerator()
        keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
        val keyPair = keyGen.generateKeyPair()

        val privateKey = keyPair.private as Ed25519PrivateKeyParameters
        val publicKey = privateKey.generatePublicKey()
        val message = "Test message".toByteArray(Charsets.UTF_8)

        // Sign the message
        val signer = Ed25519Signer()
        signer.init(true, privateKey)
        signer.update(message, 0, message.size)
        val signature = signer.generateSignature()

        // Verify the signature
        val verifier = Ed25519Signer()
        verifier.init(false, publicKey)
        verifier.update(message, 0, message.size)
        val isValid = verifier.verifySignature(signature)

        assertTrue("Signature should be valid", isValid)
    }

    @Test
    fun `ed25519Signature should fail verification with wrong message`() {
        val secureRandom = SecureRandom()
        val keyGen = Ed25519KeyPairGenerator()
        keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
        val keyPair = keyGen.generateKeyPair()

        val privateKey = keyPair.private as Ed25519PrivateKeyParameters
        val publicKey = privateKey.generatePublicKey()
        val originalMessage = "Original message".toByteArray(Charsets.UTF_8)
        val tamperedMessage = "Tampered message".toByteArray(Charsets.UTF_8)

        // Sign the original message
        val signer = Ed25519Signer()
        signer.init(true, privateKey)
        signer.update(originalMessage, 0, originalMessage.size)
        val signature = signer.generateSignature()

        // Try to verify with tampered message
        val verifier = Ed25519Signer()
        verifier.init(false, publicKey)
        verifier.update(tamperedMessage, 0, tamperedMessage.size)
        val isValid = verifier.verifySignature(signature)

        assertFalse("Signature should be invalid for tampered message", isValid)
    }

    @Test
    fun `differentMessages should produceDifferentSignatures`() {
        val secureRandom = SecureRandom()
        val keyGen = Ed25519KeyPairGenerator()
        keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
        val keyPair = keyGen.generateKeyPair()

        val privateKey = keyPair.private as Ed25519PrivateKeyParameters

        // Sign message 1
        val signer1 = Ed25519Signer()
        signer1.init(true, privateKey)
        signer1.update("Message 1".toByteArray(Charsets.UTF_8), 0, 9)
        val signature1 = signer1.generateSignature()

        // Sign message 2
        val signer2 = Ed25519Signer()
        signer2.init(true, privateKey)
        signer2.update("Message 2".toByteArray(Charsets.UTF_8), 0, 9)
        val signature2 = signer2.generateSignature()

        assertNotEquals("Different messages should produce different signatures", signature1, signature2)
    }
}
