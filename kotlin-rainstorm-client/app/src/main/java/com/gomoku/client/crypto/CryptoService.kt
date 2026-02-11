package com.gomoku.client.crypto

import android.content.Context
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import org.bouncycastle.crypto.Signer
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.bouncycastle.util.encoders.Hex
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

/**
 * 未认证异常 - 抛出此异常表示需要用户认证才能继续操作
 */
class KeyNotAuthenticatedException(message: String) : Exception(message)

/**
 * 密钥对生成结果
 */
sealed class KeyPairResult {
    data class Success(val publicKey: String) : KeyPairResult()
    data class Error(val message: String) : KeyPairResult()
}

@Singleton
class CryptoService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val secureKeyStorage: SecureKeyStorage,
    private val keyUnlockManager: KeyUnlockManager
) {
    companion object {
        private const val TAG = "CryptoService"
        private const val SERVER_ROOT_PUBLIC_KEY = "410c0f5ea4a7b95657cb15b0e082bab0087494c462373a29ead51b37c746bcb3"
    }

    private val secureRandom = SecureRandom()

    /**
     * 获取公钥
     * @return 公钥的十六进制字符串，如果未认证则返回 null
     */
    fun getPublicKey(): String? {
        if (!keyUnlockManager.isUnlocked.value) {
            Timber.tag(TAG).w("User not authenticated, returning null")
            return null
        }

        val encryptedKeys = loadEncryptedKeys() ?: run {
            Timber.tag(TAG).w("No key pair exists")
            return null
        }
        return try {
            val publicKeyBytes = secureKeyStorage.decrypt(encryptedKeys.second)
            val hex = Hex.toHexString(publicKeyBytes)
            if (hex.length != 64) {
                Timber.tag(TAG).w("Invalid public key length: ${hex.length}")
                return null
            }
            hex
        } catch (e: java.security.InvalidKeyException) {
            Timber.tag(TAG).e("🔐 Failed to get public key: ${e.message}")
            // 认证可能已过期，将 KeyUnlockManager 设为锁定状态
            keyUnlockManager.lock()
            null
        } catch (e: Exception) {
            Timber.tag(TAG).e("🔐 Failed to get public key: ${e.message}")
            null
        }
    }

    /**
     * 检查是否可以获取公钥（不抛出异常）
     */
    fun canGetPublicKey(): Boolean {
        return keyUnlockManager.isUnlocked.value && loadEncryptedKeys() != null
    }

    fun generateKeyPair(): KeyPairResult {
        Timber.tag(TAG).d("=== generateKeyPair() started ===")
        return try {
            deleteKeyPair()
            val keyGen = Ed25519KeyPairGenerator()
            keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
            val keyPair = keyGen.generateKeyPair()
            val privateKey = keyPair.private as Ed25519PrivateKeyParameters
            val publicKey = keyPair.public as Ed25519PublicKeyParameters
            storeKeyPair(privateKey.encoded, publicKey.encoded)
            Timber.tag(TAG).d("=== generateKeyPair() SUCCESS ===")
            KeyPairResult.Success(Hex.toHexString(publicKey.encoded))
        } catch (e: KeyNotAuthenticatedException) {
            Timber.tag(TAG).e("=== generateKeyPair() FAILED: Authentication required ===")
            KeyPairResult.Error("Authentication required")
        } catch (e: Exception) {
            Timber.tag(TAG).e("=== generateKeyPair() FAILED: ${e.message} ===", e)
            KeyPairResult.Error("Failed to generate key pair: ${e.message}")
        }
    }

    private fun storeKeyPair(privateKey: ByteArray, publicKey: ByteArray) {
        val encryptedPrivate = secureKeyStorage.encrypt(privateKey)
        val encryptedPublic = secureKeyStorage.encrypt(publicKey)
        context.getSharedPreferences("gomoku_keys", Context.MODE_PRIVATE).edit()
            .putString("encrypted_private_key", encryptedPrivate)
            .putString("encrypted_public_key", encryptedPublic)
            .apply()
    }

    private fun loadEncryptedKeys(): Pair<String, String>? {
        val prefs = context.getSharedPreferences("gomoku_keys", Context.MODE_PRIVATE)
        val encryptedPrivate = prefs.getString("encrypted_private_key", null)
        val encryptedPublic = prefs.getString("encrypted_public_key", null)
        return if (encryptedPrivate != null && encryptedPublic != null) {
            Pair(encryptedPrivate, encryptedPublic)
        } else {
            null
        }
    }

    fun getDecryptedPrivateKey(): Ed25519PrivateKeyParameters? {
        if (!keyUnlockManager.isUnlocked.value) {
            Timber.tag(TAG).w("Private key access denied - biometric authentication required")
            return null
        }
        return try {
            val encryptedKeys = loadEncryptedKeys() ?: return null
            val privateKeyBytes = secureKeyStorage.decrypt(encryptedKeys.first)
            Ed25519PrivateKeyParameters(privateKeyBytes)
        } catch (e: Exception) {
            Timber.tag(TAG).e("Failed to get decrypted private key: ${e.message}")
            null
        }
    }

    fun isAuthenticated(): Boolean = keyUnlockManager.isUnlocked.value

    fun hasKeyPair(): Boolean = loadEncryptedKeys() != null

    fun deleteKeyPair() {
        context.getSharedPreferences("gomoku_keys", Context.MODE_PRIVATE).edit().clear().apply()
        secureKeyStorage.deleteKey()
        secureKeyStorage.recreateKeyIfNeeded()
    }

    fun exportPrivateKey(): String? {
        if (!keyUnlockManager.isUnlocked.value) {
            return null
        }
        return try {
            val encryptedKeys = loadEncryptedKeys() ?: return null
            Base64.encodeToString(secureKeyStorage.decrypt(encryptedKeys.first), Base64.NO_WRAP)
        } catch (e: Exception) {
            Timber.tag(TAG).e("Failed to export private key: ${e.message}")
            null
        }
    }

    fun exportPublicKey(): String? {
        if (!keyUnlockManager.isUnlocked.value) {
            return null
        }
        return try {
            val encryptedKeys = loadEncryptedKeys() ?: return null
            Base64.encodeToString(secureKeyStorage.decrypt(encryptedKeys.second), Base64.NO_WRAP)
        } catch (e: Exception) {
            Timber.tag(TAG).e("Failed to export public key: ${e.message}")
            null
        }
    }

    fun importPrivateKey(base64Key: String): Boolean {
        return try {
            val privateKeyBytes = Base64.decode(base64Key, Base64.NO_WRAP)
            if (privateKeyBytes.size != 32) return false
            val privateKey = Ed25519PrivateKeyParameters(privateKeyBytes)
            storeKeyPair(privateKeyBytes, privateKey.encoded)
            true
        } catch (e: Exception) {
            Timber.tag(TAG).e("Failed to import private key: ${e.message}")
            false
        }
    }

    fun signMessage(message: String): String? {
        if (!keyUnlockManager.isUnlocked.value) return null
        return try {
            val privateKey = getDecryptedPrivateKey() ?: return null
            val signer: Signer = Ed25519Signer()
            signer.init(true, privateKey)
            val bytes = message.toByteArray()
            signer.update(bytes, 0, bytes.size)
            Hex.toHexString(signer.generateSignature())
        } catch (e: Exception) {
            Timber.tag(TAG).e("Failed to sign message: ${e.message}")
            null
        }
    }

    fun verifyServerSignature(ephemeralPublicKey: String, signature: String, playerId: String): Boolean {
        return try {
            val publicKeyBytes = Hex.decode(SERVER_ROOT_PUBLIC_KEY)
            val publicKey = Ed25519PublicKeyParameters(publicKeyBytes)
            val ephemeralPubBytes = Hex.decode(ephemeralPublicKey)
            val signatureBytes = Hex.decode(signature)
            val verifier = Ed25519Signer()
            verifier.init(false, publicKey)
            verifier.update(ephemeralPubBytes, 0, ephemeralPubBytes.size)
            verifier.verifySignature(signatureBytes)
        } catch (e: Exception) {
            Timber.tag(TAG).e("Failed to verify server signature: ${e.message}", e)
            false
        }
    }
}
