package dev.mobileidentitylab.server

/** Platform-neutral actions exposed by the lab API. Each action is a simulated contract. */
enum class IdentityOperation(val path: String, val method: String = "POST") {
    REGISTER("/api/v1/auth/register"), LOGIN("/api/v1/auth/login"),
    PASSKEY_REGISTRATION_OPTIONS("/api/v1/passkeys/registration/options"),
    PASSKEY_REGISTRATION_VERIFY("/api/v1/passkeys/registration/verify"),
    PASSKEY_AUTHENTICATION_OPTIONS("/api/v1/passkeys/authentication/options"),
    PASSKEY_AUTHENTICATION_VERIFY("/api/v1/passkeys/authentication/verify"),
    SESSION("/api/v1/session", "GET"), REFRESH("/api/v1/session/refresh"), LOGOUT("/api/v1/session/logout"),
    EXPIRE_SESSION("/api/v1/lab/session/expire"), REVOKE_SESSION("/api/v1/lab/session/revoke"),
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
    val rotateRefreshToken: Boolean? = null,
    val ageSignal: String? = null,
)

data class IdentityOperationResponse(
    val simulated: Boolean = true,
    val message: String,
    val authenticated: Boolean = false,
    val userId: String? = null,
    val sessionStatus: String = "anonymous",
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Long? = null,
    val demoCode: String? = null,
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
    private var pendingEmail: String? = null
    private var tokenVersion = 0
    private var lastRefreshToken = "lab-refresh-0"

    override suspend fun execute(action: IdentityOperation, request: IdentityOperationRequest): IdentityOperationResponse {
        val email = request.email?.trim()?.lowercase()
        return when (action) {
            IdentityOperation.REGISTER -> {
                if (email.isNullOrBlank()) fail("Email is required")
                if (!users.add(email)) fail("An account already exists for this email")
                currentUser = email
                startSession("Simulated account registered")
            }
            IdentityOperation.LOGIN -> {
                if (email.isNullOrBlank() || email !in users) fail("No lab account found for this email")
                currentUser = email
                startSession("Simulated login succeeded")
            }
            IdentityOperation.PASSKEY_REGISTRATION_OPTIONS,
            IdentityOperation.PASSKEY_REGISTRATION_VERIFY,
            IdentityOperation.PASSKEY_AUTHENTICATION_OPTIONS,
            IdentityOperation.PASSKEY_AUTHENTICATION_VERIFY -> fail("Passkey operations are handled by the WebAuthn service")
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
                active = false
                IdentityOperationResponse(message = "Simulated session revoked", sessionStatus = "revoked")
            }
            IdentityOperation.EXPIRE_SESSION -> {
                active = false
                IdentityOperationResponse(message = "Simulated session expired", sessionStatus = "expired")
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
                IdentityOperationResponse(message = "Simulated protected profile returned", authenticated = true, userId = currentUser, sessionStatus = "authenticated", profile = mapOf("email" to (currentUser ?: ""), "displayName" to "Lab Test User"))
            }
            IdentityOperation.CAPABILITIES -> {
                val implemented = setOf(
                    "register", "login", "session", "refresh", "logout", "email_verify", "profile",
                    "passkey_registration_options", "passkey_registration_verify",
                    "passkey_authentication_options", "passkey_authentication_verify",
                )
                IdentityOperationResponse(
                    message = "Current lab feature capabilities",
                    capabilities = IdentityOperation.entries.associate { action ->
                        action.name.lowercase() to if (action.name.lowercase() in implemented) "implemented" else "stubbed"
                    } + mapOf(
                        "passkeys" to "implemented",
                        "mfa" to "implemented",
                        "account_recovery" to "implemented",
                        "google_sign_in" to "configuration-required",
                        "facebook_login" to "configuration-required",
                        "oidc_pkce" to "configuration-required",
                    ),
                )
            }
            IdentityOperation.RESET -> reset()
        }
    }

    override suspend fun reset(): IdentityOperationResponse {
        users.clear(); currentUser = null; active = false; pendingEmail = null; tokenVersion = 0; lastRefreshToken = "lab-refresh-0"
        return IdentityOperationResponse(message = "Lab state reset", sessionStatus = "anonymous")
    }

    private fun startSession(message: String): IdentityOperationResponse {
        active = true
        tokenVersion++
        return tokenResponse(message).copy(userId = currentUser)
    }

    private fun tokenResponse(message: String, rotateRefreshToken: Boolean = true): IdentityOperationResponse {
        if (rotateRefreshToken || lastRefreshToken == "lab-refresh-0") lastRefreshToken = "lab-refresh-$tokenVersion"
        return IdentityOperationResponse(
            message = message, authenticated = active, userId = currentUser,
            sessionStatus = if (active) "authenticated" else "anonymous",
            accessToken = "lab-access-$tokenVersion", refreshToken = lastRefreshToken, expiresInSeconds = 300,
        )
    }

    private fun session() = IdentityOperationResponse(
        message = if (active) "Simulated session is active" else "No active session",
        authenticated = active, userId = currentUser,
        sessionStatus = if (active) "authenticated" else "anonymous",
    )

    private fun fail(message: String): Nothing = throw IdentityOperationRequestException(message)
}

class IdentityOperationRequestException(
    message: String,
    val statusCode: Int = 400,
) : RuntimeException(message)
