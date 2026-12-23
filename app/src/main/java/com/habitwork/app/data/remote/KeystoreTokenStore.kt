package com.habitwork.app.data.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.habitwork.app.domain.social.SocialSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the session tokens encrypted with an AES-GCM key in the Android
 * Keystore. If the keystore is not available, the session stays in memory
 * only for this process; tokens are never written in plain text.
 */
class KeystoreTokenStore(context: Context) : TokenStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val _session = MutableStateFlow<SocialSession?>(null)
    override val session: StateFlow<SocialSession?> = _session

    init {
        _session.value = readStored()
    }

    override fun save(session: SocialSession) {
        _session.value = session
        try {
            val plain = json.encodeToString(session.toStored())
            val encrypted = encrypt(plain)
            prefs.edit().putString(KEY_SESSION, encrypted).apply()
        } catch (_: Throwable) {
            // Keep the session in memory only. Never store tokens in plain text.
            prefs.edit().remove(KEY_SESSION).apply()
        }
    }

    override fun clear() {
        _session.value = null
        prefs.edit().remove(KEY_SESSION).apply()
    }

    private fun readStored(): SocialSession? {
        return try {
            val encrypted = prefs.getString(KEY_SESSION, null) ?: return null
            val plain = decrypt(encrypted)
            json.decodeFromString<StoredSession>(plain).toSession()
        } catch (_: Throwable) {
            prefs.edit().remove(KEY_SESSION).apply()
            null
        }
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + body.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(body, 0, combined, 1 + iv.size, body.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String {
        val combined = Base64.decode(encoded, Base64.NO_WRAP)
        val ivSize = combined[0].toInt()
        val iv = combined.copyOfRange(1, 1 + ivSize)
        val body = combined.copyOfRange(1 + ivSize, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    @Serializable
    private data class StoredSession(
        val userId: String,
        val email: String,
        val username: String,
        val displayName: String,
        val accessToken: String,
        val refreshToken: String,
    )

    private fun SocialSession.toStored() = StoredSession(
        userId, email, username, displayName, accessToken, refreshToken,
    )

    private fun StoredSession.toSession() = SocialSession(
        userId, email, username, displayName, accessToken, refreshToken,
    )

    private companion object {
        const val PREFS_NAME = "habitwork_social_session"
        const val KEY_SESSION = "session"
        const val KEY_ALIAS = "habitwork_social_session_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
