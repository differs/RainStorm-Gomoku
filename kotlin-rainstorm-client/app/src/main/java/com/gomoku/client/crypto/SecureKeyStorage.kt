package com.gomoku.client.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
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
            .setUserAuthenticationRequired(false)
            .build()

        keyGenerator.init(keyGenSpec)
        keyGenerator.generateKey()
        Timber.tag(TAG).d("🔐 AES key created")
    }

    private fun getSecretKey(): SecretKey {
        return (keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry).secretKey
    }

    fun encrypt(data: ByteArray): String {
        Timber.tag(TAG).d("🔐 encrypt() called, data.size=${data.size}")
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            Timber.tag(TAG).d("🔐 cipher created, initializing...")
            cipher.init(Cipher.ENCRYPT_MODE, getSecretKey())
            Timber.tag(TAG).d("🔐 cipher initialized")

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
        } catch (e: Exception) {
            Timber.tag(TAG).e("🔐❌ Encryption failed: ${e.message}")
            Timber.tag(TAG).e("🔐❌ Exception type: ${e::class.simpleName}")
            e.printStackTrace()
            throw e
        }
    }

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
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey(), spec)

            cipher.doFinal(encrypted)
        } catch (e: Exception) {
            Log.e(TAG, "Decryption failed: ${e.message}")
            throw e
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
