package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.data.remote.dto.RefreshSessionRequest
import dev.mobileidentitylab.data.remote.dto.SessionResponse

interface SessionRepository {
    suspend fun getSession(): SessionResponse
    suspend fun refreshSession(request: RefreshSessionRequest): SessionResponse
    suspend fun logout(): OperationResponse
}
