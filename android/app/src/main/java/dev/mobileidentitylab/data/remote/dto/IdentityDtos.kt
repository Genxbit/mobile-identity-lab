package dev.mobileidentitylab.data.remote.dto

data class HealthResponse(val status: String = "unknown")

interface IdentityApiResult {
    val simulated: Boolean
    val message: String
}

data class CredentialsRequest(
    val email: String,
    val password: String,
    val requireMfa: Boolean = false,
)

data class EmailRequest(val email: String)
data class EmailChangeRequest(val newEmail: String)
data class MfaVerificationRequest(val code: String)
data class RecoveryCompletionRequest(val email: String, val code: String)
data class EmailVerificationRequest(val code: String? = null)
data class PasskeyOptionsRequest(val email: String)
data class PasskeyRegistrationVerificationRequest(
    val email: String,
    val credential: Map<String, Any?>,
)
data class PasskeyAuthenticationVerificationRequest(
    val email: String,
    val credential: Map<String, Any?>,
    val requireMfa: Boolean = false,
)
data class GoogleSignInRequest(
    val email: String,
    val nonce: String?,
    val credential: Map<String, Any?>,
    val validateNonce: Boolean = true,
    val requireMfa: Boolean = false,
)
data class FacebookSignInRequest(
    val email: String,
    val credential: Map<String, Any?>,
    val requireMfa: Boolean = false,
)
data class RefreshSessionRequest(val rotateRefreshToken: Boolean = true, val refreshToken: String? = null)
data class AgeAssuranceRequest(val ageSignal: String)

data class SessionResponse(
    override val simulated: Boolean = true,
    override val message: String = "",
    val authenticated: Boolean = false,
    val userId: String? = null,
    val sessionStatus: String = "anonymous",
    val requiresMfa: Boolean = false,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Long? = null,
    val demoCode: String? = null,
) : IdentityApiResult

data class OperationResponse(
    override val simulated: Boolean = true,
    override val message: String = "",
    val userId: String? = null,
    val sessionStatus: String? = null,
    val demoCode: String? = null,
) : IdentityApiResult

data class CodeResponse(
    override val simulated: Boolean = true,
    override val message: String = "",
    val userId: String? = null,
    val challengeId: String? = null,
    val demoCode: String? = null,
) : IdentityApiResult

data class NonceResponse(
    override val simulated: Boolean = true,
    override val message: String = "",
    val nonce: String? = null,
) : IdentityApiResult

data class PasskeyOptionsResponse(
    override val simulated: Boolean = true,
    override val message: String = "",
    val userId: String? = null,
    val webAuthn: WebAuthnOptions? = null,
) : IdentityApiResult

data class ProfileResponse(
    override val simulated: Boolean = true,
    override val message: String = "",
    val profile: Map<String, String> = emptyMap(),
) : IdentityApiResult

data class CapabilitiesResponse(
    override val simulated: Boolean = true,
    override val message: String = "",
    val capabilities: Map<String, String> = emptyMap(),
) : IdentityApiResult

data class WebAuthnUser(val id: String, val name: String, val displayName: String)
data class WebAuthnRp(val id: String, val name: String)
data class WebAuthnParameter(val type: String, val alg: Int)
data class WebAuthnOptions(
    val challenge: String,
    val rp: WebAuthnRp? = null,
    val user: WebAuthnUser? = null,
    val pubKeyCredParams: List<WebAuthnParameter> = emptyList(),
    val timeout: Int = 60000,
    val attestation: String? = null,
    val allowCredentials: List<Map<String, String>> = emptyList(),
    val userVerification: String = "preferred",
)
