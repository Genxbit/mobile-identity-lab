package dev.mobileidentitylab.presentation.feature.ageassurance

import androidx.lifecycle.SavedStateHandle
import dev.mobileidentitylab.data.repository.ApiResponseException
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.presentation.components.UiText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AgeAssuranceViewModelTest {
    private val accounts = FakeAccounts()
    private val savedState = SavedStateHandle()
    private val viewModel = AgeAssuranceViewModel(accounts, savedState)

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `selected scenario survives recreation and duplicate submits are ignored`() = runTest {
        assertEquals(AgeScenario.Adult, viewModel.uiState.value.scenario)
        viewModel.selectScenario(AgeScenario.Ages16To17)
        val restored = AgeAssuranceViewModel(accounts, savedState)
        assertEquals(AgeScenario.Ages16To17, restored.uiState.value.scenario)

        restored.runDemo()
        assertTrue(restored.uiState.value.running)
        restored.runDemo()
        restored.selectScenario(AgeScenario.Under13)
        advanceUntilIdle()

        assertEquals(listOf("16-17"), accounts.requests)
        assertEquals(AgeScenario.Ages16To17, restored.uiState.value.scenario)
        assertFalse(restored.uiState.value.running)
        assertEquals("Simulation completed", restored.uiState.value.resultMessage)
    }

    @Test
    fun `failed simulation reports the error and can be retried with the same scenario`() = runTest {
        accounts.response = Result.failure(ApiResponseException("Try again", 503))
        viewModel.selectScenario(AgeScenario.Unknown)
        viewModel.runDemo()
        advanceUntilIdle()

        assertEquals(UiText.Plain("Try again"), viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.running)

        accounts.response = Result.success("Simulation completed")
        viewModel.runDemo()
        advanceUntilIdle()

        assertEquals(List(2) { "unknown" }, accounts.requests)
        assertNull(viewModel.uiState.value.error)
    }

    private class FakeAccounts : AccountRepository {
        val requests = mutableListOf<String>()
        var response = Result.success("Simulation completed")

        override suspend fun simulateAgeAssuranceScenario(scenario: String): String {
            requests += scenario
            return response.getOrThrow()
        }

        override suspend fun enrollMfa() = error("Unexpected MFA enrollment")
        override suspend fun confirmMfaEnrollment(code: String) = error("Unexpected MFA confirmation")
        override suspend fun verifyMfa(challengeId: String, code: String) = error("Unexpected MFA verification")
        override suspend fun startAccountRecovery(email: String) = error("Unexpected recovery request")
        override suspend fun completeAccountRecovery(email: String, code: String, newPassword: String) = error("Unexpected recovery confirmation")
        override suspend fun verifyEmail(code: String?) = error("Unexpected email verification")
        override suspend fun requestEmailChange(newEmail: String) = error("Unexpected email change")
    }
}
