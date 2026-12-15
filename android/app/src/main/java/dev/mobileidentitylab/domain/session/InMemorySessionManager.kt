package dev.mobileidentitylab.domain.session

import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.model.TokenStorageMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

interface TokenStorage {
    suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode): String
    suspend fun clear()
}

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
)

@Singleton
class InMemoryTokenStorage @Inject constructor() : TokenStorage {
    private var memoryTokens: Pair<String?, String?>? = null
    override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode): String = when (mode) {
        TokenStorageMode.IN_MEMORY -> { memoryTokens = accessToken to refreshToken; "Tokens held in app memory (simulated lab tokens)" }
        TokenStorageMode.DATASTORE -> { memoryTokens = null; "DataStore adapter is a stub; tokens were not persisted" }
        TokenStorageMode.KEYSTORE_ENCRYPTED_DATASTORE -> { memoryTokens = null; "Keystore encrypted DataStore adapter is a stub; tokens were not persisted" }
    }
    override suspend fun clear() { memoryTokens = null }
}

@Singleton
class InMemorySessionManager @Inject constructor(private val tokenStorage: TokenStorage) : SessionManager {
    private val mutableState = MutableStateFlow(SessionSnapshot())
    override val state: StateFlow<SessionSnapshot> = mutableState.asStateFlow()

    override suspend fun acceptSession(response: SessionResponse, mode: TokenStorageMode) {
        if (response.accessToken != null || response.refreshToken != null) tokenStorage.save(response.accessToken, response.refreshToken, mode)
        mutableState.value = SessionSnapshot(response.sessionStatus, response.userId, response.message, response.authenticated, response.simulated, response.requiresMfa)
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
