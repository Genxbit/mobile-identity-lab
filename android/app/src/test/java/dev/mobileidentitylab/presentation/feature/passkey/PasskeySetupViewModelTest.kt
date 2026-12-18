package dev.mobileidentitylab.presentation.feature.passkey

import android.app.Activity
import dev.mobileidentitylab.data.remote.dto.PasskeyOptionsResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.PasskeyAuthenticator
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.domain.session.InMemorySessionManager
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.usecase.PasskeyRegistrationUseCase
import java.lang.reflect.Proxy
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PasskeySetupViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `registration is guarded and its result survives logout until the lab changes`() = runTest {
        val lab = LabGeneration()
        val sessions = InMemorySessionManager(object : TokenStorage {
            override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) = Unit
            override suspend fun clear() = Unit
            override suspend fun selectMode(mode: TokenStorageMode) = Unit
            override suspend fun selectedMode() = TokenStorageMode.IN_MEMORY
            override suspend fun restore() = null
            override fun accessToken() = null
            override fun refreshToken() = null
        })
        var registrations = 0
        val repository = Proxy.newProxyInstance(
            AuthenticationRepository::class.java.classLoader,
            arrayOf(AuthenticationRepository::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getPasskeyRegistrationOptions" -> PasskeyOptionsResponse(ceremonyId = "test", optionsJson = "{}")
                "verifyPasskeyRegistration" -> {
                    registrations += 1
                    Unit
                }
                else -> error("Unexpected authentication call: ${method.name}")
            }
        } as AuthenticationRepository
        val register = PasskeyRegistrationUseCase(repository, object : PasskeyAuthenticator {
            override suspend fun create(activity: Activity, optionsJson: String) = "{}"
            override suspend fun get(activity: Activity, optionsJson: String) = error("Unexpected authentication")
        })
        val viewModel = PasskeySetupViewModel(register, sessions, lab)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        runCurrent()

        viewModel.register(Activity())
        advanceUntilIdle()
        assertEquals(0, registrations)

        sessions.acceptSession(
            SessionResponse(authenticated = true, userId = "learner@example.test", sessionStatus = "authenticated"),
            TokenStorageMode.IN_MEMORY,
        )
        viewModel.register(Activity())
        viewModel.register(Activity())
        advanceUntilIdle()
        assertEquals(1, registrations)
        assertTrue(viewModel.uiState.value.registered)

        sessions.clear()
        runCurrent()
        assertTrue(viewModel.uiState.value.registered)
        assertFalse(viewModel.uiState.value.signedIn)

        lab.advance()
        runCurrent()
        assertFalse(viewModel.uiState.value.registered)
    }
}
