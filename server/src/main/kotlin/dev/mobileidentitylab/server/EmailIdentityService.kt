package dev.mobileidentitylab.server

import de.mkammerer.argon2.Argon2Factory
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import io.ktor.http.HttpStatusCode

data class CredentialRequest(val email: String? = null, val password: String? = null, val requireMfa: Boolean = false)
data class RefreshRequest(val refreshToken: String? = null, val rotateRefreshToken: Boolean = true)
data class EmailVerificationRequest(val code: String? = null)
data class SessionResult(
    val simulated: Boolean = false,
    val message: String,
    val authenticated: Boolean = false,
    val userId: String? = null,
    val sessionStatus: String = "anonymous",
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Long? = null,
    val demoCode: String? = null,
)
data class OperationResult(val simulated: Boolean = false, val message: String, val sessionStatus: String? = null, val demoCode: String? = null)
data class ProfileResult(val simulated: Boolean = false, val message: String, val profile: Map<String, String>)

interface EmailIdentityService {
    fun register(request: CredentialRequest): SessionResult
    fun login(request: CredentialRequest): SessionResult
    fun session(accessToken: String?): SessionResult
    fun refresh(request: RefreshRequest): SessionResult
    fun logout(accessToken: String?): OperationResult
    fun expire(accessToken: String?): OperationResult
    fun verifyEmail(accessToken: String?, request: EmailVerificationRequest): OperationResult
    fun profile(accessToken: String?): ProfileResult
    fun reset(): OperationResult
    fun verifiedAccount(accessToken: String?): VerifiedAccount?
    fun createSessionForVerifiedAccount(email: String): SessionResult
    fun createFederatedSession(provider: String, subject: String, email: String?, emailVerified: Boolean): SessionResult
}

data class VerifiedAccount(val email: String, val userHandle: ByteArray)

/** Local learning implementation: passwords are Argon2id-hashed, while accounts and sessions live only in memory. */
class InMemoryEmailIdentityService(
    private val exposeVerificationCode: Boolean = System.getenv("APP_ENV") == "development",
) : EmailIdentityService {
    private data class Account(
        val passwordHash: String,
        val userHandle: ByteArray,
        val verified: Boolean,
        val verificationCode: String?,
        val verificationExpiresAt: Instant?,
        val profileEmail: String? = null,
        val federated: Boolean = false,
        val displayId: String? = null,
        val displayName: String? = null,
    )
    private data class Session(
        val email: String,
        var accessHash: String,
        var refreshHash: String,
        var accessExpiresAt: Instant,
        val refreshExpiresAt: Instant,
    )

    private val random = SecureRandom()
    private val argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id)
    private val dummyPasswordHash = hashPassword("dummy password for unknown accounts")
    private val accounts = ConcurrentHashMap<String, Account>()
    private val sessions = ConcurrentHashMap<String, Session>()
    private val federatedAccounts = ConcurrentHashMap<String, String>()

    override fun register(request: CredentialRequest): SessionResult {
        if (request.requireMfa) throw IdentityOperationRequestException("MFA is outside the current email identity phase")
        val email = normalizeEmail(request.email)
        val rawPassword = request.password ?: throw IdentityOperationRequestException("Password is required")
        val passwordLength = rawPassword.codePointCount(0, rawPassword.length)
        if (passwordLength < 15) throw IdentityOperationRequestException("Password must be at least 15 characters")
        if (passwordLength > 128) throw IdentityOperationRequestException("Password must be at most 128 characters")
        val code = "%06d".format(random.nextInt(1_000_000))
        val account = Account(
            passwordHash = hashPassword(rawPassword),
            userHandle = ByteArray(32).also(random::nextBytes),
            verified = false,
            verificationCode = code,
            verificationExpiresAt = Instant.now().plusSeconds(VERIFICATION_TTL_SECONDS),
            profileEmail = email,
            displayId = email,
            displayName = "Lab Test User",
        )
        if (accounts.putIfAbsent(email, account) != null) {
            throw IdentityOperationRequestException("An account already exists for this email", HttpStatusCode.Conflict.value)
        }
        return createSession(email, account, "Registration created; verify the email to enable the profile")
            .copy(demoCode = code.takeIf { exposeVerificationCode })
    }

    override fun login(request: CredentialRequest): SessionResult {
        if (request.requireMfa) throw IdentityOperationRequestException("MFA is outside the current email identity phase")
        val email = normalizeEmail(request.email)
        val account = accounts[email]
        val password = request.password?.toCharArray()
            ?: throw IdentityOperationRequestException("Email or password is incorrect", HttpStatusCode.Unauthorized.value)
        val validPassword = try {
            argon2.verify(account?.passwordHash ?: dummyPasswordHash, password)
        } finally {
            argon2.wipeArray(password)
        }
        if (!validPassword || account == null || !account.verified) {
            throw IdentityOperationRequestException("Email or password is incorrect", HttpStatusCode.Unauthorized.value)
        }
        val verifiedAccount = account
        return createSession(email, verifiedAccount, "Signed in")
    }

    override fun session(accessToken: String?): SessionResult {
        val session = findSession(accessToken) ?: return SessionResult(message = "No active session")
        val account = accounts[session.email]
        val authenticated = account.isAuthenticated()
        return SessionResult(
            message = if (authenticated) "Session is active" else "Email verification is required",
            authenticated = authenticated,
            userId = account?.displayId ?: session.email,
            sessionStatus = if (authenticated) "authenticated" else "email_verification_required",
            expiresInSeconds = secondsLeft(session),
        )
    }

    @Synchronized
    override fun refresh(request: RefreshRequest): SessionResult {
        val refreshCredential = request.refreshToken?.takeIf { it.isNotBlank() }
            ?: throw IdentityOperationRequestException("Refresh token is required")
        val tokenHash = hashToken(refreshCredential)
        val session = sessions.values.firstOrNull { it.refreshHash == tokenHash && it.refreshExpiresAt.isAfter(Instant.now()) }
            ?: throw IdentityOperationRequestException("Refresh token is invalid or expired", HttpStatusCode.Unauthorized.value)
        sessions.remove(session.accessHash)
        val accessToken = newSecret()
        session.accessHash = hashToken(accessToken)
        session.accessExpiresAt = Instant.now().plusSeconds(900)
        val refreshToken = if (request.rotateRefreshToken) newSecret() else null
        if (refreshToken != null) session.refreshHash = hashToken(refreshToken)
        sessions[session.accessHash] = session
        return SessionResult(
            message = if (request.rotateRefreshToken) "Access token refreshed and refresh token rotated" else "Access token refreshed",
            authenticated = accounts[session.email].isAuthenticated(),
            userId = accounts[session.email]?.displayId ?: session.email,
            sessionStatus = if (accounts[session.email].isAuthenticated()) "authenticated" else "email_verification_required",
            accessToken = accessToken,
            refreshToken = refreshToken ?: refreshCredential,
            expiresInSeconds = secondsLeft(session),
        )
    }

    @Synchronized
    override fun logout(accessToken: String?): OperationResult {
        findStoredSession(accessToken)?.let { sessions.remove(it.accessHash) }
        return OperationResult(message = "Session revoked", sessionStatus = "revoked")
    }

    @Synchronized
    override fun expire(accessToken: String?): OperationResult {
        val session = findSession(accessToken) ?: throw IdentityOperationRequestException("No active session", HttpStatusCode.Unauthorized.value)
        sessions.remove(session.accessHash)
        return OperationResult(message = "Session expired by a development control", sessionStatus = "expired")
    }

    @Synchronized
    override fun verifyEmail(accessToken: String?, request: EmailVerificationRequest): OperationResult {
        val session = findSession(accessToken) ?: throw IdentityOperationRequestException("Register before verifying email", HttpStatusCode.Unauthorized.value)
        val account = accounts[session.email] ?: throw IdentityOperationRequestException("Account not found")
        if (account.verified) return OperationResult(message = "Email is already verified")
        val expiresAt = account.verificationExpiresAt
        if (expiresAt == null || !expiresAt.isAfter(Instant.now())) {
            throw IdentityOperationRequestException("Verification code has expired; restart the local lab account")
        }
        if (request.code == null) {
            return OperationResult(
                message = "Use the local development verification code",
                demoCode = account.verificationCode.takeIf { exposeVerificationCode },
            )
        }
        if (account.verificationCode == null || !MessageDigest.isEqual(account.verificationCode.toByteArray(), request.code.toByteArray())) {
            throw IdentityOperationRequestException("Verification code is invalid")
        }
        accounts[session.email] = account.copy(verified = true, verificationCode = null, verificationExpiresAt = null)
        return OperationResult(message = "Email verified")
    }

    override fun profile(accessToken: String?): ProfileResult {
        val session = findSession(accessToken) ?: throw IdentityOperationRequestException("Sign in to access the protected profile", HttpStatusCode.Unauthorized.value)
        val account = accounts[session.email]
        if (account?.isAuthenticated() != true) throw IdentityOperationRequestException("Verify your email to access the profile", HttpStatusCode.Forbidden.value)
        val profile = buildMap {
            account.profileEmail?.let { put("email", it) }
            put("displayName", account.displayName ?: "Lab Test User")
        }
        return ProfileResult(message = "Protected profile returned", profile = profile)
    }

    override fun verifiedAccount(accessToken: String?): VerifiedAccount? {
        val session = findSession(accessToken) ?: return null
        val account = accounts[session.email]?.takeIf { it.verified } ?: return null
        return VerifiedAccount(session.email, account.userHandle.copyOf())
    }

    override fun createSessionForVerifiedAccount(email: String): SessionResult {
        val normalized = normalizeEmail(email)
        val account = accounts[normalized]?.takeIf { it.verified }
            ?: throw IdentityOperationRequestException("Account is unavailable", HttpStatusCode.Unauthorized.value)
        return createSession(normalized, account, "Signed in with passkey")
    }

    @Synchronized
    override fun createFederatedSession(provider: String, subject: String, email: String?, emailVerified: Boolean): SessionResult {
        if (provider !in setOf("google", "facebook", "oidc") || subject.isBlank() ||
            (provider != "facebook" && !emailVerified)
        ) {
            throw IdentityOperationRequestException("Provider identity could not be verified", HttpStatusCode.Unauthorized.value)
        }
        val identityKey = "$provider:$subject"
        val normalized = federatedAccounts[identityKey]
        if (normalized != null) {
            val account = accounts[normalized]
                ?: throw IdentityOperationRequestException("Provider account is unavailable", HttpStatusCode.Unauthorized.value)
            return createSession(normalized, account, "Signed in with $provider")
        }

        // The Facebook adapter authenticates only the provider subject; no email is requested.
        val profileEmail = if (provider == "facebook") null else normalizeEmail(email)
        val newEmail = profileEmail ?: internalFederatedKey(identityKey)
        if (profileEmail != null && accounts.containsKey(newEmail)) {
            throw IdentityOperationRequestException("An account already uses this email; automatic account linking is disabled", HttpStatusCode.Conflict.value)
        }
        val account = Account(
            passwordHash = "",
            userHandle = ByteArray(32).also(random::nextBytes),
            verified = profileEmail != null,
            verificationCode = null,
            verificationExpiresAt = null,
            profileEmail = profileEmail,
            federated = true,
            displayId = profileEmail ?: "Facebook account",
            displayName = "${provider.replaceFirstChar { it.uppercase() }} account",
        )
        if (accounts.putIfAbsent(newEmail, account) != null) {
            throw IdentityOperationRequestException("An account already uses this email", HttpStatusCode.Conflict.value)
        }
        federatedAccounts[identityKey] = newEmail
        return createSession(newEmail, account, "Signed in with $provider")
    }

    @Synchronized
    override fun reset(): OperationResult {
        accounts.clear()
        sessions.clear()
        federatedAccounts.clear()
        return OperationResult(message = "In-memory email accounts and sessions reset")
    }

    private fun createSession(email: String, account: Account, message: String): SessionResult {
        val access = newSecret()
        val refresh = newSecret()
        val now = Instant.now()
        val session = Session(email, hashToken(access), hashToken(refresh), now.plusSeconds(900), now.plusSeconds(604_800))
        sessions[session.accessHash] = session
        return SessionResult(
            message = message,
            authenticated = account.isAuthenticated(),
            userId = account.displayId ?: email,
            sessionStatus = if (account.isAuthenticated()) "authenticated" else "email_verification_required",
            accessToken = access,
            refreshToken = refresh,
            expiresInSeconds = 900,
            demoCode = null,
        )
    }

    private fun findSession(token: String?): Session? {
        val session = findStoredSession(token) ?: return null
        if (!session.accessExpiresAt.isAfter(Instant.now())) return null
        return session
    }

    private fun findStoredSession(token: String?): Session? {
        if (token.isNullOrBlank()) return null
        return sessions[hashToken(token)]
    }

    private fun secondsLeft(session: Session) = (session.accessExpiresAt.epochSecond - Instant.now().epochSecond).coerceAtLeast(0)
    private fun hashPassword(value: String): String {
        val password = value.toCharArray()
        return try { argon2.hash(2, 19_456, 1, password) } finally { argon2.wipeArray(password) }
    }
    private fun newSecret(): String = ByteArray(32).also(random::nextBytes).let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
    private fun hashToken(token: String): String = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(token.toByteArray()))

    private fun internalFederatedKey(identityKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(identityKey.toByteArray())
        val opaqueId = Base64.getUrlEncoder().withoutPadding().encodeToString(digest).take(32).lowercase()
        return "federated-$opaqueId@identity.invalid"
    }

    private fun Account?.isAuthenticated() = this?.let { it.verified || it.federated } == true
    private fun normalizeEmail(value: String?): String {
        val email = value?.trim()?.lowercase().orEmpty()
        if (email.length > 254 || !email.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))) {
            throw IdentityOperationRequestException("Enter a valid email address")
        }
        return email
    }

    private companion object {
        const val VERIFICATION_TTL_SECONDS = 600L
    }

}
