package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.domain.auth.PasskeyAuthenticator
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class PasskeyRegistrationUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val authenticator: PasskeyAuthenticator,
) {
    suspend operator fun invoke(activity: Activity) {
        val options = repository.getPasskeyRegistrationOptions()
        val response = authenticator.create(activity, options.optionsJson)
        repository.verifyPasskeyRegistration(options.ceremonyId, response)
    }
}
