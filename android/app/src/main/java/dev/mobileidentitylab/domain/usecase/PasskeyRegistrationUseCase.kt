package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.data.remote.dto.PasskeyVerificationRequest
import dev.mobileidentitylab.domain.auth.PasskeyAuthenticator
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class PasskeyRegistrationUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val authenticator: PasskeyAuthenticator,
) {
    suspend operator fun invoke(activity: Activity): OperationResponse {
        val options = repository.getPasskeyRegistrationOptions()
        val response = authenticator.create(activity, options.optionsJson)
        return repository.verifyPasskeyRegistration(PasskeyVerificationRequest(options.ceremonyId, response))
    }
}
