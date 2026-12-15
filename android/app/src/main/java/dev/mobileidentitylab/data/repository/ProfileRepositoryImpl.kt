package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.domain.repository.ProfileRepository
import javax.inject.Inject

class ProfileRepositoryImpl @Inject constructor(private val apiProvider: IdentityApiProvider) : ProfileRepository {
    override suspend fun getProtectedProfile() = apiProvider.services().profile.getProtectedProfile().requireBody()
}
