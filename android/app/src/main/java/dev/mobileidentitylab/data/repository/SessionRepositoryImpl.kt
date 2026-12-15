package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.dto.RefreshSessionRequest
import dev.mobileidentitylab.domain.repository.SessionRepository
import javax.inject.Inject

class SessionRepositoryImpl @Inject constructor(private val apiProvider: IdentityApiProvider) : SessionRepository {
    override suspend fun getSession() = apiProvider.services().session.getSession().requireBody()
    override suspend fun refreshSession(request: RefreshSessionRequest) = apiProvider.services().session.refreshSession(request).requireBody()
    override suspend fun logout() = apiProvider.services().session.logout().requireBody()
}
