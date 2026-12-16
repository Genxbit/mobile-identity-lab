package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.*

/** Identity proofing and sign-in operations across the lab's supported methods. */
interface AuthenticationRepository {
    suspend fun register(request: CredentialsRequest): SessionResponse
    suspend fun login(request: CredentialsRequest): SessionResponse
    suspend fun verifyEmail(request: EmailVerificationRequest): OperationResponse
    suspend fun getPasskeyRegistrationOptions(): PasskeyOptionsResponse
    suspend fun verifyPasskeyRegistration(request: PasskeyVerificationRequest): OperationResponse
    suspend fun getPasskeyAuthenticationOptions(): PasskeyOptionsResponse
    suspend fun verifyPasskeyAuthentication(request: PasskeyVerificationRequest): SessionResponse
    suspend fun createGoogleNonce(): NonceResponse
    suspend fun signInWithGoogle(request: GoogleSignInRequest): SessionResponse
    suspend fun signInWithFacebook(request: FacebookSignInRequest): SessionResponse
    suspend fun createOidcNonce(): NonceResponse
    suspend fun signInWithOidc(request: OidcSignInRequest): SessionResponse
}
