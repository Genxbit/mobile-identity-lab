package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.data.remote.dto.FacebookSignInRequest
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.FacebookCredentialProvider
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class FacebookSignInUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val credentialProvider: FacebookCredentialProvider,
) {
    suspend operator fun invoke(activity: Activity, requireMfa: Boolean): SessionResponse {
        check(!requireMfa) { "MFA requirements for federated sign-in are implemented in a later phase" }
        val accessToken = credentialProvider.getAccessToken(activity)
        return repository.signInWithFacebook(FacebookSignInRequest(accessToken))
    }
}
