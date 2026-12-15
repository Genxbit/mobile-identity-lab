package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiService
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.repository.IdentityRepository
import java.io.IOException
import javax.inject.Inject

class IdentityRepositoryImpl @Inject constructor(
    private val api: IdentityApiService,
) : IdentityRepository {
    override suspend fun checkBackendConnection(): BackendConnectionStatus {
        val response = api.getBackendStatus()
        if (!response.isSuccessful) {
            throw IOException("Backend returned HTTP ${response.code()}")
        }

        val status = response.body()?.get("status")?.asString ?: "unknown"
        return if (status == "ok") {
            BackendConnectionStatus.Available(response.code())
        } else {
            BackendConnectionStatus.Unavailable("Backend reported status: $status")
        }
    }
}
