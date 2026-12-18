package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.BackendAuthorizationInterceptor
import dev.mobileidentitylab.data.remote.BackendOrigin
import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.RetrofitIdentityApiServiceFactory
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.model.TokenStorageMode
import dev.mobileidentitylab.domain.session.InMemorySessionManager
import dev.mobileidentitylab.domain.session.LabGeneration
import dev.mobileidentitylab.domain.session.StoredTokens
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.usecase.SwitchBackendUseCase
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RepositoriesTest {
    private val server = MockWebServer()
    private lateinit var developerToolsRepository: DeveloperToolsRepositoryImpl
    private lateinit var authenticationRepository: AuthenticationRepositoryImpl
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var sessionRepository: SessionRepositoryImpl
    private lateinit var sessions: InMemorySessionManager
    private lateinit var tokenStorage: TestTokenStorage

    private var savedUrl: String? = null

    private fun createProvider(): IdentityApiProvider {
        val authorizationInterceptor = BackendAuthorizationInterceptor(tokenStorage, BackendOrigin())
        val client = OkHttpClient.Builder().addInterceptor(authorizationInterceptor).build()
        return IdentityApiProvider(
            RetrofitIdentityApiServiceFactory(client),
            authorizationInterceptor,
            server.url("/").toString(),
            savedUrl,
        ) { savedUrl = it }
    }

    @Before fun setUp() {
        server.start()
        tokenStorage = TestTokenStorage()
        runBlocking { tokenStorage.save("held-access", "held-refresh", TokenStorageMode.IN_MEMORY) }
        val apiProvider = createProvider()
        developerToolsRepository = DeveloperToolsRepositoryImpl(apiProvider)
        authenticationRepository = AuthenticationRepositoryImpl(apiProvider)
        accountRepository = AccountRepositoryImpl(apiProvider)
        sessions = InMemorySessionManager(tokenStorage)
        sessionRepository = SessionRepositoryImpl(apiProvider, tokenStorage, sessions)
    }

    @After fun tearDown() = server.shutdown()

    @Test fun `health check reads the status contract`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"status":"ok"}"""))
        assertEquals(BackendConnectionStatus.Available(200), developerToolsRepository.checkBackendConnection())
        assertEquals("/health", server.takeRequest().path)
        server.enqueue(MockResponse().setBody("""{"status":"ok","labControlsEnabled":true}"""))
        assertEquals(BackendConnectionStatus.Available(200, labControlsEnabled = true), developerToolsRepository.checkBackendConnection())
    }

    @Test fun `login parses the local identity response and posts the typed request`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Signed in","authenticated":true,"sessionStatus":"authenticated","accessToken":"test-access","refreshToken":"test-refresh","expiresInSeconds":900}"""))
        val response = authenticationRepository.login("learner@example.test", "test-password")
        assertFalse(response.simulated)
        assertTrue(response.authenticated)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login", request.path)
        assertTrue(request.body.readUtf8().contains("\"email\":\"learner@example.test\""))
        assertNull(request.getHeader("Authorization"))
    }

    @Test fun `session repository clears held credentials when refresh is rejected`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Refresh token is invalid"}"""))
        val error = org.junit.Assert.assertThrows(ApiResponseException::class.java) {
            runBlocking { sessionRepository.refreshSession(rotate = true) }
        }
        assertEquals(401, error.statusCode)
        assertNull(tokenStorage.refreshToken())
        assertEquals("/api/v1/session/refresh", server.takeRequest().path)
    }

    @Test fun `account repository sends domain input and returns the demo code`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"demoCode":"123456"}"""))

        assertEquals("123456", accountRepository.startAccountRecovery("learner@example.test"))
        val request = server.takeRequest()
        assertEquals("/api/v1/account-recovery", request.path)
        assertEquals("""{"email":"learner@example.test"}""", request.body.readUtf8())
    }

    @Test fun `email changes use the account routes for request and confirmation`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":false,"demoCode":"123456"}"""))
        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Confirmed","email":"new@example.test","accountId":"owner"}"""))

        val code = checkNotNull(accountRepository.requestEmailChange("new@example.test"))
        val change = server.takeRequest()
        assertEquals("/api/v1/email/change", change.path)
        assertEquals("""{"newEmail":"new@example.test"}""", change.body.readUtf8())
        assertEquals("Confirmed", accountRepository.verifyEmail(code).message)
        val confirmation = server.takeRequest()
        assertEquals("/api/v1/email/verify", confirmation.path)
        assertTrue(confirmation.body.readUtf8() == """{"code":"123456"}""")
    }

    @Test fun `restoration refreshes an anonymous session and accepts the refreshed pair`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"sessionStatus":"anonymous"}"""))
        server.enqueue(MockResponse().setBody(
            """{"sessionStatus":"authenticated","authenticated":true,"accessToken":"new-access","refreshToken":"new-refresh"}""",
        ))

        sessionRepository.restoreSession(rotate = false)

        assertTrue(sessions.state.value.authenticated)
        assertEquals("new-refresh", tokenStorage.refreshToken())
        assertEquals("/api/v1/session", server.takeRequest().path)
        val request = server.takeRequest()
        assertEquals("/api/v1/session/refresh", request.path)
        assertEquals("""{"rotateRefreshToken":false,"refreshToken":"held-refresh"}""", request.body.readUtf8())
    }

    @Test fun `restoration clears rejected credentials but preserves them on a transient error`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"message":"Try again"}"""))
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Unauthorized"}"""))

        val failure = runCatching { sessionRepository.restoreSession(rotate = true) }.exceptionOrNull()
        assertEquals(503, (failure as? ApiResponseException)?.statusCode)
        assertEquals("held-refresh", tokenStorage.refreshToken())

        sessionRepository.restoreSession(rotate = true)
        assertNull(tokenStorage.refreshToken())
        assertFalse(sessions.state.value.authenticated)
    }

    @Test fun `restart restores the last activated HTTPS backend and ignores invalid edits`() = runBlocking {
        val switch = SwitchBackendUseCase(developerToolsRepository, sessions, LabGeneration(), sessionRepository)
        val url = "https://backend.example.test:8443"
        switch("$url/")
        assertTrue(runCatching { switch("http://invalid.example.test") }.isFailure)
        assertEquals(url, createProvider().backendUrl)
        savedUrl = "http://invalid.example.test"
        assertEquals(server.url("/").toString().trimEnd('/'), createProvider().backendUrl)
    }

    @Test fun `invalid backend leaves the active configuration and credentials untouched`() = runBlocking {
        sessions.acceptSession(SessionResponse(authenticated = true), TokenStorageMode.IN_MEMORY)
        val lab = LabGeneration()
        val switch = SwitchBackendUseCase(developerToolsRepository, sessions, lab, sessionRepository)
        val initialUrl = developerToolsRepository.backendUrl

        val failure = runCatching { switch("https://") }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals(initialUrl, developerToolsRepository.backendUrl)
        assertTrue(sessions.state.value.authenticated)
        assertEquals("held-refresh", tokenStorage.refreshToken())
        assertEquals(0L, lab.state.value)
        server.enqueue(MockResponse().setBody("""{"status":"ok"}"""))
        assertEquals(BackendConnectionStatus.Available(200), developerToolsRepository.checkBackendConnection())
    }

    @Test fun `valid backend change clears credentials and the same URL is a no-op`() = runBlocking {
        sessions.acceptSession(SessionResponse(authenticated = true), TokenStorageMode.IN_MEMORY)
        val lab = LabGeneration()
        val switch = SwitchBackendUseCase(developerToolsRepository, sessions, lab, sessionRepository)

        assertEquals("https://backend.example.test", switch("https://backend.example.test/"))
        assertEquals("https://backend.example.test", developerToolsRepository.backendUrl)
        assertNull(tokenStorage.accessToken())
        assertFalse(sessions.state.value.authenticated)
        assertEquals(1L, lab.state.value)

        tokenStorage.save("new-access", "new-refresh", TokenStorageMode.IN_MEMORY)
        switch("https://backend.example.test")
        assertEquals("new-access", tokenStorage.accessToken())
        assertEquals(1L, lab.state.value)
    }

    @Test fun `an in-flight refresh cannot restore credentials after sign-out`() = runBlocking {
        val finishRefresh = CountDownLatch(1)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path) {
                "/api/v1/session/refresh" -> {
                    check(finishRefresh.await(5, TimeUnit.SECONDS))
                    MockResponse().setBody(
                        """{"sessionStatus":"authenticated","authenticated":true,"accessToken":"new-access","refreshToken":"new-refresh"}""",
                    )
                }
                "/api/v1/session/logout" -> MockResponse().setBody("""{"sessionStatus":"anonymous"}""")
                else -> MockResponse().setResponseCode(404)
            }
        }

        val refresh = async(start = CoroutineStart.UNDISPATCHED) { sessionRepository.refreshSession(rotate = true) }
        val signOut = try {
            assertEquals("/api/v1/session/refresh", server.takeRequest(5, TimeUnit.SECONDS)?.path)
            async(start = CoroutineStart.UNDISPATCHED) { sessionRepository.signOut() }.also {
                assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
            }
        } finally {
            finishRefresh.countDown()
        }
        refresh.await()
        signOut.await()

        assertEquals("/api/v1/session/logout", server.takeRequest(5, TimeUnit.SECONDS)?.path)
        assertFalse(sessions.state.value.authenticated)
        assertNull(tokenStorage.accessToken())
        assertNull(tokenStorage.refreshToken())
    }

    @Test fun `a scheduled refresh skips a cleared session`() = runBlocking {
        val session = sessions.acceptSession(
            SessionResponse(authenticated = true, expiresInSeconds = 600),
            TokenStorageMode.IN_MEMORY,
        )
        val expiry = checkNotNull(session.expiresAt)
        sessionRepository.clearCredentials()

        val result = sessionRepository.refreshSession(rotate = true, expectedExpiry = expiry)

        assertFalse(result.authenticated)
        assertEquals(0, server.requestCount)
    }

    @Test fun `sign-out still clears credentials when the server is unavailable`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"message":"Try again"}"""))

        val failure = runCatching { sessionRepository.signOut() }.exceptionOrNull()

        assertEquals(503, (failure as? ApiResponseException)?.statusCode)
        assertNull(tokenStorage.accessToken())
        assertNull(tokenStorage.refreshToken())
    }

    @Test fun `passkey options preserve library JSON and registration verification uses ceremony contract`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Options","ceremonyId":"ceremony-1","optionsJson":"{\"challenge\":\"challenge-value\"}"}"""))
        val options = authenticationRepository.getPasskeyRegistrationOptions()
        assertEquals("ceremony-1", options.ceremonyId)
        assertTrue(options.optionsJson.contains("challenge-value"))
        assertEquals("/api/v1/passkeys/registration/options", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Passkey registered","userId":"learner@example.test"}"""))
        authenticationRepository.verifyPasskeyRegistration("ceremony-1", "{\"id\":\"credential\"}")
        val request = server.takeRequest()
        assertEquals("/api/v1/passkeys/registration/verify", request.path)
        val requestBody = request.body.readUtf8()
        assertTrue(requestBody.contains("\"ceremonyId\":\"ceremony-1\""))
        assertTrue(requestBody.contains("\"credentialJson\":\"{\\\"id\\\":\\\"credential\\\"}\""))
    }

    @Test fun `federated provider endpoints send only the provider token in typed requests`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Nonce","nonce":"one-time-nonce"}"""))
        assertEquals("one-time-nonce", authenticationRepository.createGoogleNonce())
        assertEquals("/api/v1/providers/google/nonce", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"simulated":false,"authenticated":true,"message":"Google session"}"""))
        authenticationRepository.signInWithGoogle("provider-id-token")
        val googleRequest = server.takeRequest()
        assertEquals("/api/v1/providers/google/sign-in", googleRequest.path)
        assertTrue(googleRequest.body.readUtf8().contains("\"idToken\":\"provider-id-token\""))

        server.enqueue(MockResponse().setBody("""{"simulated":false,"authenticated":true,"message":"Facebook session"}"""))
        authenticationRepository.signInWithFacebook("provider-access-token")
        val facebookRequest = server.takeRequest()
        assertEquals("/api/v1/providers/facebook/sign-in", facebookRequest.path)
        assertTrue(facebookRequest.body.readUtf8().contains("\"accessToken\":\"provider-access-token\""))

        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Nonce","nonce":"oidc-nonce"}"""))
        assertEquals("oidc-nonce", authenticationRepository.createOidcNonce())
        assertEquals("/api/v1/providers/oidc/nonce", server.takeRequest().path)
        server.enqueue(MockResponse().setBody("""{"simulated":false,"authenticated":true,"message":"OIDC session"}"""))
        authenticationRepository.signInWithOidc("oidc-id-token")
        val oidcRequest = server.takeRequest()
        assertEquals("/api/v1/providers/oidc/sign-in", oidcRequest.path)
        assertTrue(oidcRequest.body.readUtf8().contains("\"idToken\":\"oidc-id-token\""))
    }

    @Test fun `temporary refresh server error preserves locally held token`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"message":"Try again"}"""))
        val error = org.junit.Assert.assertThrows(ApiResponseException::class.java) {
            runBlocking { sessionRepository.refreshSession(rotate = true) }
        }
        assertEquals(503, error.statusCode)
        assertEquals("held-refresh", tokenStorage.refreshToken())
    }
}

private class TestTokenStorage : TokenStorage {
    private var tokens: StoredTokens? = null
    private var selected = TokenStorageMode.IN_MEMORY
    override suspend fun save(accessToken: String?, refreshToken: String?, mode: TokenStorageMode) {
        tokens = StoredTokens(requireNotNull(accessToken), requireNotNull(refreshToken), mode)
    }
    override suspend fun clear() { tokens = null }
    override suspend fun selectMode(mode: TokenStorageMode) { selected = mode }
    override suspend fun selectedMode() = selected
    override suspend fun restore() = tokens
    override fun accessToken() = tokens?.accessToken
    override fun refreshToken() = tokens?.refreshToken
}
