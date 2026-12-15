package dev.mobileidentitylab.server

/** Platform-neutral actions exposed by the lab API. Each action is a simulated contract. */
enum class IdentityOperation(val path: String, val method: String = "POST") {
    REGISTER("/api/v1/auth/register"), LOGIN("/api/v1/auth/login"),
    PASSKEY_REGISTRATION_OPTIONS("/api/v1/passkeys/registration/options"),
    PASSKEY_REGISTRATION_VERIFY("/api/v1/passkeys/registration/verify"),
    PASSKEY_AUTHENTICATION_OPTIONS("/api/v1/passkeys/authentication/options"),
    PASSKEY_AUTHENTICATION_VERIFY("/api/v1/passkeys/authentication/verify"),
    GOOGLE_NONCE("/api/v1/providers/google/nonce"), GOOGLE_SIGN_IN("/api/v1/providers/google/sign-in"),
    FACEBOOK_SIGN_IN("/api/v1/providers/facebook/sign-in"),
    SESSION("/api/v1/session", "GET"), REFRESH("/api/v1/session/refresh"), LOGOUT("/api/v1/session/logout"),
    EXPIRE_SESSION("/api/v1/lab/session/expire"), REVOKE_SESSION("/api/v1/lab/session/revoke"),
    MFA_ENROLL("/api/v1/mfa/enrollment"), MFA_CHALLENGE("/api/v1/mfa/challenge"), MFA_VERIFY("/api/v1/mfa/verify"),
    RECOVERY_START("/api/v1/account-recovery"), RECOVERY_COMPLETE("/api/v1/account-recovery/complete"),
    EMAIL_VERIFY("/api/v1/email/verify"), EMAIL_CHANGE("/api/v1/email/change"),
    AGE_ACCOUNT("/api/v1/age-assurance/account"), PROFILE("/api/v1/profile", "GET"),
    CAPABILITIES("/api/v1/lab/capabilities", "GET"), RESET("/api/v1/lab/reset");
}

/** Flexible input for the learning skeleton. Endpoints are typed by action and documented in OpenAPI. */
data class IdentityOperationRequest(
    val email: String? = null,
    val newEmail: String? = null,
    val password: String? = null,
    val code: String? = null,
    val nonce: String? = null,
    val credential: Map<String, Any?>? = null,
    val requireMfa: Boolean? = null,
    val rotateRefreshToken: Boolean? = null,
    val validateNonce: Boolean? = null,
    val ageSignal: String? = null,
)

data class WebAuthnUser(val id: String, val name: String, val displayName: String)
data class WebAuthnRp(val id: String, val name: String)
data class WebAuthnParameter(val type: String = "public-key", val alg: Int)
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

data class IdentityOperationResponse(
    val simulated: Boolean = true,
    val message: String,
    val authenticated: Boolean = false,
    val userId: String? = null,
    val sessionStatus: String = "anonymous",
    val requiresMfa: Boolean = false,
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Long? = null,
    val nonce: String? = null,
    val challengeId: String? = null,
    val demoCode: String? = null,
    val webAuthn: WebAuthnOptions? = null,
    val profile: Map<String, String>? = null,
    val capabilities: Map<String, String> = emptyMap(),
)

interface IdentityOperationService {
    suspend fun execute(action: IdentityOperation, request: IdentityOperationRequest): IdentityOperationResponse
    suspend fun reset(): IdentityOperationResponse
}

/** Deterministic in-memory demo behavior. It performs no cryptographic or provider verification. */
class StubIdentityOperationService : IdentityOperationService {
    private val users = linkedSetOf<String>()
    private var currentUser: String? = null
    private var active = false
    private var mfaEnrolled = false
    private var mfaPassed = false
    private var mfaRequired = false
    private var mfaChallengeActive = false
    private var recoveryPendingEmail: String? = null
    private var pendingEmail: String? = null
    private var tokenVersion = 0
    private var nonceVersion = 0
    private var lastNonce: String? = null
    private var lastRefreshToken = "lab-refresh-0"

    override suspend fun execute(action: IdentityOperation, request: IdentityOperationRequest): IdentityOperationResponse {
        val email = request.email?.trim()?.lowercase()
        return when (action) {
            IdentityOperation.REGISTER -> {
                if (email.isNullOrBlank()) fail("Email is required")
                if (!users.add(email)) fail("An account already exists for this email")
                currentUser = email
                startSession(request.requireMfa == true, "Simulated account registered")
            }
            IdentityOperation.LOGIN -> {
                if (email.isNullOrBlank() || email !in users) fail("No lab account found for this email")
                currentUser = email
                startSession(request.requireMfa == true, "Simulated login succeeded")
            }
            IdentityOperation.PASSKEY_REGISTRATION_OPTIONS -> options(email, registration = true)
            IdentityOperation.PASSKEY_REGISTRATION_VERIFY -> {
                if (email.isNullOrBlank()) fail("Email is required")
                users.add(email)
                IdentityOperationResponse(message = "Passkey registration accepted by stub; no credential was verified", userId = email)
            }
            IdentityOperation.PASSKEY_AUTHENTICATION_OPTIONS -> options(email, registration = false)
            IdentityOperation.PASSKEY_AUTHENTICATION_VERIFY -> {
                if (email.isNullOrBlank() || email !in users) fail("No lab account found for this email")
                currentUser = email
                startSession(request.requireMfa == true, "Passkey assertion accepted by stub; not cryptographically verified")
            }
            IdentityOperation.GOOGLE_NONCE -> {
                lastNonce = "lab-nonce-${++nonceVersion}"
                IdentityOperationResponse(message = "Simulated nonce issued", nonce = lastNonce)
            }
            IdentityOperation.GOOGLE_SIGN_IN -> {
                if (request.validateNonce == true && (request.nonce == null || request.nonce != lastNonce)) fail("Nonce validation failed")
                lastNonce = null
                providerLogin(email, "Google Sign-In")
            }
            IdentityOperation.FACEBOOK_SIGN_IN -> providerLogin(email, "Facebook Login")
            IdentityOperation.SESSION -> session()
            IdentityOperation.REFRESH -> {
                if (!active) fail("No active session")
                tokenVersion++
                tokenResponse(
                    if (request.rotateRefreshToken == false) "Simulated access token refreshed; refresh token kept" else "Simulated tokens refreshed and rotated",
                    rotateRefreshToken = request.rotateRefreshToken != false,
                )
            }
            IdentityOperation.LOGOUT, IdentityOperation.REVOKE_SESSION -> {
                active = false; mfaPassed = false
                IdentityOperationResponse(message = "Simulated session revoked", sessionStatus = "revoked")
            }
            IdentityOperation.EXPIRE_SESSION -> {
                active = false; mfaPassed = false
                IdentityOperationResponse(message = "Simulated session expired", sessionStatus = "expired")
            }
            IdentityOperation.MFA_ENROLL -> {
                if (currentUser == null) fail("Sign in before enrolling MFA")
                mfaEnrolled = true
                mfaChallengeActive = false
                IdentityOperationResponse(message = "Simulated MFA enrollment created; use demo code 123456", demoCode = "123456", userId = currentUser)
            }
            IdentityOperation.MFA_CHALLENGE -> {
                if (!mfaEnrolled) fail("Enroll MFA first")
                mfaChallengeActive = true
                IdentityOperationResponse(message = "Simulated MFA challenge created; use demo code 123456", challengeId = "lab-mfa-${currentUser}", demoCode = "123456")
            }
            IdentityOperation.MFA_VERIFY -> {
                if (!mfaChallengeActive) fail("Create an MFA challenge first")
                if (request.code != "123456") fail("Invalid demo MFA code")
                mfaChallengeActive = false
                mfaPassed = true
                IdentityOperationResponse(message = "Simulated MFA challenge passed", authenticated = active, userId = currentUser, sessionStatus = if (active) "authenticated" else "anonymous")
            }
            IdentityOperation.RECOVERY_START -> {
                if (email.isNullOrBlank() || email !in users) fail("No lab account found for this email")
                recoveryPendingEmail = email
                IdentityOperationResponse(message = "Simulated recovery started; use demo code 123456", demoCode = "123456")
            }
            IdentityOperation.RECOVERY_COMPLETE -> {
                if (recoveryPendingEmail == null) fail("Start account recovery first")
                if (request.email != null && request.email.trim().lowercase() != recoveryPendingEmail) fail("Recovery request does not match this test account")
                if (request.code != "123456") fail("Invalid demo recovery code")
                recoveryPendingEmail = null
                IdentityOperationResponse(message = "Simulated account recovery completed")
            }
            IdentityOperation.EMAIL_VERIFY -> {
                if (currentUser == null) fail("Sign in before verifying email")
                if (request.code == null) IdentityOperationResponse(message = "Simulated email verification started; use demo code 123456", demoCode = "123456")
                else {
                    if (request.code != "123456") fail("Invalid demo email verification code")
                    pendingEmail?.let { replacement -> users.remove(currentUser); users.add(replacement); currentUser = replacement; pendingEmail = null }
                    IdentityOperationResponse(message = "Simulated email verification completed", userId = currentUser)
                }
            }
            IdentityOperation.EMAIL_CHANGE -> {
                if (currentUser == null) fail("Sign in before changing email")
                pendingEmail = request.newEmail?.trim()?.lowercase() ?: fail("New email is required")
                IdentityOperationResponse(message = "Simulated email change requested; use demo code 123456", demoCode = "123456")
            }
            IdentityOperation.AGE_ACCOUNT -> IdentityOperationResponse(message = "Age Signals account integration is simulated; no age decision was made", profile = mapOf("status" to "not-connected", "signal" to (request.ageSignal ?: "unspecified")))
            IdentityOperation.PROFILE -> {
                if (!active) fail("Sign in to access the protected profile")
                if (mfaRequired && !mfaPassed) fail("Complete MFA to access the protected profile")
                IdentityOperationResponse(message = "Simulated protected profile returned", authenticated = true, userId = currentUser, sessionStatus = "authenticated", profile = mapOf("email" to (currentUser ?: ""), "displayName" to "Lab Test User"))
            }
            IdentityOperation.CAPABILITIES -> {
                val implemented = setOf("register", "login", "session", "refresh", "logout", "email_verify", "profile")
                IdentityOperationResponse(
                    message = "Current lab feature capabilities",
                    capabilities = IdentityOperation.entries.associate { action ->
                        action.name.lowercase() to if (action.name.lowercase() in implemented) "implemented" else "stubbed"
                    } + ("oidc_pkce" to "external-authorization-server-required"),
                )
            }
            IdentityOperation.RESET -> reset()
        }
    }

    override suspend fun reset(): IdentityOperationResponse {
        users.clear(); currentUser = null; active = false; mfaEnrolled = false; mfaPassed = false; mfaRequired = false; mfaChallengeActive = false; recoveryPendingEmail = null; pendingEmail = null; tokenVersion = 0; nonceVersion = 0; lastNonce = null; lastRefreshToken = "lab-refresh-0"
        return IdentityOperationResponse(message = "Lab state reset", sessionStatus = "anonymous")
    }

    private fun startSession(requireMfa: Boolean, message: String): IdentityOperationResponse {
        active = true; mfaRequired = requireMfa; mfaPassed = !requireMfa
        tokenVersion++
        val response = tokenResponse(message)
        return response.copy(requiresMfa = requireMfa, userId = currentUser)
    }

    private fun providerLogin(email: String?, provider: String): IdentityOperationResponse {
        if (email.isNullOrBlank()) fail("Enter a test email before using the provider stub")
        users.add(email); currentUser = email
        return startSession(false, "$provider result accepted by stub; provider token was not validated")
    }

    private fun tokenResponse(message: String, rotateRefreshToken: Boolean = true): IdentityOperationResponse {
        if (rotateRefreshToken || lastRefreshToken == "lab-refresh-0") lastRefreshToken = "lab-refresh-$tokenVersion"
        return IdentityOperationResponse(
            message = message, authenticated = active, userId = currentUser,
            sessionStatus = when { !active -> "anonymous"; mfaRequired && !mfaPassed -> "mfa_pending"; else -> "authenticated" },
            accessToken = "lab-access-$tokenVersion", refreshToken = lastRefreshToken, expiresInSeconds = 300,
        )
    }

    private fun session() = IdentityOperationResponse(
        message = if (active) "Simulated session is active" else "No active session",
        authenticated = active, userId = currentUser,
        sessionStatus = when { !active -> "anonymous"; mfaRequired && !mfaPassed -> "mfa_pending"; else -> "authenticated" },
        requiresMfa = mfaRequired && !mfaPassed,
    )

    private fun options(email: String?, registration: Boolean): IdentityOperationResponse {
        val encoder = java.util.Base64.getUrlEncoder().withoutPadding()
        val challenge = encoder.encodeToString("lab-webauthn-challenge-${++nonceVersion}".toByteArray())
        val webAuthn = if (registration) WebAuthnOptions(
            challenge = challenge, rp = WebAuthnRp("mobile-identity-lab.local", "Mobile Identity Lab"),
            user = WebAuthnUser(encoder.encodeToString((email ?: "test-user").toByteArray()), email ?: "test@example.test", email ?: "Lab Test User"),
            pubKeyCredParams = listOf(WebAuthnParameter(alg = -7), WebAuthnParameter(alg = -257)), attestation = "none",
        ) else WebAuthnOptions(challenge = challenge, allowCredentials = emptyList())
        return IdentityOperationResponse(message = "Simulated WebAuthn options; not suitable for real authentication", userId = email, webAuthn = webAuthn)
    }

    private fun fail(message: String): Nothing = throw IdentityOperationRequestException(message)
}

class IdentityOperationRequestException(
    message: String,
    val statusCode: Int = 400,
) : RuntimeException(message)
