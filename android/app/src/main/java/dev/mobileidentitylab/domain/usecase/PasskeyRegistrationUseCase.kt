package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.data.remote.dto.PasskeyOptionsRequest
import dev.mobileidentitylab.data.remote.dto.PasskeyRegistrationVerificationRequest
import dev.mobileidentitylab.domain.auth.PlatformAuthenticator
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class PasskeyRegistrationUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val authenticator: PlatformAuthenticator,
) {
    suspend operator fun invoke(email: String): OperationResponse {
        val options = repository.getPasskeyRegistrationOptions(PasskeyOptionsRequest(email))
        val credential = authenticator.authenticate(AuthenticationMethod.PASSKEY, email, options.webAuthn?.challenge)
        return repository.verifyPasskeyRegistration(PasskeyRegistrationVerificationRequest(email, credential.assertion))
    }
}
