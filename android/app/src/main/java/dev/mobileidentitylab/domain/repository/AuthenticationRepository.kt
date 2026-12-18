package dev.mobileidentitylab.domain.repository

import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.data.remote.dto.PasskeyOptionsResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse

interface AuthenticationRepository {
    suspend fun register(email: String, password: String): SessionResponse
    suspend fun login(email: String, password: String): SessionResponse
    suspend fun verifyEmail(code: String? = null): OperationResponse
    suspend fun getPasskeyRegistrationOptions(): PasskeyOptionsResponse
    suspend fun verifyPasskeyRegistration(ceremonyId: String, credentialJson: String)
    suspend fun getPasskeyAuthenticationOptions(): PasskeyOptionsResponse
    suspend fun verifyPasskeyAuthentication(ceremonyId: String, credentialJson: String): SessionResponse
    suspend fun createGoogleNonce(): String
    suspend fun signInWithGoogle(idToken: String): SessionResponse
    suspend fun signInWithFacebook(accessToken: String): SessionResponse
    suspend fun createOidcNonce(): String
    suspend fun signInWithOidc(idToken: String): SessionResponse
}
