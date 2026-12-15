package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.CapabilitiesResponse
import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.domain.model.BackendConnectionStatus

interface DeveloperToolsRepository {
    suspend fun checkBackendConnection(): BackendConnectionStatus
    fun configureBaseUrl(baseUrl: String)
    suspend fun getCapabilities(): CapabilitiesResponse
    suspend fun expireSession(): OperationResponse
    suspend fun revokeSession(): OperationResponse
    suspend fun resetLab(): OperationResponse
}
