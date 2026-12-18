package dev.mobileidentitylab.presentation.feature.tools

import androidx.lifecycle.viewModelScope
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.domain.session.LabGeneration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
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
class DeveloperToolsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `switching backends hides cached health results and disregards a late response`() = runTest {
        val lab = LabGeneration()
        val repository = TestDeveloperToolsRepository()
        val viewModel = DeveloperToolsViewModel(repository, lab)
        try {
            val oldStatus = BackendConnectionStatus.Available(200)
            repository.response.complete(oldStatus)
            viewModel.checkBackend()
            runCurrent()
            assertEquals(oldStatus, viewModel.uiState.value.backendStatus)

            val oldRequest = CompletableDeferred<BackendConnectionStatus>()
            repository.response = oldRequest
            viewModel.checkBackend()
            runCurrent()

            repository.backendUrl = "https://new.example.test"
            lab.advance()
            runCurrent()
            assertNull(viewModel.uiState.value.backendStatus)

            val newStatus = BackendConnectionStatus.Available(200, labControlsEnabled = true)
            repository.response = CompletableDeferred<BackendConnectionStatus>(newStatus)
            viewModel.checkBackend()
            runCurrent()
            oldRequest.complete(BackendConnectionStatus.Unavailable("stale"))
            runCurrent()

            assertEquals(newStatus, viewModel.uiState.value.backendStatus)
            assertNull(viewModel.uiState.value.error)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    private class TestDeveloperToolsRepository : DeveloperToolsRepository {
        override var backendUrl = "https://old.example.test"
        var response = CompletableDeferred<BackendConnectionStatus>()

        override suspend fun checkBackendConnection() = response.await()
        override fun prepareBackend(baseUrl: String) = error("Unexpected backend switch")
        override suspend fun expireSession() = error("Unexpected expiry")
        override suspend fun revokeSession() = error("Unexpected revocation")
        override suspend fun resetLab() = error("Unexpected reset")
    }
}
