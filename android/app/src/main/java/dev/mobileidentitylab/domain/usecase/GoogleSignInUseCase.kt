package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.GoogleSignInRequest
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.PlatformAuthenticator
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class GoogleSignInUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val authenticator: PlatformAuthenticator,
) {
    suspend operator fun invoke(email: String, validateNonce: Boolean, requireMfa: Boolean): SessionResponse {
        val nonce = repository.createGoogleNonce().nonce
        val credential = authenticator.authenticate(AuthenticationMethod.GOOGLE, email, nonce)
        return repository.signInWithGoogle(GoogleSignInRequest(email, nonce, credential.assertion, validateNonce, requireMfa))
    }
}
