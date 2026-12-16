package dev.mobileidentitylab.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class InMemoryEmailIdentityServiceTest {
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

    private fun service() = InMemoryEmailIdentityService(exposeVerificationCode = true)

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
