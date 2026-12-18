package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.OperationResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.data.repository.ApiResponseException
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.domain.session.InMemorySessionManager
import dev.mobileidentitylab.domain.session.StoredTokens
import dev.mobileidentitylab.domain.session.TokenStorage
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountVerificationUseCasesTest {
    private val storage = TestTokenStorage()
    private val sessions = InMemorySessionManager(storage)
    private val registrationRequests = mutableListOf<String?>()
    private val accountRequests = mutableListOf<String?>()
    private var rejectChallenge = false
    private val authentication = Proxy.newProxyInstance(
        AuthenticationRepository::class.java.classLoader,
        arrayOf(AuthenticationRepository::class.java),
    ) { _, method, args ->
        check(method.name == "verifyEmail")
        val code = args[0] as String?
        registrationRequests += code
        OperationResponse(message = "Registration verification", demoCode = if (code == null) "123456" else null)
    } as AuthenticationRepository
    private val accounts = object : AccountRepository {
        override suspend fun confirmMfaEnrollment(code: String): Boolean {
            accountRequests += code
            return true
        }

        override suspend fun verifyMfa(challengeId: String, code: String): SessionResponse {
            accountRequests += code
            assertEquals("test-challenge", challengeId)
            if (rejectChallenge) throw ApiResponseException("Invalid code", 401)
            return SessionResponse(
                simulated = false,
                authenticated = true,
                sessionStatus = "authenticated",
                userId = "learner@example.test",
                mfaEnabled = true,
                accessToken = "verified-access",
                refreshToken = "verified-refresh",
            )
        }

        override suspend fun verifyEmail(code: String?): OperationResponse {
            accountRequests += code
            return OperationResponse(simulated = false, message = "Changed", accountId = "owner", email = "new@example.test")
        }

        override suspend fun enrollMfa() = error("Unexpected MFA enrollment")
        override suspend fun startAccountRecovery(email: String) = error("Unexpected recovery request")
        override suspend fun completeAccountRecovery(email: String, code: String, newPassword: String) = error("Unexpected recovery confirmation")
        override suspend fun requestEmailChange(newEmail: String) = error("Unexpected email change")
        override suspend fun simulateAgeAssuranceScenario(scenario: String) = error("Unexpected age assurance")
    }

    @Test
    fun `registration verification promotes the existing session only after confirmation`() = runBlocking {
        sessions.acceptSession(
            SessionResponse(
                simulated = false,
                sessionStatus = "email_verification_required",
                userId = "learner@example.test",
                expiresInSeconds = 600,
                accessToken = "pending-access",
                refreshToken = "pending-refresh",
            ),
            TokenStorageMode.DATASTORE,
        )
        val email = VerifyEmailUseCase(authentication, accounts, sessions, storage)

        assertEquals("123456", email.requestCode())
        assertFalse(sessions.state.value.authenticated)

        val originalDeadline = sessions.state.value.expiresAt
        email.verify(" 123456 ")

        assertEquals(listOf(null, "123456"), registrationRequests)
        assertTrue(accountRequests.isEmpty())
        assertTrue(sessions.state.value.authenticated)
        assertEquals(originalDeadline, sessions.state.value.expiresAt)
        assertEquals("pending-access", storage.accessToken())
        assertEquals("pending-refresh", storage.refreshToken())
    }

    @Test
    fun `account email verification uses the simulated account repository without changing the session`() = runBlocking {
        val existing = sessions.state.value
        val email = VerifyEmailUseCase(authentication, accounts, sessions, storage)

        email.requestCode()
        email.verify(" 123456 ")

        assertTrue(registrationRequests.isEmpty())
        assertEquals(listOf(null, "123456"), accountRequests)
        assertEquals(existing, sessions.state.value)
    }

    @Test
    fun `confirmed email updates the current account without replacing its credentials or MFA state`() = runBlocking {
        sessions.acceptSession(
            SessionResponse(
                accountId = "owner", userId = "old@example.test", authenticated = true,
                mfaEnabled = true, accessToken = "access", refreshToken = "refresh",
            ),
            TokenStorageMode.IN_MEMORY,
        )
        VerifyEmailUseCase(authentication, accounts, sessions, storage).confirmChange("123456")
        val current = sessions.state.value
        assertEquals("owner", current.accountId)
        assertEquals("new@example.test", current.email)
        assertTrue(current.mfaEnabled && current.authenticated)
        assertTrue(storage.accessToken() == "access" && storage.refreshToken() == "refresh")
    }

    @Test
    fun `enrollment updates MFA status without touching the token pair`() = runBlocking {
        sessions.acceptSession(
            SessionResponse(
                authenticated = true,
                sessionStatus = "authenticated",
                userId = "learner@example.test",
                accessToken = "active-access",
                refreshToken = "active-refresh",
            ),
            TokenStorageMode.DATASTORE,
        )

        MfaUseCase(accounts, sessions, storage).confirmEnrollment(" 123456 ")

        assertEquals(listOf("123456"), accountRequests)
        assertTrue(sessions.state.value.mfaEnabled)
        assertEquals("active-access", storage.accessToken())
        assertEquals("active-refresh", storage.refreshToken())
    }

    @Test
    fun `cancelling a rejected challenge allows fresh sign in and preserves a later session`() = runBlocking {
        sessions.acceptSession(
            SessionResponse(sessionStatus = "mfa_pending", requiresMfa = true, challengeId = "test-challenge"),
            TokenStorageMode.IN_MEMORY,
        )
        val mfa = MfaUseCase(accounts, sessions, storage)
        rejectChallenge = true
        assertTrue(runCatching { mfa.verifyChallenge("111111") }.exceptionOrNull() is ApiResponseException)
        mfa.cancelChallenge()
        assertFalse(sessions.state.value.requiresMfa)
        assertNull(sessions.state.value.challengeId)
        assertEquals("anonymous", sessions.state.value.status)

        sessions.acceptSession(
            SessionResponse(authenticated = true, sessionStatus = "authenticated"),
            TokenStorageMode.IN_MEMORY,
        )
        mfa.cancelChallenge()
        assertTrue(sessions.state.value.authenticated)
    }

    @Test
    fun `challenge rejection keeps the pending session and success stores the verified pair`() = runBlocking {
        sessions.acceptSession(
            SessionResponse(
                sessionStatus = "mfa_pending",
                userId = "learner@example.test",
                requiresMfa = true,
                challengeId = "test-challenge",
            ),
            TokenStorageMode.IN_MEMORY,
        )
        val mfa = MfaUseCase(accounts, sessions, storage)

        rejectChallenge = true
        assertTrue(runCatching { mfa.verifyChallenge("111111") }.exceptionOrNull() is ApiResponseException)
        assertTrue(sessions.state.value.requiresMfa)
        assertNull(storage.accessToken())

        rejectChallenge = false
        mfa.verifyChallenge(" 123456 ")

        assertEquals(
            listOf("111111", "123456"),
            accountRequests,
        )
        assertTrue(sessions.state.value.authenticated)
        assertFalse(sessions.state.value.requiresMfa)
        assertEquals("verified-access", storage.accessToken())
        assertEquals("verified-refresh", storage.refreshToken())
        assertEquals(TokenStorageMode.DATASTORE, storage.restore()?.mode)
    }

    private class TestTokenStorage : TokenStorage {
        private var stored: StoredTokens? = null

        override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) {
            stored = StoredTokens(requireNotNull(accessToken), requireNotNull(refreshToken), mode)
        }

        override suspend fun selectedMode() = TokenStorageMode.DATASTORE
        override suspend fun selectMode(mode: TokenStorageMode) = Unit
        override suspend fun restore() = stored
        override suspend fun clear() { stored = null }
        override fun accessToken() = stored?.accessToken
        override fun refreshToken() = stored?.refreshToken
    }
}
