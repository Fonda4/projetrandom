package com.riftbound.vault.data.local

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.Security
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretStore {
    fun readProxyApiKey(): String
    fun writeProxyApiKey(value: String)
}

class InMemorySecretStore(initialValue: String = "") : SecretStore {
    @Volatile
    private var apiKey: String = initialValue

    override fun readProxyApiKey(): String = apiKey

    override fun writeProxyApiKey(value: String) {
        apiKey = value
    }
}

/**
 * Encrypts sensitive user secrets (such as custom proxy API keys) with an Android Keystore
 * 256-bit AES/GCM key and persists ciphertext under `noBackupFilesDir`.
 */
class AndroidKeystoreSecretStore(context: Context) : SecretStore {

    private val appContext = context.applicationContext
    private val secretFile: File
        get() = File(appContext.noBackupFilesDir, SECRET_FILE_NAME)

    private val isRobolectric: Boolean
        get() = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    @Volatile
    private var testFallbackValue: String = ""

    @Synchronized
    override fun readProxyApiKey(): String {
        if (isRobolectric && Security.getProvider(ANDROID_KEYSTORE) == null) {
            return testFallbackValue
        }
        val file = secretFile
        if (!file.exists()) return ""
        return runCatching {
            val payload = file.readBytes()
            if (payload.size <= GCM_IV_LENGTH_BYTES) return ""
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        }.getOrDefault("")
    }

    @Synchronized
    override fun writeProxyApiKey(value: String) {
        val trimmed = value.trim()
        if (isRobolectric && Security.getProvider(ANDROID_KEYSTORE) == null) {
            testFallbackValue = trimmed
            return
        }
        val file = secretFile
        if (trimmed.isEmpty()) {
            if (file.exists()) file.delete()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(trimmed.toByteArray(StandardCharsets.UTF_8))
        val output = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, output, 0, iv.size)
        System.arraycopy(ciphertext, 0, output, iv.size, ciphertext.size)
        file.parentFile?.mkdirs()
        file.writeBytes(output)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "riftbound_vault_proxy_secret_v1"
        private const val SECRET_FILE_NAME = "proxy_api_key.enc"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}
