package dev.mobileidentitylab.presentation.feature.mfa

import dev.mobileidentitylab.data.remote.dto.MfaSetupResponse
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.session.SessionManager
import dev.mobileidentitylab.domain.session.SessionSnapshot
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.usecase.MfaUseCase
import java.lang.reflect.Proxy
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MfaViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun setupIsRequestedOnceUntilExplicitRestartAndClearedOnLogout() = runTest {
        val session = MutableStateFlow(SessionSnapshot())
        val sessions = fake<SessionManager> { check(it == "getState"); session }
        var requests = 0
        val accounts = fake<AccountRepository> {
            check(it == "enrollMfa")
            requests++
            MfaSetupResponse(secret = "sample")
        }
        val storage = fake<TokenStorage> { error("Unexpected storage access") }
        val model = MfaViewModel(accounts, MfaUseCase(accounts, sessions, storage), sessions)
        model.prepareEnrollment()
        val signedIn = SessionSnapshot(authenticated = true, accountId = "test")
        session.value = signedIn.copy(mfaEnabled = true)
        model.prepareEnrollment()
        advanceUntilIdle()
        assertEquals(0, requests)
        session.value = signedIn
        model.prepareEnrollment()
        model.prepareEnrollment()
        advanceUntilIdle()
        model.prepareEnrollment()
        advanceUntilIdle()
        assertEquals(1, requests)
        assertTrue(model.uiState.value.setupSecret != null)
        model.enroll()
        advanceUntilIdle()
        assertEquals(2, requests)
        session.value = SessionSnapshot()
        advanceUntilIdle()
        session.value = signedIn
        advanceUntilIdle()
        assertNull(model.uiState.value.setupSecret)
    }

    @Test
    fun onlyMatchingTotpUrisCanBeShown() {
        val uri = "otpauth://totp/Lab:test?period=30&secret=SAMPLE&digits=6"
        assertTrue(validSetupUri(uri, "SAMPLE"))
        assertFalse(validSetupUri(uri, "OTHER"))
        assertFalse(validSetupUri(uri.replace("totp", "hotp"), "SAMPLE"))
        assertFalse(validSetupUri("$uri&secret=SAMPLE", "SAMPLE"))
        assertFalse(validSetupUri("invalid uri", "SAMPLE"))
    }

    private inline fun <reified T> fake(crossinline invoke: (String) -> Any): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            invoke(method.name)
        } as T
}
