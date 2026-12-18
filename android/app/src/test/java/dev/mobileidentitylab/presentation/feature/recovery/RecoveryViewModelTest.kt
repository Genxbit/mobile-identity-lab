package dev.mobileidentitylab.presentation.feature.recovery

import dev.mobileidentitylab.R
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.data.repository.ApiResponseException
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.domain.usecase.CompleteAccountRecoveryUseCase
import dev.mobileidentitylab.presentation.components.UiText
import kotlin.time.TimeMark
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecoveryViewModelTest {
    private val repository = TestAccountRepository()
    private val sessions = object : SessionManager {
        override val state = MutableStateFlow(SessionSnapshot(
            status = "authenticated", authenticated = true, userId = "learner@example.test",
        ))
        override suspend fun acceptSession(response: SessionResponse, mode: TokenStorageMode, expiresAt: TimeMark?) = error("Unexpected session")
        override fun updateEmail(accountId: String, email: String) = Unit
        override fun updateMfaStatus(userId: String?, enabled: Boolean) = Unit
        override suspend fun endSession(status: String, message: String) = error("Unexpected session end")
        override suspend fun clear() { state.value = SessionSnapshot() }
    }
    private val sessionRepository = object : SessionRepository {
        override suspend fun getSession() = SessionResponse(authenticated = false)
        override suspend fun refreshSession(rotate: Boolean, expectedExpiry: TimeMark?) = error("Unexpected session refresh")
        override suspend fun signOut() = error("Unexpected sign-out")
        override suspend fun restoreSession(rotate: Boolean) = error("Unexpected session restore")
        override suspend fun clearCredentials() = error("Unexpected credential clear")
        override suspend fun <T> withSessionAccess(action: suspend () -> T): T = action()
    }
    private val viewModel = RecoveryViewModel(
        repository,
        CompleteAccountRecoveryUseCase(repository, sessionRepository, sessions),
    )

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `recovery checks code length and counts password code points without trimming`() {
        assertFalse(canCompleteRecovery("12345", "a".repeat(15)))
        assertFalse(canCompleteRecovery("123456", "a".repeat(14)))
        assertEquals(true, canCompleteRecovery("123456", " " + "a".repeat(14)))
        assertEquals(true, canCompleteRecovery("123456", "🔑".repeat(128)))
        assertFalse(canCompleteRecovery("123456", "a".repeat(129)))
    }

    @Test
    fun `failed request stays on email step and clears the previous demo code`() = runTest {
        viewModel.start("first@example.test")
        advanceUntilIdle()
        assertEquals("123456", viewModel.uiState.value.demoCode)

        repository.startResult = Result.failure(ApiResponseException("Try again", 503))
        viewModel.start("another@example.test")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(UiText.Plain("Try again"), state.error)
        assertNull(state.requestedEmail)
        assertNull(state.demoCode)
        assertNull(state.operation)
    }

    @Test
    fun `accepted request without an exposed code permits confirmation`() = runTest {
        repository.startResult = Result.success(null)
        val email = "learner@example.test"
        viewModel.start(email)
        advanceUntilIdle()
        assertEquals(email, viewModel.uiState.value.requestedEmail)
        assertNull(viewModel.uiState.value.demoCode)
        assertNull(viewModel.uiState.value.error)

        viewModel.complete(" 123456 ", "  test-password  ")
        advanceUntilIdle()

        assertEquals(Triple(email, "123456", "  test-password  "), repository.completedRequest)
        assertFalse(sessions.state.value.authenticated)
        assertEquals("Recovery response", viewModel.uiState.value.completionMessage)
        assertNull(viewModel.uiState.value.demoCode)
        assertNull(viewModel.uiState.value.operation)
    }

    @Test
    fun `unexpected failure shows the fallback but cancellation clears it without a dialog`() = runTest {
        repository.startResult = Result.failure(IllegalStateException("Internal failure"))
        viewModel.start("learner@example.test")
        advanceUntilIdle()

        assertEquals(UiText.Resource(R.string.operation_failed_dialog_message), viewModel.uiState.value.error)

        repository.startResult = Result.failure(CancellationException())
        viewModel.start("learner@example.test")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.operation)
    }

    private class TestAccountRepository : AccountRepository {
        var startResult = Result.success<String?>("123456")
        var completedRequest: Triple<String, String, String>? = null

        override suspend fun startAccountRecovery(email: String) = startResult.getOrThrow()

        override suspend fun completeAccountRecovery(email: String, code: String, newPassword: String): String {
            completedRequest = Triple(email, code, newPassword)
            return "Recovery response"
        }

        override suspend fun enrollMfa() = error("Unexpected MFA enrollment")
        override suspend fun confirmMfaEnrollment(code: String) = error("Unexpected MFA confirmation")
        override suspend fun verifyMfa(challengeId: String, code: String) = error("Unexpected MFA verification")
        override suspend fun verifyEmail(code: String?) = error("Unexpected email verification")
        override suspend fun requestEmailChange(newEmail: String) = error("Unexpected email change")
        override suspend fun simulateAgeAssuranceScenario(scenario: String) = error("Unexpected age assurance")
    }
}
