package dev.mobileidentitylab.presentation.feature.profile

import dev.mobileidentitylab.data.remote.dto.ProfileResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.model.RefreshStrategy
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.ProfileRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.InMemorySessionManager
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.usecase.LoadProtectedProfileUseCase
import kotlin.time.TimeMark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `profile is reloaded after the same account signs out and signs in again`() = runTest {
        val storage = object : TokenStorage {
            override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) = Unit
            override suspend fun clear() = Unit
            override suspend fun selectMode(mode: TokenStorageMode) = Unit
            override suspend fun selectedMode() = TokenStorageMode.IN_MEMORY
            override suspend fun restore() = null
            override fun accessToken() = null
            override fun refreshToken() = null
        }
        val sessions = InMemorySessionManager(storage)
        val session = SessionResponse(authenticated = true, sessionStatus = "authenticated", userId = "learner@example.test")
        sessions.acceptSession(session, TokenStorageMode.IN_MEMORY)
        val sessionRepository = object : SessionRepository {
            override suspend fun refreshSession(rotate: Boolean, expectedExpiry: TimeMark?) = error("Unexpected session refresh")
            override suspend fun getSession() = error("Unexpected session check")
            override suspend fun signOut() = error("Unexpected sign-out request")
            override suspend fun restoreSession(rotate: Boolean) = error("Unexpected session restore")
            override suspend fun clearCredentials() = error("Unexpected credential clear")
            override suspend fun <T> withSessionAccess(action: suspend () -> T): T = action()
        }
        var requests = 0
        val repository = object : ProfileRepository {
            override suspend fun getProtectedProfile() = ProfileResponse(profile = mapOf("displayName" to "Profile ${++requests}"))
        }
        val viewModel = ProfileViewModel(
            LoadProtectedProfileUseCase(repository, sessionRepository),
            sessions,
            LabGeneration(),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        runCurrent()

        viewModel.load(RefreshStrategy.MANUAL, rotateRefreshToken = true)
        advanceUntilIdle()
        assertEquals("Profile 1", viewModel.uiState.value.details?.profile?.get("displayName"))

        sessions.clear()
        runCurrent()
        sessions.acceptSession(session, TokenStorageMode.IN_MEMORY)
        runCurrent()
        assertNull(viewModel.uiState.value.details)

        viewModel.load(RefreshStrategy.MANUAL, rotateRefreshToken = true)
        advanceUntilIdle()
        assertEquals("Profile 2", viewModel.uiState.value.details?.profile?.get("displayName"))
    }
}
