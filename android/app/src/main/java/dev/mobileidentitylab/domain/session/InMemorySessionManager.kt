package dev.mobileidentitylab.domain.session

import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.model.TokenStorageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

interface TokenStorage {
    suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode)
    suspend fun clear()
    suspend fun selectMode(mode: TokenStorageMode)
    suspend fun selectedMode(): TokenStorageMode
    suspend fun restore(): StoredTokens?
    fun accessToken(): String?
    fun refreshToken(): String?
}

data class StoredTokens(val accessToken: String, val refreshToken: String, val mode: TokenStorageMode)

interface SessionManager {
    val state: StateFlow<SessionSnapshot>
    suspend fun acceptSession(
        response: SessionResponse,
        mode: TokenStorageMode,
        expiresAt: TimeMark? = null,
    ): SessionSnapshot
    fun updateEmail(accountId: String, email: String)
    fun updateMfaStatus(userId: String?, enabled: Boolean)
    suspend fun endSession(status: String, message: String)
    suspend fun clear()
}

data class SessionSnapshot(
    val status: String = "anonymous",
    val userId: String? = null,
    val accountId: String? = null,
    val email: String? = null,
    val message: String = "No session",
    val authenticated: Boolean = false,
    val simulated: Boolean = true,
    val requiresMfa: Boolean = false,
    val challengeId: String? = null,
    val expiresAt: TimeMark? = null,
    val mfaEnabled: Boolean = false,
)

@Singleton
class InMemorySessionManager @Inject constructor(private val tokenStorage: TokenStorage) : SessionManager {
    private val mutableState = MutableStateFlow(SessionSnapshot())
    override val state: StateFlow<SessionSnapshot> = mutableState.asStateFlow()

    override suspend fun acceptSession(
        response: SessionResponse,
        mode: TokenStorageMode,
        expiresAt: TimeMark?,
    ): SessionSnapshot {
        val deadline = expiresAt ?: response.expiresInSeconds?.let { TimeSource.Monotonic.markNow() + it.seconds }
        if (response.requiresMfa) {
            tokenStorage.clear()
        } else if (response.accessToken != null || response.refreshToken != null) {
            tokenStorage.save(response.accessToken, response.refreshToken, mode)
        }
        val snapshot = SessionSnapshot(
            status = response.sessionStatus,
            userId = response.userId,
            accountId = response.accountId,
            email = response.email,
            message = response.message,
            authenticated = response.authenticated,
            simulated = response.simulated,
            requiresMfa = response.requiresMfa,
            challengeId = response.challengeId,
            expiresAt = deadline,
            mfaEnabled = response.mfaEnabled,
        )
        mutableState.value = snapshot
        return snapshot
    }

    override fun updateEmail(accountId: String, email: String) {
        mutableState.update { session ->
            if (session.authenticated && session.accountId == accountId) session.copy(userId = email, email = email)
            else session
        }
    }

    override fun updateMfaStatus(userId: String?, enabled: Boolean) {
        mutableState.update { session ->
            if (session.authenticated && (session.accountId ?: session.userId) == userId) session.copy(mfaEnabled = enabled) else session
        }
    }

    override suspend fun endSession(status: String, message: String) {
        tokenStorage.clear()
        mutableState.value = SessionSnapshot(status = status, message = message)
    }

    override suspend fun clear() {
        tokenStorage.clear()
        mutableState.value = SessionSnapshot(message = "Local credentials cleared")
    }
}
