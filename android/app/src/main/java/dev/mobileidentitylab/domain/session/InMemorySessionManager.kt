package dev.mobileidentitylab.domain.session

import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.model.TokenStorageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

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
    suspend fun acceptSession(response: SessionResponse, mode: TokenStorageMode)
    suspend fun endSession(status: String, message: String)
    suspend fun clear()
}

data class SessionSnapshot(
    val status: String = "anonymous",
    val userId: String? = null,
    val message: String = "No session",
    val authenticated: Boolean = false,
    val simulated: Boolean = true,
    val requiresMfa: Boolean = false,
    val challengeId: String? = null,
)

@Singleton
class InMemorySessionManager @Inject constructor(private val tokenStorage: TokenStorage) : SessionManager {
    private val mutableState = MutableStateFlow(SessionSnapshot())
    override val state: StateFlow<SessionSnapshot> = mutableState.asStateFlow()

    override suspend fun acceptSession(response: SessionResponse, mode: TokenStorageMode) {
        if (response.requiresMfa) tokenStorage.clear()
        else if (response.accessToken != null || response.refreshToken != null) tokenStorage.save(response.accessToken, response.refreshToken, mode)
        mutableState.value = SessionSnapshot(response.sessionStatus, response.userId, response.message, response.authenticated, response.simulated, response.requiresMfa, response.challengeId)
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
