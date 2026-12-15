package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.dto.*
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import javax.inject.Inject

class AuthenticationRepositoryImpl @Inject constructor(private val apiProvider: IdentityApiProvider) : AuthenticationRepository {
    override suspend fun register(request: CredentialsRequest) = apiProvider.services().authentication.register(request).requireBody()
    override suspend fun login(request: CredentialsRequest) = apiProvider.services().authentication.login(request).requireBody()
    override suspend fun verifyEmail(request: EmailVerificationRequest) = apiProvider.services().authentication.verifyEmail(request).requireBody()
    override suspend fun getPasskeyRegistrationOptions(request: PasskeyOptionsRequest) = apiProvider.services().passkeys.getRegistrationOptions(request).requireBody()
    override suspend fun verifyPasskeyRegistration(request: PasskeyRegistrationVerificationRequest) = apiProvider.services().passkeys.verifyRegistration(request).requireBody()
    override suspend fun getPasskeyAuthenticationOptions(request: PasskeyOptionsRequest) = apiProvider.services().passkeys.getAuthenticationOptions(request).requireBody()
    override suspend fun verifyPasskeyAuthentication(request: PasskeyAuthenticationVerificationRequest) = apiProvider.services().passkeys.verifyAuthentication(request).requireBody()
    override suspend fun createGoogleNonce() = apiProvider.services().providers.createGoogleNonce().requireBody()
    override suspend fun signInWithGoogle(request: GoogleSignInRequest) = apiProvider.services().providers.signInWithGoogle(request).requireBody()
    override suspend fun signInWithFacebook(request: FacebookSignInRequest) = apiProvider.services().providers.signInWithFacebook(request).requireBody()
}
