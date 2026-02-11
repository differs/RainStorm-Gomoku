package com.gomoku.client.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import java.security.spec.KeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import timber.log.Timber

@Singleton
class SecureKeyStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "SecureKeyStorage"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "GomokuPrivateKeyEncryption"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        private const val GCM_TAG_SIZE = 128
    }

    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
        load(null)
    }

    init {
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            Timber.tag(TAG).d("🔐 Creating new AES key in Android Keystore")
            createAesKey()
        } else {
            Timber.tag(TAG).d("🔐 AES key already exists in Android Keystore")
        }
    }

    private fun createAesKey() {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )

        val keyGenSpec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationValidityDurationSeconds(30)
            .setInvalidatedByBiometricEnrollment(true)  // 只有已注册的生物识别才能使用
            .build()

        keyGenerator.init(keyGenSpec)
        keyGenerator.generateKey()
        Timber.tag(TAG).d("🔐 AES key created with user authentication (30s validity, biometric-enrollment protection)")
    }

    private fun getSecretKey(): SecretKey {
        return (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
    }

    /**
     * 加密数据
     * @throws java.security.InvalidKeyException 如果用户未认证或认证已过期
     */
    fun encrypt(data: ByteArray): String {
        Timber.tag(TAG).d("🔐 encrypt() called, data.size=${data.size}")
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            Timber.tag(TAG).d("🔐 cipher created, initializing for encryption...")
            cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
            Timber.tag(TAG).d("🔐 cipher initialized for encryption")

            val iv = cipher.iv
            Timber.tag(TAG).d("🔐 IV size=${iv.size}")
            Timber.tag(TAG).d("🔐 Calling doFinal()...")
            val encrypted = cipher.doFinal(data)
            Timber.tag(TAG).d("🔐 doFinal() success, encrypted.size=${encrypted.size}")

            // 组合 IV + 加密数据
            val combined = ByteArray(iv.size + encrypted.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)

            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (e: javax.crypto.BadPaddingException) {
            Timber.tag(TAG).e("🔐❌ Encryption failed: BadPaddingException - likely authentication expired")
            Timber.tag(TAG).e("🔐❌ Exception: ${e.message}")
            throw java.security.InvalidKeyException("User authentication required or expired", e)
        } catch (e: javax.crypto.IllegalBlockSizeException) {
            Timber.tag(TAG).e("🔐❌ Encryption failed: IllegalBlockSizeException")
            Timber.tag(TAG).e("🔐❌ Exception: ${e.message}")
            throw java.security.InvalidKeyException("Encryption failed", e)
        } catch (e: java.security.InvalidKeyException) {
            Timber.tag(TAG).e("🔐❌ Encryption failed: InvalidKeyException - ${e.message}")
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e("🔐❌ Encryption failed: ${e.message}")
            Timber.tag(TAG).e("🔐❌ Exception type: ${e::class.simpleName}")
            throw java.security.InvalidKeyException("Unknown encryption error", e)
        }
    }

    /**
     * 解密数据
     * @throws java.security.InvalidKeyException 如果用户未认证或认证已过期
     */
    fun decrypt(encryptedData: String): ByteArray {
        return try {
            val combined = Base64.decode(encryptedData, Base64.NO_WRAP)

            // 提取 IV
            val iv = ByteArray(IV_SIZE)
            System.arraycopy(combined, 0, iv, 0, IV_SIZE)

            // 提取加密数据
            val encrypted = ByteArray(combined.size - IV_SIZE)
            System.arraycopy(combined, IV_SIZE, encrypted, 0, encrypted.size)

            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_SIZE, iv)
            Timber.tag(TAG).d("🔐 cipher initialized for decryption")
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec)

            Timber.tag(TAG).d("🔐 Calling doFinal() for decryption...")
            cipher.doFinal(encrypted)
        } catch (e: android.security.keystore.UserNotAuthenticatedException) {
            Timber.tag(TAG).e("🔐❌ Decryption failed: UserNotAuthenticatedException - user needs to authenticate")
            throw java.security.InvalidKeyException("User authentication required", e)
        } catch (e: javax.crypto.BadPaddingException) {
            Timber.tag(TAG).e("🔐❌ Decryption failed: BadPaddingException - likely authentication expired")
            throw java.security.InvalidKeyException("User authentication required or expired", e)
        } catch (e: javax.crypto.IllegalBlockSizeException) {
            Timber.tag(TAG).e("🔐❌ Decryption failed: IllegalBlockSizeException")
            throw java.security.InvalidKeyException("Decryption failed", e)
        } catch (e: java.security.InvalidKeyException) {
            Timber.tag(TAG).e("🔐❌ Decryption failed: InvalidKeyException - ${e.message}")
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e("🔐❌ Decryption failed: ${e.message}")
            throw java.security.InvalidKeyException("Unknown decryption error", e)
        }
    }

    fun isKeyExist(): Boolean {
        return keyStore.containsAlias(KEY_ALIAS)
    }

    fun deleteKey() {
        if (keyStore.containsAlias(KEY_ALIAS)) {
            Timber.tag(TAG).d("🔐🗑️ Deleting AES key from Android Keystore")
            keyStore.deleteEntry(KEY_ALIAS)
            Timber.tag(TAG).d("🔐🗑️ AES key deleted, will recreate on next use")
        }
    }

    fun recreateKeyIfNeeded() {
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            Timber.tag(TAG).d("🔐🔄 Recreating AES key in Android Keystore")
            createAesKey()
        }
    }
}
