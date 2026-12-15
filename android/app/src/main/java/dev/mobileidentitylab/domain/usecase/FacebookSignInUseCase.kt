package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.FacebookSignInRequest
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.PlatformAuthenticator
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class FacebookSignInUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val authenticator: PlatformAuthenticator,
) {
    suspend operator fun invoke(email: String, requireMfa: Boolean): SessionResponse {
        val credential = authenticator.authenticate(AuthenticationMethod.FACEBOOK, email)
        return repository.signInWithFacebook(FacebookSignInRequest(email, credential.assertion, requireMfa))
    }
}
