package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.dto.RefreshSessionRequest
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.repository.StoredCredentialsUnavailableException
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.domain.session.TokenStorage
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.TimeMark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@Singleton
class SessionRepositoryImpl @Inject constructor(
    private val apiProvider: IdentityApiProvider,
    private val tokenStorage: TokenStorage,
    private val sessions: SessionManager,
) : SessionRepository {
    private val mutex = Mutex()

    override suspend fun <T> withSessionAccess(action: suspend () -> T): T = mutex.withLock { action() }

    override suspend fun getSession() = apiProvider.services().session.getSession().requireBody()

    override suspend fun restoreSession(rotate: Boolean): Unit = withSessionAccess {
        val stored = try {
            tokenStorage.restore()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            throw StoredCredentialsUnavailableException(error)
        } ?: return@withSessionAccess

        val current = try {
            getSession()
        } catch (error: ApiResponseException) {
            if (error.statusCode != 401) throw error
            sessions.clear()
            return@withSessionAccess
        }

        if (current.sessionStatus == "anonymous") {
            try {
                refresh(rotate)
            } catch (error: ApiResponseException) {
                if (error.statusCode != 401) throw error
            }
        } else {
            sessions.acceptSession(current.copy(accessToken = null, refreshToken = null), stored.mode)
        }
    }

    override suspend fun refreshSession(rotate: Boolean, expectedExpiry: TimeMark?): SessionSnapshot = withSessionAccess {
        val current = sessions.state.value
        if (expectedExpiry != null && (!current.authenticated || current.expiresAt != expectedExpiry)) current
        else refresh(rotate)
    }

    private suspend fun refresh(rotate: Boolean): SessionSnapshot {
        val mode = tokenStorage.selectedMode()
        val refreshToken = checkNotNull(tokenStorage.refreshToken()) { "No refresh token is available in memory" }
        val request = RefreshSessionRequest(rotateRefreshToken = rotate, refreshToken = refreshToken)
        return try {
            val response = apiProvider.services().session.refreshSession(request).requireBody()
            sessions.acceptSession(response, mode)
        } catch (error: ApiResponseException) {
            if (error.statusCode == 401) sessions.clear()
            throw error
        }
    }

    override suspend fun signOut(): Unit = withSessionAccess {
        var status: String? = null
        var message = ""
        try {
            val result = apiProvider.services().session.logout().requireBody()
            status = result.sessionStatus
            message = result.message
        } finally {
            withContext(NonCancellable) {
                val endStatus = status
                if (endStatus == null) sessions.clear() else sessions.endSession(endStatus, message)
            }
        }
    }

    override suspend fun clearCredentials() = withSessionAccess { sessions.clear() }
}
