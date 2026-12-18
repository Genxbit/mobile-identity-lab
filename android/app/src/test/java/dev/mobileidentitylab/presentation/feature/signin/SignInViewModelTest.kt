package dev.mobileidentitylab.presentation.feature.signin

import android.app.Activity
import android.content.Intent
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.FacebookCredentialProvider
import dev.mobileidentitylab.domain.auth.GoogleCredentialProvider
import dev.mobileidentitylab.domain.auth.PasskeyAuthenticator
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.domain.session.InMemorySessionManager
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.usecase.FacebookSignInUseCase
import dev.mobileidentitylab.domain.usecase.GoogleSignInUseCase
import dev.mobileidentitylab.domain.usecase.PasskeyAuthenticationUseCase
import dev.mobileidentitylab.domain.usecase.SignInUseCase
import java.lang.reflect.Proxy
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
class SignInViewModelTest {
    private var request: Pair<String, String>? = null
    private var operation: String? = null
    private val repository = Proxy.newProxyInstance(
        AuthenticationRepository::class.java.classLoader,
        arrayOf(AuthenticationRepository::class.java),
    ) { _, method, args ->
        val name = method.name
        if (name == "createOidcNonce") return@newProxyInstance "test-nonce"
        check(name == "login" || name == "register" || name == "signInWithOidc")
        operation = method.name
        if (name == "login" || name == "register") request = (args[0] as String) to (args[1] as String)
        if (name == "register") {
            SessionResponse(sessionStatus = "email_verification_required")
        } else {
            SessionResponse(authenticated = true, sessionStatus = "authenticated", expiresInSeconds = 600)
        }
    } as AuthenticationRepository

    private val storage = object : TokenStorage {
        override suspend fun selectedMode() = TokenStorageMode.IN_MEMORY
        override suspend fun selectMode(mode: TokenStorageMode) = Unit
        override suspend fun clear() = Unit
        override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) = Unit
        override suspend fun restore() = null
        override fun accessToken() = null
        override fun refreshToken() = null
    }
    private val sessions = InMemorySessionManager(storage)
    private val signIn = SignInUseCase(
        repository,
        GoogleSignInUseCase(repository, object : GoogleCredentialProvider {
            override suspend fun getIdToken(activity: Activity, nonce: String) = error("Unexpected Google sign-in")
        }),
        FacebookSignInUseCase(repository, object : FacebookCredentialProvider {
            override suspend fun getAccessToken(activity: Activity) = error("Unexpected Facebook sign-in")
            override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) = false
        }),
        PasskeyAuthenticationUseCase(repository, object : PasskeyAuthenticator {
            override suspend fun create(activity: Activity, optionsJson: String) = error("Unexpected registration")
            override suspend fun get(activity: Activity, optionsJson: String) = error("Unexpected passkey sign-in")
        }),
        sessions,
        storage,
    )
    private val viewModel = SignInViewModel(signIn)

    @Before
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `sign-in trims email and preserves the exact password before establishing a session`() = runTest {
        viewModel.editEmail("  learner@example.test  ")
        viewModel.signInWithEmail("  test-password  ")
        assertEquals(SignInAction.SignIn, viewModel.uiState.value.loadingAction)
        viewModel.register("test-password")
        assertEquals(SignInAction.SignIn, viewModel.uiState.value.loadingAction)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.loadingAction)
        assertEquals("login", operation)
        assertEquals("learner@example.test" to "  test-password  ", request)
        assertTrue(sessions.state.value.authenticated)
        assertTrue(sessions.state.value.expiresAt?.hasPassedNow() == false)
        assertFalse(viewModel.uiState.value.showRequiredFields)
    }

    @Test
    fun `registration uses the registration endpoint and publishes the pending session`() = runTest {
        viewModel.editEmail("learner@example.test")
        viewModel.register("test-password")
        assertEquals(SignInAction.Register, viewModel.uiState.value.loadingAction)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.loadingAction)
        assertEquals("register", operation)
        assertEquals("email_verification_required", sessions.state.value.status)
    }

    @Test
    fun `restored passkey route only starts sign-in when the RP is configured`() = runTest {
        val passkey = SignInViewModel(signIn, AuthenticationMethod.PASSKEY)
        passkey.startProviderSignIn(Activity())
        val expected = if (BuildConfig.PASSKEY_CONFIGURED) SignInAction.ProviderSignIn else null
        assertEquals(expected, passkey.uiState.value.loadingAction)
    }

    @Test
    fun `unconfigured providers cannot launch from restored routes`() = runTest {
        for (method in listOf(AuthenticationMethod.GOOGLE, AuthenticationMethod.FACEBOOK, AuthenticationMethod.OIDC_PKCE)) {
            val provider = SignInViewModel(signIn, method, configured = false)
            provider.startProviderSignIn(Activity())
            assertNull(provider.uiState.value.loadingAction)
            advanceUntilIdle()
            assertNull(provider.uiState.value.pendingOidcNonce)
        }
    }

    @Test
    fun `OIDC uses provider loading for both nonce request and sign-in completion`() = runTest {
        val oidc = SignInViewModel(signIn, AuthenticationMethod.OIDC_PKCE, configured = true)

        oidc.startProviderSignIn(Activity())
        assertEquals(SignInAction.ProviderSignIn, oidc.uiState.value.loadingAction)
        advanceUntilIdle()
        assertEquals("test-nonce", oidc.uiState.value.pendingOidcNonce)
        assertNull(oidc.uiState.value.loadingAction)

        oidc.onOidcLaunchStarted()
        oidc.completeOidcAuthorization("test-id-token")
        assertEquals(SignInAction.ProviderSignIn, oidc.uiState.value.loadingAction)
        advanceUntilIdle()
        assertNull(oidc.uiState.value.loadingAction)
        assertEquals("signInWithOidc", operation)
        assertTrue(sessions.state.value.authenticated)
    }

    @Test
    fun `blank credentials set the form error without submitting`() = runTest {
        viewModel.editEmail("  ")
        viewModel.signInWithEmail("test-password")
        advanceUntilIdle()

        assertNull(request)
        assertTrue(viewModel.uiState.value.showRequiredFields)
    }
}
