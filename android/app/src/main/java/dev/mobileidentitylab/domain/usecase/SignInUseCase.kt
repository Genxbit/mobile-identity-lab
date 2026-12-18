package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.TokenStorage
import javax.inject.Inject

internal enum class EmailAuthAction { SignIn, Register }

internal class SignInUseCase @Inject constructor(
    private val repository: AuthenticationRepository,
    private val googleSignIn: GoogleSignInUseCase,
    private val facebookSignIn: FacebookSignInUseCase,
    private val passkeySignIn: PasskeyAuthenticationUseCase,
    private val sessions: SessionManager,
    private val tokenStorage: TokenStorage,
) {
    suspend fun authenticateEmail(action: EmailAuthAction, email: String, password: String): Boolean {
        val normalizedEmail = email.trim()
        if (normalizedEmail.isEmpty() || password.isBlank()) return false
        val response = when (action) {
            EmailAuthAction.SignIn -> repository.login(normalizedEmail, password)
            EmailAuthAction.Register -> repository.register(normalizedEmail, password)
        }
        accept(response)
        return true
    }

    suspend fun signInWithProvider(method: AuthenticationMethod, activity: Activity) {
        val response = when (method) {
            AuthenticationMethod.PASSKEY -> passkeySignIn(activity)
            AuthenticationMethod.GOOGLE -> googleSignIn(activity)
            AuthenticationMethod.FACEBOOK -> facebookSignIn(activity)
            AuthenticationMethod.EMAIL_PASSWORD, AuthenticationMethod.OIDC_PKCE ->
                error("This method does not use a native credential provider")
        }
        accept(response)
    }

    suspend fun createOidcNonce() = repository.createOidcNonce()

    suspend fun signInWithOidc(idToken: String) = accept(repository.signInWithOidc(idToken))

    private suspend fun accept(grant: SessionResponse) {
        sessions.acceptSession(grant, tokenStorage.selectedMode())
    }
}
