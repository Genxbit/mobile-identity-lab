package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.ProfileResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.data.repository.ApiResponseException
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.ProfileRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.InMemorySessionManager
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.domain.session.StoredTokens
import dev.mobileidentitylab.domain.session.TokenStorage
import kotlin.time.TimeMark
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadProtectedProfileUseCaseTest {
    private val storage = TestTokenStorage()
    private val sessions = InMemorySessionManager(storage)
    private var profileRequests = 0
    private var refreshRequests = 0
    private var refreshRejected = false
    private val profile = ProfileResponse(profile = mapOf("displayName" to "Test user", "region" to "SE"))
    private val sessionRepository = object : SessionRepository {
        override suspend fun refreshSession(rotate: Boolean, expectedExpiry: TimeMark?): SessionSnapshot {
            refreshRequests += 1
            assertTrue(rotate)
            if (refreshRejected) {
                sessions.clear()
                throw ApiResponseException("Session expired", 401)
            }
            val snapshot = SessionSnapshot(authenticated = true, status = "authenticated")
            sessions.acceptSession(SessionResponse(authenticated = true, sessionStatus = "authenticated", accessToken = "rotated-access", refreshToken = "rotated-refresh"), TokenStorageMode.IN_MEMORY)
            return snapshot
        }

        override suspend fun getSession() = error("Unexpected session check")
        override suspend fun signOut() = error("Unexpected sign-out")
        override suspend fun restoreSession(rotate: Boolean) = error("Unexpected session restore")
        override suspend fun clearCredentials() = error("Unexpected credential clear")
        override suspend fun <T> withSessionAccess(action: suspend () -> T): T = action()
    }
    private val loadProfile = LoadProtectedProfileUseCase(
        repository = object : ProfileRepository {
            override suspend fun getProtectedProfile(): ProfileResponse {
                profileRequests += 1
                if (profileRequests == 1) throw ApiResponseException("Unauthorized", 401)
                assertEquals("rotated-access", storage.accessToken())
                return profile
            }
        },
        sessions = sessionRepository,
    )

    @Test
    fun `reactive refresh saves the rotated pair before retrying profile once`() = runBlocking {
        assertEquals(profile, loadProfile(RefreshStrategy.REACTIVE, rotate = true))
        assertEquals(2, profileRequests)
        assertEquals(1, refreshRequests)
        assertEquals("rotated-refresh", storage.refreshToken())
        assertTrue(sessions.state.value.authenticated)
    }

    @Test
    fun `rejected refresh clears credentials and skips the profile retry`() = runBlocking {
        sessions.acceptSession(
            SessionResponse(
                authenticated = true,
                sessionStatus = "authenticated",
                accessToken = "old-access",
                refreshToken = "old-refresh",
            ),
            TokenStorageMode.IN_MEMORY,
        )
        refreshRejected = true

        val error = runCatching { loadProfile(RefreshStrategy.REACTIVE, rotate = true) }.exceptionOrNull()
        assertEquals(401, (error as? ApiResponseException)?.statusCode)
        assertEquals(1, profileRequests)
        assertEquals(1, refreshRequests)
        assertNull(storage.accessToken())
        assertNull(storage.refreshToken())
        assertFalse(sessions.state.value.authenticated)
    }

    private class TestTokenStorage : TokenStorage {
        private var tokens: StoredTokens? = null

        override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) {
            tokens = StoredTokens(requireNotNull(accessToken), requireNotNull(refreshToken), mode)
        }

        override suspend fun clear() { tokens = null }
        override suspend fun selectMode(mode: TokenStorageMode) = Unit
        override suspend fun selectedMode() = TokenStorageMode.IN_MEMORY
        override suspend fun restore() = tokens
        override fun accessToken() = tokens?.accessToken
        override fun refreshToken() = tokens?.refreshToken
    }
}
