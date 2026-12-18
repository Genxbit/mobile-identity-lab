package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.dto.CredentialsRequest
import dev.mobileidentitylab.data.remote.dto.EmailVerificationRequest
import dev.mobileidentitylab.data.remote.dto.FacebookSignInRequest
import dev.mobileidentitylab.data.remote.dto.GoogleSignInRequest
import dev.mobileidentitylab.data.remote.dto.OidcSignInRequest
import dev.mobileidentitylab.data.remote.dto.PasskeyVerificationRequest
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class AuthenticationRepositoryImpl @Inject constructor(private val apiProvider: IdentityApiProvider) : AuthenticationRepository {
    private val auth get() = apiProvider.services().authentication
    private val passkeys get() = apiProvider.services().passkeys
    private val providers get() = apiProvider.services().providers

    override suspend fun register(email: String, password: String) =
        auth.register(CredentialsRequest(email, password)).requireBody()

    override suspend fun login(email: String, password: String) =
        auth.login(CredentialsRequest(email, password)).requireBody()

    override suspend fun verifyEmail(code: String?) =
        auth.verifyEmail(EmailVerificationRequest(code)).requireBody()

    override suspend fun getPasskeyRegistrationOptions() = passkeys.getRegistrationOptions().requireBody()

    override suspend fun verifyPasskeyRegistration(ceremonyId: String, credentialJson: String) {
        passkeys.verifyRegistration(PasskeyVerificationRequest(ceremonyId, credentialJson)).requireBody()
    }

    override suspend fun getPasskeyAuthenticationOptions() = passkeys.getAuthenticationOptions().requireBody()

    override suspend fun verifyPasskeyAuthentication(ceremonyId: String, credentialJson: String) =
        passkeys.verifyAuthentication(PasskeyVerificationRequest(ceremonyId, credentialJson)).requireBody()

    override suspend fun createGoogleNonce() =
        checkNotNull(providers.createGoogleNonce().requireBody().nonce) { "The backend did not issue a Google nonce" }

    override suspend fun signInWithGoogle(idToken: String) =
        providers.signInWithGoogle(GoogleSignInRequest(idToken)).requireBody()

    override suspend fun signInWithFacebook(accessToken: String) =
        providers.signInWithFacebook(FacebookSignInRequest(accessToken)).requireBody()

    override suspend fun createOidcNonce() =
        checkNotNull(providers.createOidcNonce().requireBody().nonce) { "The backend did not issue an OIDC nonce" }

    override suspend fun signInWithOidc(idToken: String) =
        providers.signInWithOidc(OidcSignInRequest(idToken)).requireBody()
}
