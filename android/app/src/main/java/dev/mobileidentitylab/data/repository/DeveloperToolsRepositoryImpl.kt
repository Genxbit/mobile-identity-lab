package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import javax.inject.Inject

class DeveloperToolsRepositoryImpl @Inject constructor(private val apiProvider: IdentityApiProvider) : DeveloperToolsRepository {
    override val backendUrl: String get() = apiProvider.backendUrl

    override fun prepareBackend(baseUrl: String) = apiProvider.prepareBackend(baseUrl)

    override suspend fun checkBackendConnection(): BackendConnectionStatus {
        val response = apiProvider.services().backendTools.getHealth()
        val health = response.requireBody()
        return if (health.status == "ok") BackendConnectionStatus.Available(response.code())
        else BackendConnectionStatus.Unavailable("Backend reported status: ${health.status}")
    }

    override suspend fun getCapabilities() = apiProvider.services().backendTools.getCapabilities().requireBody().capabilities
    override suspend fun expireSession() = apiProvider.services().backendTools.expireSession().requireBody()
    override suspend fun revokeSession() = apiProvider.services().backendTools.revokeSession().requireBody()
    override suspend fun resetLab() = apiProvider.services().backendTools.resetLab().requireBody()
}
