package dev.mobileidentitylab.presentation.feature.tools

import androidx.lifecycle.viewModelScope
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeveloperToolsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `switching backends hides cached capabilities and disregards a late response`() = runTest {
        val lab = LabGeneration()
        val repository = TestDeveloperToolsRepository()
        val viewModel = DeveloperToolsViewModel(repository, lab)
        try {
            val oldFeatures = mapOf("old-feature" to "enabled")
            repository.response.complete(oldFeatures)
            viewModel.loadCapabilities()
            runCurrent()
            assertEquals(oldFeatures, viewModel.uiState.value.features)

            val oldRequest = CompletableDeferred<Map<String, String>>()
            repository.response = oldRequest
            viewModel.loadCapabilities()
            runCurrent()

            repository.backendUrl = "https://new.example.test"
            lab.advance()
            runCurrent()
            assertTrue(viewModel.uiState.value.features.isEmpty())

            val newFeatures = mapOf("new-feature" to "enabled")
            repository.response = CompletableDeferred(newFeatures)
            viewModel.loadCapabilities()
            runCurrent()
            oldRequest.complete(mapOf("stale-feature" to "enabled"))
            runCurrent()

            assertEquals(newFeatures, viewModel.uiState.value.features)
            assertNull(viewModel.uiState.value.error)
        } finally {
            viewModel.viewModelScope.cancel()
        }
    }

    private class TestDeveloperToolsRepository : DeveloperToolsRepository {
        override var backendUrl = "https://old.example.test"
        var response = CompletableDeferred<Map<String, String>>()

        override suspend fun getCapabilities() = response.await()
        override suspend fun checkBackendConnection() = error("Unexpected health check")
        override fun prepareBackend(baseUrl: String) = error("Unexpected backend switch")
        override suspend fun expireSession() = error("Unexpected expiry")
        override suspend fun revokeSession() = error("Unexpected revocation")
        override suspend fun resetLab() = error("Unexpected reset")
    }
}
