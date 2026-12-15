package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.dto.RefreshSessionRequest
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.TokenStorage
import javax.inject.Inject

class SessionRepositoryImpl @Inject constructor(
    private val apiProvider: IdentityApiProvider,
    private val tokenStorage: TokenStorage,
) : SessionRepository {
    override suspend fun getSession() = apiProvider.services().session.getSession().requireBody()
    override suspend fun refreshSession(request: RefreshSessionRequest): dev.mobileidentitylab.data.remote.dto.SessionResponse {
        val refreshToken = checkNotNull(tokenStorage.refreshToken()) { "No refresh token is available in memory" }
        return apiProvider.services().session.refreshSession(request.copy(refreshToken = refreshToken)).requireBody()
    }
    override suspend fun logout() = apiProvider.services().session.logout().requireBody()
}
