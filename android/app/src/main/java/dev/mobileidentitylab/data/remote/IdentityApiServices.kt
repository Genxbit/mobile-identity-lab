package dev.mobileidentitylab.data.remote

import dev.mobileidentitylab.data.remote.dto.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** Retrofit contracts grouped by API responsibility. Each method declares its wire types. */
interface AuthenticationApi {
    @POST("api/v1/auth/register") suspend fun register(@Body request: CredentialsRequest): Response<SessionResponse>
    @POST("api/v1/auth/login") suspend fun login(@Body request: CredentialsRequest): Response<SessionResponse>
    @POST("api/v1/auth/email/verify") suspend fun verifyEmail(@Body request: EmailVerificationRequest): Response<OperationResponse>
}

interface PasskeyApi {
    @POST("api/v1/passkeys/registration/options") suspend fun getRegistrationOptions(): Response<PasskeyOptionsResponse>
    @POST("api/v1/passkeys/registration/verify") suspend fun verifyRegistration(@Body request: PasskeyVerificationRequest): Response<OperationResponse>
    @POST("api/v1/passkeys/authentication/options") suspend fun getAuthenticationOptions(): Response<PasskeyOptionsResponse>
    @POST("api/v1/passkeys/authentication/verify") suspend fun verifyAuthentication(@Body request: PasskeyVerificationRequest): Response<SessionResponse>
}

interface ProviderAuthApi {
    @POST("api/v1/providers/google/nonce") suspend fun createGoogleNonce(): Response<NonceResponse>
    @POST("api/v1/providers/google/sign-in") suspend fun signInWithGoogle(@Body request: GoogleSignInRequest): Response<SessionResponse>
    @POST("api/v1/providers/facebook/sign-in") suspend fun signInWithFacebook(@Body request: FacebookSignInRequest): Response<SessionResponse>
    @POST("api/v1/providers/oidc/nonce") suspend fun createOidcNonce(): Response<NonceResponse>
    @POST("api/v1/providers/oidc/sign-in") suspend fun signInWithOidc(@Body request: OidcSignInRequest): Response<SessionResponse>
}

interface SessionApi {
    @GET("api/v1/session") suspend fun getSession(): Response<SessionResponse>
    @POST("api/v1/session/refresh") suspend fun refreshSession(@Body request: RefreshSessionRequest): Response<SessionResponse>
    @POST("api/v1/session/logout") suspend fun logout(): Response<OperationResponse>
}

interface AccountApi {
    @POST("api/v1/mfa/enrollment") suspend fun enrollMfa(): Response<MfaSetupResponse>
    @POST("api/v1/mfa/enrollment/confirm") suspend fun confirmMfaEnrollment(@Body request: MfaEnrollmentConfirmationRequest): Response<OperationResponse>
    @POST("api/v1/mfa/verify") suspend fun verifyMfa(@Body request: MfaVerificationRequest): Response<SessionResponse>
    @POST("api/v1/account-recovery") suspend fun startAccountRecovery(@Body request: EmailRequest): Response<OperationResponse>
    @POST("api/v1/account-recovery/complete") suspend fun completeAccountRecovery(@Body request: RecoveryCompletionRequest): Response<OperationResponse>
    @POST("api/v1/email/verify") suspend fun verifyEmail(@Body request: EmailVerificationRequest): Response<OperationResponse>
    @POST("api/v1/email/change") suspend fun requestEmailChange(@Body request: EmailChangeRequest): Response<CodeResponse>
    @POST("api/v1/age-assurance/simulate") suspend fun simulateAgeAssuranceScenario(@Body request: AgeAssuranceScenarioRequest): Response<OperationResponse>
}

interface ProfileApi {
    @GET("api/v1/profile") suspend fun getProtectedProfile(): Response<ProfileResponse>
}

interface BackendToolsApi {
    @GET("health") suspend fun getHealth(): Response<HealthResponse>
    @GET("api/v1/lab/capabilities") suspend fun getCapabilities(): Response<CapabilitiesResponse>
    @POST("api/v1/lab/session/expire") suspend fun expireSession(): Response<OperationResponse>
    @POST("api/v1/lab/session/revoke") suspend fun revokeSession(): Response<OperationResponse>
    @POST("api/v1/lab/reset") suspend fun resetLab(): Response<OperationResponse>
}

data class IdentityApiServices(
    val authentication: AuthenticationApi,
    val passkeys: PasskeyApi,
    val providers: ProviderAuthApi,
    val session: SessionApi,
    val account: AccountApi,
    val profile: ProfileApi,
    val backendTools: BackendToolsApi,
)
