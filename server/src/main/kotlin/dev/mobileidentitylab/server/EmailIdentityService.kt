package dev.mobileidentitylab.server

import de.mkammerer.argon2.Argon2Factory
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.Clock
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import io.ktor.http.HttpStatusCode
import com.bastiaanjansen.otp.TOTPGenerator
import com.bastiaanjansen.otp.SecretGenerator

data class CredentialRequest(val email: String? = null, val password: String? = null)
data class RefreshRequest(val refreshToken: String? = null, val rotateRefreshToken: Boolean = true)
data class EmailChangeRequest(val newEmail: String? = null)
data class EmailVerificationRequest(val code: String? = null)
data class MfaEnrollmentConfirmationRequest(val code: String? = null)
data class MfaCodeRequest(val code: String? = null, val challengeId: String? = null)
data class RecoveryRequest(val email: String? = null, val code: String? = null, val newPassword: String? = null)
data class MfaSetupResult(val simulated: Boolean = false, val message: String, val secret: String? = null, val provisioningUri: String? = null)
data class SessionResult(
    val simulated: Boolean = false,
    val message: String,
    val authenticated: Boolean = false,
    val userId: String? = null,
    val accountId: String? = null,
    val email: String? = null,
    val sessionStatus: String = "anonymous",
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val expiresInSeconds: Long? = null,
    val demoCode: String? = null,
    val requiresMfa: Boolean = false,
    val challengeId: String? = null,
    val mfaEnabled: Boolean = false,
)
data class OperationResult(
    val simulated: Boolean = false,
    val message: String,
    val sessionStatus: String? = null,
    val demoCode: String? = null,
    val mfaEnabled: Boolean? = null,
    val accountId: String? = null,
    val email: String? = null,
)
data class ProfileResult(val simulated: Boolean = false, val message: String, val profile: Map<String, String>)

interface EmailIdentityService {
    fun register(request: CredentialRequest): SessionResult
    fun login(request: CredentialRequest): SessionResult
    fun session(accessToken: String?): SessionResult
    fun refresh(request: RefreshRequest): SessionResult
    fun logout(accessToken: String?): OperationResult
    fun expire(accessToken: String?): OperationResult
    fun verifyEmail(accessToken: String?, request: EmailVerificationRequest): OperationResult
    fun requestEmailChange(accessToken: String?, request: EmailChangeRequest): OperationResult
    fun confirmEmailChange(accessToken: String?, request: EmailVerificationRequest): OperationResult
    fun profile(accessToken: String?): ProfileResult
    fun reset(): OperationResult
    fun verifiedAccount(accessToken: String?): VerifiedAccount?
    fun createSessionForVerifiedAccount(accountId: String): SessionResult
    fun createFederatedSession(provider: String, subject: String, email: String?, emailVerified: Boolean): SessionResult
    fun enrollMfa(accessToken: String?): MfaSetupResult
    fun confirmMfaEnrollment(accessToken: String?, request: MfaEnrollmentConfirmationRequest): OperationResult
    fun verifyMfa(request: MfaCodeRequest): SessionResult
    fun startRecovery(request: RecoveryRequest): OperationResult
    fun completeRecovery(request: RecoveryRequest): OperationResult
}

data class VerifiedAccount(val accountId: String, val email: String, val userHandle: ByteArray)

/** Local learning implementation: passwords are Argon2id-hashed, while accounts and sessions live only in memory. */
class InMemoryEmailIdentityService(
    private val exposeVerificationCode: Boolean = System.getenv("APP_ENV") == "development",
    private val clock: Clock = Clock.systemUTC(),
) : EmailIdentityService {
    private data class Account(
        val passwordHash: String,
        val userHandle: ByteArray,
        val verified: Boolean,
        val verificationCode: String?,
        val verificationExpiresAt: Instant?,
        val verificationAttempts: Int = 0,
        val profileEmail: String? = null,
        val federated: Boolean = false,
        val displayId: String? = null,
        val displayName: String? = null,
        val totpSecret: String? = null,
        val pendingTotpSecret: String? = null,
        val pendingTotpExpiresAt: Instant? = null,
        val pendingTotpAttempts: Int = 0,
        val lastTotpStep: Long = -1,
        val mfaWindowStartedAt: Instant? = null,
        val mfaChallengesStarted: Int = 0,
    )
    private data class Session(
        val accountId: String,
        var accessHash: String,
        var refreshHash: String,
        var accessExpiresAt: Instant,
        val refreshExpiresAt: Instant,
        var change: EmailChange? = null,
    )
    private data class EmailChange(val target: String, val code: String, val expiresAt: Instant, var attempts: Int = 0)
    private data class PendingChallenge(val accountId: String, val expiresAt: Instant, var attempts: Int = 0)
    private data class RecoveryChallenge(val code: String, val expiresAt: Instant, val localPasswordAccount: Boolean, var attempts: Int = 0)

    private val random = SecureRandom()
    private val argon2 = Argon2Factory.create(Argon2Factory.Argon2Types.ARGON2id)
    private val dummyPasswordHash = hashPassword("dummy password for unknown accounts")
    private val accounts = ConcurrentHashMap<String, Account>()
    private val accountByEmail = mutableMapOf<String, String>()
    private val sessions = ConcurrentHashMap<String, Session>()
    private val federatedAccounts = ConcurrentHashMap<String, String>()
    private val mfaChallenges = ConcurrentHashMap<String, PendingChallenge>()
    private val recoveryChallenges = ConcurrentHashMap<String, RecoveryChallenge>()
    private val recoveryRequestWindows = ConcurrentHashMap<String, Pair<Instant, Int>>()

    @Synchronized
    override fun register(request: CredentialRequest): SessionResult {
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
            verificationExpiresAt = clock.instant().plusSeconds(VERIFICATION_TTL_SECONDS),
            profileEmail = email,
            displayId = email,
            displayName = "Lab Test User",
        )
        if (accountByEmail.containsKey(email)) {
            throw IdentityOperationRequestException("An account already exists for this email", HttpStatusCode.Conflict.value)
        }
        val accountId = UUID.randomUUID().toString()
        accounts[accountId] = account
        accountByEmail[email] = accountId
        return createSession(accountId, account, "Registration created; verify the email to enable the profile")
            .copy(demoCode = code.takeIf { exposeVerificationCode })
    }

    @Synchronized
    override fun login(request: CredentialRequest): SessionResult {
        val email = normalizeEmail(request.email)
        val accountId = accountByEmail[email]
        val account = accountId?.let(accounts::get)
        val password = request.password?.toCharArray()
            ?: throw IdentityOperationRequestException("Email or password is incorrect", HttpStatusCode.Unauthorized.value)
        val validPassword = try {
            argon2.verify(account?.passwordHash?.takeIf { it.isNotEmpty() } ?: dummyPasswordHash, password)
        } finally {
            argon2.wipeArray(password)
        }
        if (!validPassword || account == null || account.federated || !account.verified) {
            throw IdentityOperationRequestException("Email or password is incorrect", HttpStatusCode.Unauthorized.value)
        }
        return createSession(accountId, account, "Signed in")
    }

    @Synchronized
    override fun session(accessToken: String?): SessionResult {
        val session = findSession(accessToken) ?: return SessionResult(message = "No active session")
        val account = accounts[session.accountId]
        val authenticated = account.isAuthenticated()
        return SessionResult(
            message = if (authenticated) "Session is active" else "Email verification is required",
            authenticated = authenticated,
            userId = account?.displayId,
            accountId = session.accountId,
            email = account?.profileEmail,
            sessionStatus = if (authenticated) "authenticated" else "email_verification_required",
            expiresInSeconds = secondsLeft(session),
            mfaEnabled = account?.totpSecret != null,
        )
    }

    @Synchronized
    override fun refresh(request: RefreshRequest): SessionResult {
        val refreshCredential = request.refreshToken?.takeIf { it.isNotBlank() }
            ?: throw IdentityOperationRequestException("Refresh token is required")
        val tokenHash = hashToken(refreshCredential)
        val session = sessions.values.firstOrNull { it.refreshHash == tokenHash && it.refreshExpiresAt.isAfter(clock.instant()) }
            ?: throw IdentityOperationRequestException("Refresh token is invalid or expired", HttpStatusCode.Unauthorized.value)
        sessions.remove(session.accessHash)
        val accessToken = newSecret()
        session.accessHash = hashToken(accessToken)
        session.accessExpiresAt = clock.instant().plusSeconds(900)
        val refreshToken = if (request.rotateRefreshToken) newSecret() else null
        if (refreshToken != null) session.refreshHash = hashToken(refreshToken)
        sessions[session.accessHash] = session
        return SessionResult(
            message = if (request.rotateRefreshToken) "Access token refreshed and refresh token rotated" else "Access token refreshed",
            authenticated = accounts[session.accountId].isAuthenticated(),
            userId = accounts[session.accountId]?.displayId,
            accountId = session.accountId,
            email = accounts[session.accountId]?.profileEmail,
            sessionStatus = if (accounts[session.accountId].isAuthenticated()) "authenticated" else "email_verification_required",
            accessToken = accessToken,
            refreshToken = refreshToken ?: refreshCredential,
            expiresInSeconds = secondsLeft(session),
            mfaEnabled = accounts[session.accountId]?.totpSecret != null,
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
        val account = accounts[session.accountId] ?: throw IdentityOperationRequestException("Account not found")
        if (account.verified) return OperationResult(message = "Email is already verified")
        val expiresAt = account.verificationExpiresAt
        if (expiresAt == null || !expiresAt.isAfter(clock.instant())) {
            throw IdentityOperationRequestException("Verification code has expired; restart the local lab account")
        }
        if (request.code == null) {
            return OperationResult(
                message = "Use the local development verification code",
                demoCode = account.verificationCode.takeIf { exposeVerificationCode },
            )
        }
        if (account.verificationCode == null || !MessageDigest.isEqual(account.verificationCode.toByteArray(), request.code.toByteArray())) {
            val attempts = account.verificationAttempts + 1
            accounts[session.accountId] = account.copy(
                verificationCode = if (attempts >= MAX_CODE_ATTEMPTS) null else account.verificationCode,
                verificationExpiresAt = if (attempts >= MAX_CODE_ATTEMPTS) null else account.verificationExpiresAt,
                verificationAttempts = attempts,
            )
            throw IdentityOperationRequestException("Verification code is invalid")
        }
        accounts[session.accountId] = account.copy(verified = true, verificationCode = null, verificationExpiresAt = null, verificationAttempts = 0)
        return OperationResult(message = "Email verified")
    }

    private fun emailChangeSession(accessToken: String?): Session {
        val session = findSession(accessToken)
            ?: throw IdentityOperationRequestException("Sign in before changing email", HttpStatusCode.Unauthorized.value)
        if (!accounts[session.accountId].isAuthenticated()) {
            throw IdentityOperationRequestException("Verify your email first", HttpStatusCode.Forbidden.value)
        }
        return session
    }

    @Synchronized
    override fun requestEmailChange(accessToken: String?, request: EmailChangeRequest): OperationResult {
        val session = emailChangeSession(accessToken)
        if (!exposeVerificationCode) throw IdentityOperationRequestException("Email delivery is unavailable", 503)
        val target = normalizeEmail(request.newEmail)
        requireAvailableEmail(target)
        val code = random.nextInt(1_000_000).toString().padStart(6, '0')
        session.change = EmailChange(target, code, clock.instant().plusSeconds(VERIFICATION_TTL_SECONDS))
        return OperationResult(message = "Use the local development code", demoCode = code)
    }

    private fun requireAvailableEmail(email: String) {
        if (email in accountByEmail) throw IdentityOperationRequestException("Email already in use", 409)
    }

    @Synchronized
    override fun confirmEmailChange(accessToken: String?, request: EmailVerificationRequest): OperationResult {
        val session = emailChangeSession(accessToken)
        val change = session.change ?: throw IdentityOperationRequestException("Request an email change first")
        if (!change.expiresAt.isAfter(clock.instant())) {
            session.change = null
            throw IdentityOperationRequestException("Code expired. Request a new email change.")
        }
        if (!MessageDigest.isEqual(change.code.toByteArray(), request.code.orEmpty().toByteArray())) {
            if (++change.attempts >= MAX_CODE_ATTEMPTS) session.change = null
            throw IdentityOperationRequestException("Invalid email change code")
        }
        requireAvailableEmail(change.target)
        val id = session.accountId
        val account = accounts.getValue(id)
        account.profileEmail?.let {
            accountByEmail.remove(it)
            recoveryChallenges.remove(it)
        }
        recoveryChallenges.remove(change.target)
        accountByEmail[change.target] = id
        accounts[id] = account.copy(profileEmail = change.target, displayId = change.target, verified = true)
        sessions.values.filter { it.accountId == id }.forEach { it.change = null }
        return OperationResult(message = "Email changed", accountId = id, email = change.target)
    }

    @Synchronized
    override fun profile(accessToken: String?): ProfileResult {
        val session = findSession(accessToken) ?: throw IdentityOperationRequestException("Sign in to access the protected profile", HttpStatusCode.Unauthorized.value)
        val account = accounts[session.accountId]
        if (account?.isAuthenticated() != true) throw IdentityOperationRequestException("Verify your email to access the profile", HttpStatusCode.Forbidden.value)
        val profile = buildMap {
            account.profileEmail?.let { put("email", it) }
            put("displayName", account.displayName ?: "Lab Test User")
        }
        return ProfileResult(message = "Protected profile returned", profile = profile)
    }

    @Synchronized
    override fun verifiedAccount(accessToken: String?): VerifiedAccount? {
        val session = findSession(accessToken) ?: return null
        val account = accounts[session.accountId]?.takeIf { it.verified } ?: return null
        return VerifiedAccount(session.accountId, checkNotNull(account.profileEmail), account.userHandle.copyOf())
    }

    @Synchronized
    override fun createSessionForVerifiedAccount(accountId: String): SessionResult {
        val account = accounts[accountId]?.takeIf { it.verified }
            ?: throw IdentityOperationRequestException("Account is unavailable", HttpStatusCode.Unauthorized.value)
        return createSession(accountId, account, "Signed in with passkey")
    }

    @Synchronized
    override fun createFederatedSession(provider: String, subject: String, email: String?, emailVerified: Boolean): SessionResult {
        if (provider !in setOf("google", "facebook", "oidc") || subject.isBlank() ||
            (provider != "facebook" && !emailVerified)
        ) {
            throw IdentityOperationRequestException("Provider identity could not be verified", HttpStatusCode.Unauthorized.value)
        }
        val identityKey = "$provider:$subject"
        val linkedId = federatedAccounts[identityKey]
        if (linkedId != null) {
            val account = accounts[linkedId]
                ?: throw IdentityOperationRequestException("Provider account is unavailable", HttpStatusCode.Unauthorized.value)
            return createSession(linkedId, account, "Signed in with $provider")
        }

        // The Facebook adapter authenticates only the provider subject; no email is requested.
        val profileEmail = if (provider == "facebook") null else normalizeEmail(email)
        if (profileEmail != null && accountByEmail.containsKey(profileEmail)) {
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
        val accountId = UUID.randomUUID().toString()
        accounts[accountId] = account
        if (profileEmail != null) accountByEmail[profileEmail] = accountId
        federatedAccounts[identityKey] = accountId
        return createSession(accountId, account, "Signed in with $provider")
    }

    @Synchronized
    override fun enrollMfa(accessToken: String?): MfaSetupResult {
        val session = findSession(accessToken) ?: throw IdentityOperationRequestException("Sign in before enrolling MFA", HttpStatusCode.Unauthorized.value)
        val account = accounts[session.accountId]?.takeIf { it.isAuthenticated() }
            ?: throw IdentityOperationRequestException("Verify your email before enrolling MFA", HttpStatusCode.Forbidden.value)
        val secret = String(SecretGenerator.generate(), Charsets.US_ASCII)
        accounts[session.accountId] = account.copy(
            pendingTotpSecret = secret,
            pendingTotpExpiresAt = clock.instant().plusSeconds(MFA_CHALLENGE_TTL_SECONDS),
            pendingTotpAttempts = 0,
        )
        val uri = TOTPGenerator.Builder(secret.toByteArray(Charsets.US_ASCII)).build()
            .getURI("Mobile Identity Lab", account.displayId ?: session.accountId).toString()
        return MfaSetupResult(message = "Scan the setup URI, then confirm with your authenticator code", secret = secret, provisioningUri = uri)
    }

    @Synchronized
    override fun confirmMfaEnrollment(accessToken: String?, request: MfaEnrollmentConfirmationRequest): OperationResult {
        val session = findSession(accessToken) ?: throw IdentityOperationRequestException("Sign in before enrolling MFA", HttpStatusCode.Unauthorized.value)
        val account = accounts[session.accountId] ?: throw IdentityOperationRequestException("Account not found")
        val secret = account.pendingTotpSecret
            ?: throw IdentityOperationRequestException("MFA enrollment expired or attempts exceeded; start again")
        if (account.pendingTotpExpiresAt?.isAfter(clock.instant()) != true || account.pendingTotpAttempts >= MAX_CODE_ATTEMPTS) {
            accounts[session.accountId] = account.copy(pendingTotpSecret = null, pendingTotpExpiresAt = null)
            throw IdentityOperationRequestException("MFA enrollment expired or attempts exceeded; start again")
        }
        val step = matchingTotpStep(secret, request.code)
        if (step == null) {
            val attempts = account.pendingTotpAttempts + 1
            accounts[session.accountId] = account.copy(
                pendingTotpSecret = if (attempts >= MAX_CODE_ATTEMPTS) null else secret,
                pendingTotpExpiresAt = if (attempts >= MAX_CODE_ATTEMPTS) null else account.pendingTotpExpiresAt,
                pendingTotpAttempts = attempts,
            )
            throw IdentityOperationRequestException("Authenticator code is invalid")
        }
        accounts[session.accountId] = account.copy(
            totpSecret = secret,
            pendingTotpSecret = null,
            pendingTotpExpiresAt = null,
            pendingTotpAttempts = 0,
            lastTotpStep = step,
        )
        mfaChallenges.entries.removeIf { it.value.accountId == session.accountId }
        sessions.entries.removeIf { it.value.accountId == session.accountId && it.key != session.accessHash }
        return OperationResult(message = "Authenticator MFA enabled", mfaEnabled = true)
    }

    @Synchronized
    override fun verifyMfa(request: MfaCodeRequest): SessionResult {
        val challengeId = request.challengeId?.takeIf { it.isNotBlank() }
            ?: throw IdentityOperationRequestException("MFA challenge is required")
        val challenge = mfaChallenges[challengeId]
            ?: throw IdentityOperationRequestException("MFA challenge is invalid or expired", HttpStatusCode.Unauthorized.value)
        if (!challenge.expiresAt.isAfter(clock.instant()) || challenge.attempts >= MAX_CODE_ATTEMPTS) {
            mfaChallenges.remove(challengeId)
            throw IdentityOperationRequestException("MFA challenge is invalid or expired", HttpStatusCode.Unauthorized.value)
        }
        val account = accounts[challenge.accountId] ?: run { mfaChallenges.remove(challengeId); throw IdentityOperationRequestException("MFA challenge is invalid or expired", HttpStatusCode.Unauthorized.value) }
        val step = matchingTotpStep(account.totpSecret, request.code)
        if (step == null || step <= account.lastTotpStep) {
            challenge.attempts++
            if (challenge.attempts >= MAX_CODE_ATTEMPTS) mfaChallenges.remove(challengeId)
            throw IdentityOperationRequestException("Authenticator code is invalid", HttpStatusCode.Unauthorized.value)
        }
        mfaChallenges.remove(challengeId)
        accounts[challenge.accountId] = account.copy(lastTotpStep = step)
        return issueSession(challenge.accountId, account, "MFA verified; signed in")
    }

    @Synchronized
    override fun startRecovery(request: RecoveryRequest): OperationResult {
        val email = normalizeEmail(request.email)
        val now = clock.instant()
        recoveryChallenges.entries.removeIf { !it.value.expiresAt.isAfter(now) }
        recoveryRequestWindows.entries.removeIf { !it.value.first.plusSeconds(RECOVERY_TTL_SECONDS).isAfter(now) }
        val previous = recoveryRequestWindows[email]
        if (previous != null && previous.first.plusSeconds(RECOVERY_TTL_SECONDS).isAfter(now) && previous.second >= MAX_CODE_ATTEMPTS) {
            return OperationResult(message = "If a local password account exists, recovery instructions are ready.")
        }
        recoveryRequestWindows[email] = if (previous == null || !previous.first.plusSeconds(RECOVERY_TTL_SECONDS).isAfter(now)) now to 1 else previous.first to (previous.second + 1)
        recoveryChallenges.remove(email)
        val accountId = accountByEmail[email]
        val account = accountId?.let(accounts::get)
        recoveryChallenges[email] = RecoveryChallenge(
            code = "%06d".format(random.nextInt(1_000_000)),
            expiresAt = clock.instant().plusSeconds(RECOVERY_TTL_SECONDS),
            localPasswordAccount = account?.passwordHash?.isNotEmpty() == true,
        )
        return OperationResult(
            message = "If a local password account exists, recovery instructions are ready.",
            demoCode = recoveryChallenges[email]?.code?.takeIf { exposeVerificationCode },
        )
    }

    @Synchronized
    override fun completeRecovery(request: RecoveryRequest): OperationResult {
        val email = normalizeEmail(request.email)
        val challenge = recoveryChallenges[email]
            ?: return OperationResult(message = RECOVERY_COMPLETE_MESSAGE)
        if (!challenge.expiresAt.isAfter(clock.instant()) || challenge.attempts >= MAX_CODE_ATTEMPTS) {
            recoveryChallenges.remove(email)
            return OperationResult(message = RECOVERY_COMPLETE_MESSAGE)
        }
        val code = request.code.orEmpty()
        if (!MessageDigest.isEqual(challenge.code.toByteArray(), code.toByteArray())) {
            challenge.attempts++
            if (challenge.attempts >= MAX_CODE_ATTEMPTS) recoveryChallenges.remove(email)
            throw IdentityOperationRequestException("Recovery code is invalid")
        }
        val password = request.newPassword ?: throw IdentityOperationRequestException("New password is required")
        validatePassword(password)
        val accountId = accountByEmail[email]
        val account = accountId?.let(accounts::get)
        if (challenge.localPasswordAccount && account != null && account.passwordHash.isNotEmpty()) {
            accounts[accountId] = account.copy(passwordHash = hashPassword(password))
            sessions.entries.removeIf { it.value.accountId == accountId }
            mfaChallenges.entries.removeIf { it.value.accountId == accountId }
        }
        recoveryChallenges.remove(email)
        return OperationResult(message = RECOVERY_COMPLETE_MESSAGE)
    }

    @Synchronized
    override fun reset(): OperationResult {
        accounts.clear()
        accountByEmail.clear()
        sessions.clear()
        federatedAccounts.clear()
        mfaChallenges.clear()
        recoveryChallenges.clear()
        recoveryRequestWindows.clear()
        return OperationResult(message = "In-memory email accounts and sessions reset")
    }

    private fun createSession(accountId: String, account: Account, message: String): SessionResult {
        if (account.totpSecret != null) {
            val now = clock.instant()
            mfaChallenges.entries.removeIf { !it.value.expiresAt.isAfter(now) }
            val sameWindow = account.mfaWindowStartedAt?.plusSeconds(MFA_CHALLENGE_TTL_SECONDS)?.isAfter(now) == true
            if (sameWindow && account.mfaChallengesStarted >= MAX_CODE_ATTEMPTS) {
                throw IdentityOperationRequestException("Too many MFA challenges; try again later", HttpStatusCode.TooManyRequests.value)
            }
            accounts[accountId] = account.copy(
                mfaWindowStartedAt = if (sameWindow) account.mfaWindowStartedAt else now,
                mfaChallengesStarted = if (sameWindow) account.mfaChallengesStarted + 1 else 1,
            )
            val challengeId = newSecret()
            mfaChallenges[challengeId] = PendingChallenge(accountId, now.plusSeconds(MFA_CHALLENGE_TTL_SECONDS))
            return SessionResult(message = "Authenticator code required", userId = account.displayId, accountId = accountId, email = account.profileEmail,
                sessionStatus = "mfa_pending", requiresMfa = true, challengeId = challengeId, mfaEnabled = true)
        }
        return issueSession(accountId, account, message)
    }

    private fun issueSession(accountId: String, account: Account, message: String): SessionResult {
        val access = newSecret()
        val refresh = newSecret()
        val now = clock.instant()
        val session = Session(accountId, hashToken(access), hashToken(refresh), now.plusSeconds(900), now.plusSeconds(604_800))
        sessions[session.accessHash] = session
        return SessionResult(
            message = message,
            authenticated = account.isAuthenticated(),
            userId = account.displayId, accountId = accountId, email = account.profileEmail,
            sessionStatus = if (account.isAuthenticated()) "authenticated" else "email_verification_required",
            accessToken = access,
            refreshToken = refresh,
            expiresInSeconds = 900,
            demoCode = null,
            mfaEnabled = account.totpSecret != null,
        )
    }

    private fun matchingTotpStep(secret: String?, code: String?): Long? {
        if (secret == null || code.isNullOrBlank() || code.length != 6 || code.any { !it.isDigit() }) return null
        val generator = TOTPGenerator.Builder(secret.toByteArray(Charsets.US_ASCII)).build()
        val now = clock.instant().epochSecond / 30
        return (now - 1..now).firstOrNull { step ->
            val expected = generator.at(Instant.ofEpochSecond(step * 30))
            MessageDigest.isEqual(expected.toByteArray(), code.toByteArray())
        }
    }

    private fun validatePassword(rawPassword: String) {
        val length = rawPassword.codePointCount(0, rawPassword.length)
        if (length < 15) throw IdentityOperationRequestException("Password must be at least 15 characters")
        if (length > 128) throw IdentityOperationRequestException("Password must be at most 128 characters")
    }

    private fun findSession(token: String?): Session? {
        val session = findStoredSession(token) ?: return null
        if (!session.accessExpiresAt.isAfter(clock.instant())) return null
        return session
    }

    private fun findStoredSession(token: String?): Session? {
        if (token.isNullOrBlank()) return null
        return sessions[hashToken(token)]
    }

    private fun secondsLeft(session: Session) = (session.accessExpiresAt.epochSecond - clock.instant().epochSecond).coerceAtLeast(0)
    private fun hashPassword(value: String): String {
        val password = value.toCharArray()
        return try { argon2.hash(2, 19_456, 1, password) } finally { argon2.wipeArray(password) }
    }
    private fun newSecret(): String = ByteArray(32).also(random::nextBytes).let { Base64.getUrlEncoder().withoutPadding().encodeToString(it) }
    private fun hashToken(token: String): String = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(token.toByteArray()))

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
        const val RECOVERY_TTL_SECONDS = 600L
        const val MFA_CHALLENGE_TTL_SECONDS = 180L
        const val MAX_CODE_ATTEMPTS = 5
        const val RECOVERY_COMPLETE_MESSAGE = "If the recovery request is valid, the local password has been updated and active sessions revoked."
    }

}
