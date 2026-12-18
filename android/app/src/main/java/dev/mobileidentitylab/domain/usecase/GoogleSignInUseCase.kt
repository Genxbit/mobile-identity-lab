package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.domain.auth.GoogleCredentialProvider
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import javax.inject.Inject

class GoogleSignInUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val credentialProvider: GoogleCredentialProvider,
) {
    suspend operator fun invoke(activity: Activity): SessionResponse {
        val nonce = repository.createGoogleNonce()
        val idToken = credentialProvider.getIdToken(activity, nonce)
        return repository.signInWithGoogle(idToken)
    }
}
