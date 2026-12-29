package com.user.ledgerly.imap

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores IMAP credentials encrypted with an Android Keystore AES/GCM key.
 * Designed so first save, missing keys, or corrupted entries never crash the app.
 * Never logs credential values.
 */
@Singleton
class EmailCredentialStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun save(credentials: EmailAccountRepository.EmailCredentials): Boolean {
        return try {
            val email = credentials.emailAddress.trim()
            val provider = credentials.provider.trim().lowercase().ifBlank { "gmail" }
            val password = credentials.appPassword.filterNot { it.isWhitespace() }

            val encryptedPassword = encrypt(password)
            prefs.edit()
                .putString(KEY_EMAIL, email)
                .putString(KEY_PROVIDER, provider)
                .putString(KEY_PASSWORD_CIPHER, encryptedPassword.cipherText)
                .putString(KEY_PASSWORD_IV, encryptedPassword.iv)
                .apply()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save email credentials: ${e::class.java.simpleName}")
            false
        }
    }

    fun read(): EmailAccountRepository.EmailCredentials? {
        return try {
            val email = prefs.getString(KEY_EMAIL, null) ?: return null
            val provider = prefs.getString(KEY_PROVIDER, "gmail") ?: "gmail"
            val cipherText = prefs.getString(KEY_PASSWORD_CIPHER, null) ?: return null
            val iv = prefs.getString(KEY_PASSWORD_IV, null) ?: return null

            val password = decrypt(cipherText, iv) ?: return null
            EmailAccountRepository.EmailCredentials(
                appPassword = password,
                emailAddress = email,
                provider = provider
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read email credentials: ${e::class.java.simpleName}")
            // Clear unreadable/corrupted entry so the user can reconnect cleanly
            clear()
            null
        }
    }

    fun hasCredentials(): Boolean {
        return try {
            prefs.contains(KEY_EMAIL) &&
                prefs.contains(KEY_PASSWORD_CIPHER) &&
                prefs.contains(KEY_PASSWORD_IV)
        } catch (e: Exception) {
            false
        }
    }

    fun clear() {
        try {
            prefs.edit().clear().apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear email credentials: ${e::class.java.simpleName}")
        }
    }

    private data class EncryptedPayload(val cipherText: String, val iv: String)

    private fun encrypt(plainText: String): EncryptedPayload {
        val secretKey = getOrCreateKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return EncryptedPayload(
            cipherText = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        )
    }

    private fun decrypt(cipherText: String, ivBase64: String): String? {
        val secretKey = getExistingKey() ?: return null
        val cipherBytes = Base64.decode(cipherText, Base64.NO_WRAP)
        val ivBytes = Base64.decode(ivBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, ivBytes))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun getExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        return entry?.secretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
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
        private const val TAG = "EmailCredentialStore"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "ledgerly_email_imap_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH = 128

        private const val PREFS_NAME = "ledgerly_email_credentials"
        private const val KEY_EMAIL = "email_address"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_PASSWORD_CIPHER = "password_cipher"
        private const val KEY_PASSWORD_IV = "password_iv"
    }
}
