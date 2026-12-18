package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.domain.model.BackendConnectionStatus

interface DeveloperToolsRepository {
    suspend fun checkBackendConnection(): BackendConnectionStatus
    val backendUrl: String
    fun prepareBackend(baseUrl: String): PreparedBackend
    suspend fun getCapabilities(): Map<String, String>
    suspend fun expireSession(): OperationResponse
    suspend fun revokeSession(): OperationResponse
    suspend fun resetLab(): OperationResponse
}

/** A validated backend ready to install after the old credentials have been cleared. */
class PreparedBackend(val url: String, val activate: () -> Unit)
