package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.domain.model.BackendConnectionStatus

interface IdentityRepository {
    suspend fun checkBackendConnection(): BackendConnectionStatus
}
