package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.PasskeyAuthenticationVerificationRequest
import dev.mobileidentitylab.data.remote.dto.PasskeyOptionsRequest
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.PlatformAuthenticator
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class PasskeyAuthenticationUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val authenticator: PlatformAuthenticator,
) {
    suspend operator fun invoke(email: String, requireMfa: Boolean): SessionResponse {
        val options = repository.getPasskeyAuthenticationOptions(PasskeyOptionsRequest(email))
        val credential = authenticator.authenticate(AuthenticationMethod.PASSKEY, email, options.webAuthn?.challenge)
        return repository.verifyPasskeyAuthentication(PasskeyAuthenticationVerificationRequest(email, credential.assertion, requireMfa))
    }
}
