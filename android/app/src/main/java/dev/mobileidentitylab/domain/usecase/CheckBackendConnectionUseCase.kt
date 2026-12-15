package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.repository.IdentityRepository
import javax.inject.Inject

class CheckBackendConnectionUseCase @Inject constructor(
    private val repository: IdentityRepository,
) {
    suspend operator fun invoke(): BackendConnectionStatus = repository.checkBackendConnection()
}
