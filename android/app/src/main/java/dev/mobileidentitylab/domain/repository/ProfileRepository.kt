package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.ProfileResponse

interface ProfileRepository {
    suspend fun getProtectedProfile(): ProfileResponse
}
