package dev.mobileidentitylab.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import com.bastiaanjansen.otp.TOTPGenerator
import java.net.URI
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class InMemoryEmailIdentityServiceTest {
    @Test
    fun `a confirmed change cancels pending changes on other sessions without invalidating them`() {
        val service = service()
        val first = registerAndVerify(service)
        val second = service.login(CredentialRequest(EMAIL, PASSWORD))
        val stale = service.requestEmailChange(first.accessToken, EmailChangeRequest("old-request@example.test"))
        val current = service.requestEmailChange(second.accessToken, EmailChangeRequest("current@example.test"))
        service.confirmEmailChange(second.accessToken, EmailVerificationRequest(current.demoCode))
        assertFailsWith<IdentityOperationRequestException> {
            service.confirmEmailChange(first.accessToken, EmailVerificationRequest(stale.demoCode))
        }
        val refreshed = service.refresh(RefreshRequest(first.refreshToken))
        assertEquals(first.accountId, refreshed.accountId)
        assertEquals("current@example.test", refreshed.email)
    }

    @Test
    fun `changing email preserves provider links and rotating sessions and rejects duplicate addresses`() {
        val service = service()
        val local = registerAndVerify(service)
        fun provider() = service.createFederatedSession("google", "subject", "provider@example.test", true)
        val initial = provider()
        assertFailsWith<IdentityOperationRequestException> {
            service.requestEmailChange(initial.accessToken, EmailChangeRequest(EMAIL))
        }
        val change = service.requestEmailChange(initial.accessToken, EmailChangeRequest("New@example.test"))
        val refreshed = service.refresh(RefreshRequest(initial.refreshToken))
        service.confirmEmailChange(refreshed.accessToken, EmailVerificationRequest(change.demoCode))
        val linked = provider()
        assertEquals(initial.accountId, linked.accountId)
        assertEquals("new@example.test", linked.email)
        assertEquals(EMAIL, service.session(local.accessToken).email)
        assertFailsWith<IdentityOperationRequestException> { service.login(CredentialRequest(linked.email, PASSWORD)) }
    }

    @Test
    fun `email changes expire and recheck uniqueness and invalidate old recovery codes`() {
        val clock = TestClock(Instant.parse("2026-01-01T00:00:00Z"))
        val service = InMemoryEmailIdentityService(true, clock)
        val token = registerAndVerify(service).accessToken
        val target = "changed@example.test"
        fun request() = service.requestEmailChange(token, EmailChangeRequest(target)).demoCode
        fun confirm(code: String?) = service.confirmEmailChange(token, EmailVerificationRequest(code))
        val expired = request()
        clock.advanceSeconds(601)
        assertFailsWith<IdentityOperationRequestException> { confirm(expired) }
        val limited = request()
        repeat(5) { assertFailsWith<IdentityOperationRequestException> { confirm("invalid") } }
        assertFailsWith<IdentityOperationRequestException> { confirm(limited) }
        val taken = request()
        service.register(CredentialRequest(target, PASSWORD))
        assertEquals(409, assertFailsWith<IdentityOperationRequestException> { confirm(taken) }.statusCode)
        val recovery = service.startRecovery(RecoveryRequest(EMAIL))
        confirm(service.requestEmailChange(token, EmailChangeRequest("fresh@example.test")).demoCode)
        registerAndVerify(service)
        service.completeRecovery(RecoveryRequest(EMAIL, recovery.demoCode, "replacement password"))
        assertTrue(service.login(CredentialRequest(EMAIL, PASSWORD)).authenticated)
        assertTrue(service.session(token).authenticated)
        assertEquals("fresh@example.test", service.session(token).email)
    }

    @Test
    fun `registration enforces password length and normalizes email`() {
        val service = service()
        val tooShort = assertFailsWith<IdentityOperationRequestException> {
            service.register(CredentialRequest("learner@example.test", "short"))
        }
        assertEquals(400, tooShort.statusCode)

        val unicodeTooShort = assertFailsWith<IdentityOperationRequestException> {
            service.register(CredentialRequest("learner@example.test", "😀".repeat(14)))
        }
        assertEquals(400, unicodeTooShort.statusCode)

        val tooLong = assertFailsWith<IdentityOperationRequestException> {
            service.register(CredentialRequest("learner@example.test", "a".repeat(129)))
        }
        assertEquals(400, tooLong.statusCode)

        val invalidEmail = assertFailsWith<IdentityOperationRequestException> {
            service.register(CredentialRequest("not-an-email", PASSWORD))
        }
        assertEquals(400, invalidEmail.statusCode)

        assertNotNull(service.register(CredentialRequest("minimum@example.test", "a".repeat(15))).accessToken)
        assertNotNull(service.register(CredentialRequest("maximum@example.test", "a".repeat(128))).accessToken)

        val registered = service.register(CredentialRequest(" Learner@Example.Test ", PASSWORD))
        assertEquals("learner@example.test", registered.userId)
        assertEquals("email_verification_required", registered.sessionStatus)
        assertFalse(registered.authenticated)
        assertNotNull(registered.accessToken)
        assertNotNull(registered.refreshToken)
        assertNotNull(registered.demoCode)
    }

    @Test
    fun `registration rejects duplicate normalized email and hides codes outside development`() {
        val service = InMemoryEmailIdentityService(exposeVerificationCode = false)
        val registered = service.register(CredentialRequest("learner@example.test", PASSWORD))
        assertEquals(null, registered.demoCode)

        val duplicate = assertFailsWith<IdentityOperationRequestException> {
            service.register(CredentialRequest(" LEARNER@example.test ", PASSWORD))
        }
        assertEquals(409, duplicate.statusCode)
        assertEquals("An account already exists for this email", duplicate.message)
    }

    @Test
    fun `verification gates login and protected profile until the correct code is used`() {
        val service = service()
        val registered = register(service)
        val accessToken = assertNotNull(registered.accessToken)
        val code = assertNotNull(registered.demoCode)

        val verificationWithoutSession = assertFailsWith<IdentityOperationRequestException> {
            service.verifyEmail(null, EmailVerificationRequest(code))
        }
        assertEquals(401, verificationWithoutSession.statusCode)

        val profileWithoutSession = assertFailsWith<IdentityOperationRequestException> {
            service.profile(null)
        }
        assertEquals(401, profileWithoutSession.statusCode)

        val loginBeforeVerification = assertFailsWith<IdentityOperationRequestException> {
            service.login(CredentialRequest(EMAIL, PASSWORD))
        }
        assertEquals(401, loginBeforeVerification.statusCode)
        assertEquals("Email or password is incorrect", loginBeforeVerification.message)

        val profileBeforeVerification = assertFailsWith<IdentityOperationRequestException> {
            service.profile(accessToken)
        }
        assertEquals(403, profileBeforeVerification.statusCode)

        val wrongCode = if (code == "000000") "000001" else "000000"
        val invalidVerification = assertFailsWith<IdentityOperationRequestException> {
            service.verifyEmail(accessToken, EmailVerificationRequest(wrongCode))
        }
        assertEquals(400, invalidVerification.statusCode)

        assertEquals("Email verified", service.verifyEmail(accessToken, EmailVerificationRequest(code)).message)
        assertTrue(service.session(accessToken).authenticated)
        assertEquals(EMAIL, service.profile(accessToken).profile["email"])

        val login = service.login(CredentialRequest(EMAIL, PASSWORD))
        assertTrue(login.authenticated)
        assertEquals("authenticated", login.sessionStatus)
    }

    @Test
    fun `login returns the same unauthorized error for unknown account and wrong password`() {
        val service = service()
        registerAndVerify(service)
        val unknown = assertFailsWith<IdentityOperationRequestException> {
            service.login(CredentialRequest("unknown@example.test", PASSWORD))
        }
        val wrongPassword = assertFailsWith<IdentityOperationRequestException> {
            service.login(CredentialRequest(EMAIL, "a different long password"))
        }

        assertEquals(401, unknown.statusCode)
        assertEquals(unknown.message, wrongPassword.message)
    }

    @Test
    fun `refresh rotation replaces access and refresh tokens and rejects the old refresh token`() {
        val service = service()
        val registered = registerAndVerify(service)
        val oldAccessToken = assertNotNull(registered.accessToken)
        val oldRefreshToken = assertNotNull(registered.refreshToken)

        val refreshed = service.refresh(RefreshRequest(oldRefreshToken, rotateRefreshToken = true))
        val newAccessToken = assertNotNull(refreshed.accessToken)
        val newRefreshToken = assertNotNull(refreshed.refreshToken)
        assertNotEquals(oldAccessToken, newAccessToken)
        assertNotEquals(oldRefreshToken, newRefreshToken)
        assertEquals("No active session", service.session(oldAccessToken).message)
        assertTrue(service.session(newAccessToken).authenticated)

        val reusedRefreshToken = assertFailsWith<IdentityOperationRequestException> {
            service.refresh(RefreshRequest(oldRefreshToken))
        }
        assertEquals(401, reusedRefreshToken.statusCode)
    }

    @Test
    fun `refresh without rotation retains refresh token but replaces access token`() {
        val service = service()
        val registered = registerAndVerify(service)
        val oldAccessToken = assertNotNull(registered.accessToken)
        val refreshToken = assertNotNull(registered.refreshToken)

        val refreshed = service.refresh(RefreshRequest(refreshToken, rotateRefreshToken = false))

        assertNotEquals(oldAccessToken, refreshed.accessToken)
        assertEquals(refreshToken, refreshed.refreshToken)
        assertTrue(service.session(assertNotNull(refreshed.accessToken)).authenticated)
    }

    @Test
    fun `logout expiry and reset revoke the associated in memory session`() {
        val service = service()
        val registered = registerAndVerify(service)
        val accessToken = assertNotNull(registered.accessToken)

        assertEquals("revoked", service.logout(accessToken).sessionStatus)
        assertEquals("No active session", service.session(accessToken).message)

        service.reset()
        val nextSession = registerAndVerify(service)
        val nextAccessToken = assertNotNull(nextSession.accessToken)
        assertEquals("expired", service.expire(nextAccessToken).sessionStatus)
        assertEquals("No active session", service.session(nextAccessToken).message)

        service.reset()
        val resetLogin = assertFailsWith<IdentityOperationRequestException> {
            service.login(CredentialRequest(EMAIL, PASSWORD))
        }
        assertEquals(401, resetLogin.statusCode)
    }

    @Test
    fun `federated identity requires verified email and does not auto link local accounts`() {
        val service = service()
        val unverified = assertFailsWith<IdentityOperationRequestException> {
            service.createFederatedSession("google", "subject-1", EMAIL, emailVerified = false)
        }
        assertEquals(401, unverified.statusCode)

        registerAndVerify(service)
        val conflict = assertFailsWith<IdentityOperationRequestException> {
            service.createFederatedSession("google", "subject-1", EMAIL, emailVerified = true)
        }
        assertEquals(409, conflict.statusCode)
        assertTrue(conflict.message!!.contains("automatic account linking is disabled"))

        service.reset()
        val first = service.createFederatedSession("google", "subject-1", EMAIL, emailVerified = true)
        val second = service.createFederatedSession("google", "subject-1", EMAIL, emailVerified = true)
        assertTrue(first.authenticated)
        assertTrue(second.authenticated)
        assertEquals(first.userId, second.userId)
    }

    @Test
    fun `facebook identity does not trust or expose the email permission value`() {
        val service = service()
        registerAndVerify(service)
        val facebook = service.createFederatedSession("facebook", "subject-42", null, emailVerified = false)
        assertTrue(facebook.authenticated)
        assertEquals("Facebook account", facebook.userId)
        val profile = service.profile(assertNotNull(facebook.accessToken))
        assertFalse(profile.profile.containsKey("email"))

        val repeated = service.createFederatedSession("facebook", "subject-42", null, emailVerified = false)
        assertEquals("Facebook account", repeated.userId)
        assertTrue(repeated.authenticated)
    }

    @Test
    fun `TOTP enrollment gates password sign in and rejects replay and expired challenges`() {
        val clock = TestClock(Instant.parse("2026-01-01T00:00:00Z"))
        val service = InMemoryEmailIdentityService(exposeVerificationCode = true, clock = clock)
        val session = registerAndVerify(service)
        val setup = service.enrollMfa(assertNotNull(session.accessToken))
        val uri = URI(assertNotNull(setup.provisioningUri))
        assertEquals("otpauth", uri.scheme)
        assertEquals("totp", uri.host)
        assertEquals("/Mobile Identity Lab:$EMAIL", uri.path)
        val parameters = uri.query.split("&").associate { it.substringBefore("=") to it.substringAfter("=") }
        assertEquals("Mobile Identity Lab", parameters["issuer"])
        assertEquals("SHA1", parameters["algorithm"])
        assertEquals("6", parameters["digits"])
        assertEquals("30", parameters["period"])
        val secret = assertNotNull(parameters["secret"])
        assertTrue(secret == setup.secret && secret.matches(Regex("[A-Z2-7]+")))
        val generator = TOTPGenerator.Builder(secret.toByteArray(Charsets.US_ASCII)).build()
        service.confirmMfaEnrollment(assertNotNull(session.accessToken), MfaEnrollmentConfirmationRequest(generator.at(clock.instant())))

        val firstLogin = service.login(CredentialRequest(EMAIL, PASSWORD))
        assertTrue(firstLogin.requiresMfa)
        assertEquals("mfa_pending", firstLogin.sessionStatus)
        assertEquals(null, firstLogin.accessToken)
        assertEquals(null, firstLogin.refreshToken)

        val changedEmail = "mfa@example.test"
        val change = service.requestEmailChange(session.accessToken, EmailChangeRequest(changedEmail))
        service.confirmEmailChange(session.accessToken, EmailVerificationRequest(change.demoCode))
        clock.advanceSeconds(30)
        val code = generator.at(clock.instant())
        val completed = service.verifyMfa(MfaCodeRequest(code = code, challengeId = firstLogin.challengeId))
        assertTrue(completed.authenticated)
        assertEquals(session.accountId, completed.accountId)
        assertEquals(changedEmail, completed.email)
        assertNotNull(completed.accessToken)

        val replayAttempt = service.login(CredentialRequest(changedEmail, PASSWORD))
        val replay = assertFailsWith<IdentityOperationRequestException> {
            service.verifyMfa(MfaCodeRequest(code = code, challengeId = replayAttempt.challengeId))
        }
        assertEquals(401, replay.statusCode)

        val limitedAttempt = service.login(CredentialRequest(changedEmail, PASSWORD))
        repeat(5) {
            assertFailsWith<IdentityOperationRequestException> {
                service.verifyMfa(MfaCodeRequest(code = code, challengeId = limitedAttempt.challengeId))
            }
        }
        val lockedChallenge = assertFailsWith<IdentityOperationRequestException> {
            service.verifyMfa(MfaCodeRequest(code = code, challengeId = limitedAttempt.challengeId))
        }
        assertEquals(401, lockedChallenge.statusCode)

        val expiredAttempt = service.login(CredentialRequest(changedEmail, PASSWORD))
        clock.advanceSeconds(181)
        val expired = assertFailsWith<IdentityOperationRequestException> {
            service.verifyMfa(MfaCodeRequest(code = generator.at(clock.instant()), challengeId = expiredAttempt.challengeId))
        }
        assertEquals(401, expired.statusCode)
    }

    @Test
    fun `TOTP enrollment expires and locks after five invalid codes`() {
        val clock = TestClock(Instant.parse("2026-01-01T00:00:00Z"))
        val service = InMemoryEmailIdentityService(exposeVerificationCode = true, clock = clock)
        val session = registerAndVerify(service)
        val token = assertNotNull(session.accessToken)
        val setup = service.enrollMfa(token)
        val generator = TOTPGenerator.Builder(assertNotNull(setup.secret).toByteArray(Charsets.US_ASCII)).build()
        val correctCode = generator.at(clock.instant())
        val wrongCode = if (correctCode == "000000") "000001" else "000000"
        repeat(5) {
            assertFailsWith<IdentityOperationRequestException> {
                service.confirmMfaEnrollment(token, MfaEnrollmentConfirmationRequest(wrongCode))
            }
        }
        assertTrue(assertFailsWith<IdentityOperationRequestException> {
            service.confirmMfaEnrollment(token, MfaEnrollmentConfirmationRequest(correctCode))
        }.message!!.contains("start again"))

        val secondSetup = service.enrollMfa(token)
        val secondGenerator = TOTPGenerator.Builder(assertNotNull(secondSetup.secret).toByteArray(Charsets.US_ASCII)).build()
        clock.advanceSeconds(181)
        assertTrue(assertFailsWith<IdentityOperationRequestException> {
            service.confirmMfaEnrollment(token, MfaEnrollmentConfirmationRequest(secondGenerator.at(clock.instant())))
        }.message!!.contains("expired"))
    }

    @Test
    fun `recovery has a generic response and resets password while revoking sessions`() {
        val service = service()
        val session = registerAndVerify(service)
        val existing = service.startRecovery(RecoveryRequest(email = EMAIL))
        val unknown = service.startRecovery(RecoveryRequest(email = "unknown@example.test"))
        assertEquals(existing.message, unknown.message)
        val code = assertNotNull(existing.demoCode)
        val unknownCode = assertNotNull(unknown.demoCode)

        val newPassword = "a newly chosen long password"
        val unknownCompletion = service.completeRecovery(RecoveryRequest("unknown@example.test", unknownCode, newPassword))
        assertFailsWith<IdentityOperationRequestException> {
            service.completeRecovery(RecoveryRequest(EMAIL, code, "short"))
        }
        val completed = service.completeRecovery(RecoveryRequest(EMAIL, code, newPassword))
        assertEquals(completed.message, unknownCompletion.message)
        assertEquals("No active session", service.session(assertNotNull(session.accessToken)).message)
        assertEquals(401, assertFailsWith<IdentityOperationRequestException> {
            service.login(CredentialRequest(EMAIL, PASSWORD))
        }.statusCode)
        assertTrue(service.login(CredentialRequest(EMAIL, newPassword)).authenticated)
    }

    @Test
    fun `registration email verification stops accepting codes after five failures`() {
        val service = service()
        val registered = register(service)
        val token = assertNotNull(registered.accessToken)
        val correctCode = assertNotNull(registered.demoCode)
        val wrongCode = if (correctCode == "000000") "000001" else "000000"

        repeat(5) {
            assertFailsWith<IdentityOperationRequestException> {
                service.verifyEmail(token, EmailVerificationRequest(wrongCode))
            }
        }
        val lockedCode = assertFailsWith<IdentityOperationRequestException> {
            service.verifyEmail(token, EmailVerificationRequest(correctCode))
        }
        assertTrue(lockedCode.message!!.contains("expired"))
    }

    @Test
    fun `recovery code is locked after five wrong attempts`() {
        val service = service()
        registerAndVerify(service)
        val code = assertNotNull(service.startRecovery(RecoveryRequest(email = EMAIL)).demoCode)
        val wrongCode = if (code == "000000") "000001" else "000000"
        repeat(5) {
            assertFailsWith<IdentityOperationRequestException> {
                service.completeRecovery(RecoveryRequest(EMAIL, wrongCode, "a replacement long password"))
            }
        }
        assertTrue(service.completeRecovery(RecoveryRequest(EMAIL, code, "a replacement long password")).message.contains("If the recovery request is valid"))
        assertTrue(service.login(CredentialRequest(EMAIL, PASSWORD)).authenticated)
    }

    private fun service() = InMemoryEmailIdentityService(exposeVerificationCode = true)

    private class TestClock(private var current: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = current
        fun advanceSeconds(seconds: Long) { current = current.plusSeconds(seconds) }
    }

    private fun register(service: EmailIdentityService) =
        service.register(CredentialRequest(EMAIL, PASSWORD))

    private fun registerAndVerify(service: EmailIdentityService): SessionResult {
        val registered = register(service)
        service.verifyEmail(
            assertNotNull(registered.accessToken),
            EmailVerificationRequest(assertNotNull(registered.demoCode)),
        )
        return registered
    }

    private companion object {
        const val EMAIL = "learner@example.test"
        const val PASSWORD = "correct horse battery staple"
    }
}
