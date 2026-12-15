package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.data.remote.dto.PasskeyVerificationRequest
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.PasskeyAuthenticator
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class PasskeyAuthenticationUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val authenticator: PasskeyAuthenticator,
) {
    suspend operator fun invoke(activity: Activity): SessionResponse {
        val options = repository.getPasskeyAuthenticationOptions()
        val response = authenticator.get(activity, options.optionsJson)
        return repository.verifyPasskeyAuthentication(PasskeyVerificationRequest(options.ceremonyId, response))
    }
}
