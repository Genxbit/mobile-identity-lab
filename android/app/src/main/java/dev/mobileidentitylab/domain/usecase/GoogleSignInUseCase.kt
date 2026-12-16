package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.data.remote.dto.GoogleSignInRequest
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.GoogleCredentialProvider
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class GoogleSignInUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val credentialProvider: GoogleCredentialProvider,
) {
    suspend operator fun invoke(activity: Activity): SessionResponse {
        val nonce = checkNotNull(repository.createGoogleNonce().nonce) { "The backend did not issue a Google nonce" }
        val idToken = credentialProvider.getIdToken(activity, nonce)
        return repository.signInWithGoogle(GoogleSignInRequest(idToken))
    }
}
