package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.ProfileResponse
import dev.mobileidentitylab.data.repository.ApiResponseException
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.repository.ProfileRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import javax.inject.Inject

internal class LoadProtectedProfileUseCase @Inject constructor(
    private val repository: ProfileRepository,
    private val sessions: SessionRepository,
) {
    suspend operator fun invoke(strategy: RefreshStrategy, rotate: Boolean): ProfileResponse {
        return try {
            repository.getProtectedProfile()
        } catch (error: ApiResponseException) {
            if (error.statusCode != 401 || strategy != RefreshStrategy.REACTIVE) throw error
            sessions.refreshSession(rotate)
            repository.getProtectedProfile()
        }
    }
}
