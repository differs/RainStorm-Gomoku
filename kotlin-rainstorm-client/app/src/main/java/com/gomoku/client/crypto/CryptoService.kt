package com.gomoku.client.crypto

import android.content.Context
import android.util.Base64
import android.util.Log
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

@Singleton
class CryptoService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val secureKeyStorage: SecureKeyStorage,
    private val keyUnlockManager: KeyUnlockManager
) {
    companion object {
        private const val TAG = "CryptoService"

        // 服务器根公钥（从服务器 config.yaml 复制）
        private const val SERVER_ROOT_PUBLIC_KEY = "410c0f5ea4a7b95657cb15b0e082bab0087494c462373a29ead51b37c746bcb3"
    }

    private val secureRandom = SecureRandom()

    fun generateKeyPair(): KeyPairResult {
        Log.d(TAG, "=== generateKeyPair() started ===")
        return try {
            // 1. 删除旧密钥
            Log.d(TAG, "Step 1: Deleting old key pair")
            deleteKeyPair()

            // 2. 生成 Ed25519 密钥对（使用 BouncyCastle 专用 API）
            Log.d(TAG, "Step 2: Creating Ed25519KeyPairGenerator")
            val keyGen = Ed25519KeyPairGenerator()
            keyGen.init(Ed25519KeyGenerationParameters(secureRandom))
            Log.d(TAG, "Step 3: Generating key pair")
            val keyPair = keyGen.generateKeyPair()
            Log.d(TAG, "Step 3: Key pair generated successfully")

            // 3. 提取公钥和私钥字节
            val privateKey = keyPair.private as Ed25519PrivateKeyParameters
            val publicKey = keyPair.public as Ed25519PublicKeyParameters
            val privateKeyBytes = privateKey.encoded
            val publicKeyBytes = publicKey.encoded
            Log.d(TAG, "Step 4: Public key bytes: ${publicKeyBytes.size}, Private key bytes: ${privateKeyBytes.size}")

            // 4. 加密存储私钥和公钥
            Log.d(TAG, "Step 5: Storing encrypted key pair")
            storeKeyPair(privateKeyBytes, publicKeyBytes)
            Log.d(TAG, "Step 5: Key pair stored encrypted")

            // 5. 返回公钥
            val publicKeyHex = Hex.toHexString(publicKeyBytes)
            Log.d(TAG, "Step 6: Public key hex: $publicKeyHex (length: ${publicKeyHex.length})")

            if (publicKeyHex.length != 64) {
                Log.w(TAG, "Warning: Public key length is ${publicKeyHex.length}, expected 64")
            }

            Log.d(TAG, "=== generateKeyPair() SUCCESS ===")
            KeyPairResult.Success(publicKeyHex)
        } catch (e: java.security.InvalidKeyException) {
            Log.e(TAG, "=== generateKeyPair() FAILED: InvalidKeyException - ${e.message} ===")
            KeyPairResult.Error("Authentication required: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "=== generateKeyPair() FAILED: ${e.message} ===", e)
            KeyPairResult.Error("Failed to generate key pair: ${e.message}")
        }
    }

    private fun storeKeyPair(privateKey: ByteArray, publicKey: ByteArray) {
        Log.d(TAG, "storeKeyPair() - encrypting")
        try {
            val encryptedPrivate = secureKeyStorage.encrypt(privateKey)
            val encryptedPublic = secureKeyStorage.encrypt(publicKey)

            val prefs = context.getSharedPreferences("gomoku_keys", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("encrypted_private_key", encryptedPrivate)
                .putString("encrypted_public_key", encryptedPublic)
                .apply()
            Log.d(TAG, "Encrypted keys stored in SharedPreferences")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to store encrypted keys: ${e.message}")
            throw e
        }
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

    fun getPublicKey(): String? {
        return try {
            val encryptedKeys = loadEncryptedKeys() ?: return null
            val publicKeyBytes = secureKeyStorage.decrypt(encryptedKeys.second)
            val hex = Hex.toHexString(publicKeyBytes)
            if (hex.length != 64) null else hex
        } catch (e: java.security.InvalidKeyException) {
            Log.e(TAG, "Failed to get public key: InvalidKeyException - ${e.message}")
            keyUnlockManager.lock()
            null
        } catch (e: Exception) {
            null
        }
    }

    fun getDecryptedPrivateKey(): Ed25519PrivateKeyParameters? {
        // Check if user is authenticated with biometrics
        if (!keyUnlockManager.isUnlocked.value) {
            Log.w(TAG, "Private key access denied - biometric authentication required")
            return null
        }

        return try {
            val encryptedKeys = loadEncryptedKeys() ?: return null
            val privateKeyBytes = secureKeyStorage.decrypt(encryptedKeys.first)
            Ed25519PrivateKeyParameters(privateKeyBytes)
        } catch (e: java.security.InvalidKeyException) {
            Log.e(TAG, "Failed to get decrypted private key: InvalidKeyException - ${e.message}")
            // 认证可能已过期，重置状态
            keyUnlockManager.lock()
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get decrypted private key: ${e.message}")
            null
        }
    }

    /**
     * 检查是否需要认证，如果需要则标记状态
     * @return true 如果已认证，false 如果需要认证（调用者应该触发生物识别）
     */
    fun ensureAuthenticated(): Boolean {
        if (keyUnlockManager.isUnlocked.value) {
            return true
        }
        // 返回 false 表示需要认证，调用方应该触发生物识别
        return false
    }

    fun isAuthenticated(): Boolean = keyUnlockManager.isUnlocked.value

    fun hasKeyPair(): Boolean {
        return loadEncryptedKeys() != null
    }

    fun deleteKeyPair() {
        Timber.tag(TAG).d("🔑🗑️ deleteKeyPair() - clearing shared preferences")
        context.getSharedPreferences("gomoku_keys", Context.MODE_PRIVATE).edit().clear().apply()
        // 同时删除 KeyStore 中的 AES 密钥，然后重新创建
        secureKeyStorage.deleteKey()
        secureKeyStorage.recreateKeyIfNeeded()
        Timber.tag(TAG).d("🔑🗑️ deleteKeyPair() completed")
        // 注意：不要在这里调用 lock()，因为 generateKeyPair() 会在之后重新设置认证状态
    }

    fun exportPrivateKey(): String? {
        // Require authentication
        if (!keyUnlockManager.isUnlocked.value) {
            Log.w(TAG, "Export private key denied - biometric authentication required")
            return null
        }

        return try {
            val encryptedKeys = loadEncryptedKeys() ?: return null
            // 解密后返回原始私钥（Base64 格式）
            val privateKeyBytes = secureKeyStorage.decrypt(encryptedKeys.first)
            Base64.encodeToString(privateKeyBytes, Base64.NO_WRAP)
        } catch (e: java.security.InvalidKeyException) {
            Log.e(TAG, "Failed to export private key: InvalidKeyException - ${e.message}")
            keyUnlockManager.lock()
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export private key: ${e.message}")
            null
        }
    }

    fun exportPublicKey(): String? {
        return try {
            val encryptedKeys = loadEncryptedKeys() ?: return null
            // 解密后返回原始公钥（Base64 格式）
            val publicKeyBytes = secureKeyStorage.decrypt(encryptedKeys.second)
            Base64.encodeToString(publicKeyBytes, Base64.NO_WRAP)
        } catch (e: java.security.InvalidKeyException) {
            Log.e(TAG, "Failed to export public key: InvalidKeyException - ${e.message}")
            keyUnlockManager.lock()
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export public key: ${e.message}")
            null
        }
    }

    fun importPrivateKey(base64Key: String): Boolean {
        return try {
            Log.d(TAG, "importPrivateKey() started")
            val privateKeyBytes = Base64.decode(base64Key, Base64.NO_WRAP)
            if (privateKeyBytes.size != 32) {
                Log.e(TAG, "Invalid private key length: ${privateKeyBytes.size}, expected 32")
                return false
            }
            val privateKey = Ed25519PrivateKeyParameters(privateKeyBytes)
            val publicKeyBytes = privateKey.encoded

            // 导入时重新用 AES 加密
            storeKeyPair(privateKeyBytes, publicKeyBytes)
            Log.d(TAG, "Private key imported and encrypted successfully")
            true
        } catch (e: java.security.InvalidKeyException) {
            Log.e(TAG, "Import failed: InvalidKeyException - ${e.message}")
            keyUnlockManager.lock()
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import private key: ${e.message}")
            false
        }
    }

    fun signMessage(message: String): String? {
        // Check if user is authenticated with biometrics
        if (!keyUnlockManager.isUnlocked.value) {
            Log.w(TAG, "Signing denied - biometric authentication required")
            return null
        }

        return try {
            val privateKey = getDecryptedPrivateKey() ?: return null

            val dataToSign = message.toByteArray(Charsets.UTF_8)
            val signer: Signer = Ed25519Signer()
            signer.init(true, privateKey)
            signer.update(dataToSign, 0, dataToSign.size)
            val signature = signer.generateSignature()

            Log.d(TAG, "Signed message, signature size: ${signature.size}")
            Hex.toHexString(signature)
        } catch (e: java.security.InvalidKeyException) {
            Log.e(TAG, "Signing failed: InvalidKeyException - ${e.message}")
            keyUnlockManager.lock()
            null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sign message: ${e.message}")
            null
        }
    }

    fun verifyServerSignature(
        ephemeralPublicKey: String,
        signature: String,
        playerId: String
    ): Boolean {
        return try {
            Log.d(TAG, "=== verifyServerSignature() ===")
            Log.d(TAG, "ephemeralPublicKey: $ephemeralPublicKey (len=${ephemeralPublicKey.length})")
            Log.d(TAG, "playerId: $playerId (len=${playerId.length})")
            Log.d(TAG, "signature: $signature (len=${signature.length})")

            // 1. 解析服务器根公钥
            val publicKeyBytes = Hex.decode(SERVER_ROOT_PUBLIC_KEY)
            Log.d(TAG, "SERVER_ROOT_PUBLIC_KEY loaded: ${SERVER_ROOT_PUBLIC_KEY.take(16)}... (len=${SERVER_ROOT_PUBLIC_KEY.length})")
            if (publicKeyBytes.size != 32) {
                Log.e(TAG, "Invalid server root public key length: ${publicKeyBytes.size}")
                return false
            }

            val publicKey = Ed25519PublicKeyParameters(publicKeyBytes)

            // 2. 待验证数据：ephemeralPublicKey 的原始字节（服务器只签名这个）
            val ephemeralPubBytes = Hex.decode(ephemeralPublicKey)
            Log.d(TAG, "ephemeralPubBytes decoded: size=${ephemeralPubBytes.size}")
            if (ephemeralPubBytes.size != 32) {
                Log.e(TAG, "Invalid ephemeral public key length: ${ephemeralPubBytes.size}")
                return false
            }

            // 3. 解析签名
            val signatureBytes = Hex.decode(signature)
            Log.d(TAG, "signatureBytes decoded: size=${signatureBytes.size}")
            if (signatureBytes.size != 64) {
                Log.e(TAG, "Invalid signature length: ${signatureBytes.size}, expected 64")
                return false
            }

            // 4. 使用 Ed25519Signer 进行验证（只验证 ephemeralPublicKey 字节）
            Log.d(TAG, "Verifying signature...")
            val verifier = Ed25519Signer()
            verifier.init(false, publicKey)
            verifier.update(ephemeralPubBytes, 0, ephemeralPubBytes.size)

            val isValid = verifier.verifySignature(signatureBytes)
            Log.d(TAG, "=== verifyServerSignature result: $isValid ===")
            isValid
        } catch (e: Exception) {
            Log.e(TAG, "Failed to verify server signature: ${e.message}", e)
            false
        }
    }
}

sealed class KeyPairResult {
    data class Success(val publicKey: String) : KeyPairResult()
    data class Error(val message: String) : KeyPairResult()
}
