package dev.mobileidentitylab.data.session

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.mobileidentitylab.data.remote.BackendOrigin
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.session.StoredTokens
import dev.mobileidentitylab.domain.session.TokenStorage
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

private val Context.sessionDataStore by preferencesDataStore(name = "identity_session")

@Singleton
class AndroidKeystoreTokenCipher @Inject constructor() {
    fun encrypt(value: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value)
        return ByteBuffer.allocate(4 + cipher.iv.size + encrypted.size)
            .putInt(cipher.iv.size).put(cipher.iv).put(encrypted).array()
    }

    fun decrypt(value: ByteArray): ByteArray {
        val buffer = ByteBuffer.wrap(value)
        val ivLength = buffer.int
        require(ivLength in 12..16 && buffer.remaining() > ivLength) { "Invalid encrypted token data" }
        val iv = ByteArray(ivLength).also(buffer::get)
        val encrypted = ByteArray(buffer.remaining()).also(buffer::get)
        return Cipher.getInstance(TRANSFORMATION).run {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            doFinal(encrypted)
        }
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
            generateKey()
        }
    }

    private companion object {
        const val KEY_ALIAS = "identity-session-aes"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

@Singleton
class AndroidTokenStorage @Inject constructor(
    @ApplicationContext context: Context,
    private val cipher: AndroidKeystoreTokenCipher,
    private val origin: BackendOrigin,
) : TokenStorage {
    private val store: DataStore<Preferences> = context.sessionDataStore
    @Volatile private var access: String? = null
    @Volatile private var refresh: String? = null
    @Volatile private var activeMode: TokenStorageMode? = null

    override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) {
        val backend = checkNotNull(origin.url).toString()
        val old = access to refresh
        val nextAccess = accessToken ?: old.first
        val nextRefresh = refreshToken ?: old.second
        check(!nextAccess.isNullOrBlank() && !nextRefresh.isNullOrBlank()) { "A complete token pair is required" }
        val targetMode = activeMode ?: mode
        val pair = "$nextAccess\u0000$nextRefresh"
        store.edit { preferences ->
            preferences.remove(TOKEN_PAIR)
            preferences[ACTIVE_MODE] = targetMode.name
            preferences[BACKEND] = backend
            when (targetMode) {
                TokenStorageMode.IN_MEMORY -> Unit
                TokenStorageMode.DATASTORE -> preferences[TOKEN_PAIR] = pair
                TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE -> {
                    preferences[TOKEN_PAIR] = Base64.encodeToString(cipher.encrypt(pair.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
                }
            }
        }
        access = nextAccess
        refresh = nextRefresh
        activeMode = targetMode
    }

    override suspend fun clear() {
        store.edit {
            it.remove(TOKEN_PAIR)
            it.remove(ACTIVE_MODE)
            it.remove(BACKEND)
        }
        access = null
        refresh = null
        activeMode = null
    }

    override suspend fun selectMode(mode: TokenStorageMode) {
        store.edit { it[SELECTED_MODE] = mode.name }
    }

    override suspend fun selectedMode(): TokenStorageMode = store.data.first()[SELECTED_MODE]?.toTokenStorageMode() ?: TokenStorageMode.IN_MEMORY

    override suspend fun restore(): StoredTokens? {
        val prefs = store.data.first()
        val storedMode = prefs[ACTIVE_MODE] ?: return null
        // Legacy pairs have no trustworthy origin and require a fresh sign-in.
        if (prefs[BACKEND] == null || prefs[BACKEND] != origin.url?.toString()) {
            clear()
            return null
        }
        val mode = storedMode.toTokenStorageMode() ?: run {
            clear()
            return null
        }
        val pair = try {
            when (mode) {
                TokenStorageMode.IN_MEMORY -> null
                TokenStorageMode.DATASTORE -> prefs[TOKEN_PAIR]?.let(::parsePair)
                TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE -> prefs[TOKEN_PAIR]?.let { encoded ->
                    parsePair(cipher.decrypt(Base64.decode(encoded, Base64.NO_WRAP)).toString(Charsets.UTF_8))
                }
            }
        } catch (_: Exception) {
            clear()
            throw IllegalStateException("Stored credentials cannot be decrypted; sign in again")
        }
        if (pair == null) {
            clear()
            return null
        }
        access = pair.first
        refresh = pair.second
        activeMode = mode
        return StoredTokens(pair.first, pair.second, mode)
    }

    override fun accessToken(): String? = access
    override fun refreshToken(): String? = refresh

    private fun String.toTokenStorageMode(): TokenStorageMode? = runCatching { TokenStorageMode.valueOf(this) }.getOrNull()

    private fun parsePair(value: String): Pair<String, String> {
        val parts = value.split('\u0000', limit = 2)
        require(parts.size == 2 && parts.all(String::isNotBlank)) { "Invalid stored token pair" }
        return parts[0] to parts[1]
    }

    private companion object {
        val SELECTED_MODE = stringPreferencesKey("selected_mode")
        val BACKEND = stringPreferencesKey("backend_origin")
        val ACTIVE_MODE = stringPreferencesKey("active_mode")
        val TOKEN_PAIR = stringPreferencesKey("token_pair")
    }
}
