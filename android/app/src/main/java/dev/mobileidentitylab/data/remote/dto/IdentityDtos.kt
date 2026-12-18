package dev.mobileidentitylab.data.remote.dto

data class HealthResponse(val status: String = "unknown")

data class CredentialsRequest(
    val email: String,
    val password: String,
)

data class EmailRequest(val email: String)
data class EmailChangeRequest(val newEmail: String)
data class MfaEnrollmentConfirmationRequest(val code: String)
data class MfaVerificationRequest(val challengeId: String, val code: String)
data class RecoveryCompletionRequest(val email: String, val code: String, val newPassword: String)
data class EmailVerificationRequest(val code: String? = null)
data class PasskeyVerificationRequest(val ceremonyId: String, val credentialJson: String)
data class GoogleSignInRequest(val idToken: String)
data class FacebookSignInRequest(val accessToken: String)
data class OidcSignInRequest(val idToken: String)
data class RefreshSessionRequest(val rotateRefreshToken: Boolean = true, val refreshToken: String? = null)
data class AgeAssuranceScenarioRequest(val scenario: String)

data class SessionResponse(
    val simulated: Boolean = true,
    val message: String = "",
    val authenticated: Boolean = false,
    val userId: String? = null,
    val accountId: String? = null,
    val email: String? = null,
    val sessionStatus: String = "anonymous",
    val requiresMfa: Boolean = false,
    val challengeId: String? = null,
    val mfaEnabled: Boolean = false,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Long? = null,
    val demoCode: String? = null,
)

data class OperationResponse(
    val simulated: Boolean = true,
    val message: String = "",
    val userId: String? = null,
    val accountId: String? = null,
    val email: String? = null,
    val sessionStatus: String? = null,
    val demoCode: String? = null,
    val mfaEnabled: Boolean? = null,
)

data class CodeResponse(
    val simulated: Boolean = true,
    val message: String = "",
    val userId: String? = null,
    val challengeId: String? = null,
    val demoCode: String? = null,
)

data class MfaSetupResponse(
    val simulated: Boolean = false,
    val message: String = "",
    val secret: String? = null,
    val provisioningUri: String? = null,
)

data class NonceResponse(
    val simulated: Boolean = true,
    val message: String = "",
    val nonce: String? = null,
)

data class PasskeyOptionsResponse(
    val simulated: Boolean = false,
    val message: String = "",
    val ceremonyId: String = "",
    val optionsJson: String = "",
)

data class ProfileResponse(
    val simulated: Boolean = true,
    val message: String = "",
    val profile: Map<String, String> = emptyMap(),
)

data class CapabilitiesResponse(
    val simulated: Boolean = true,
    val message: String = "",
    val capabilities: Map<String, String> = emptyMap(),
)
