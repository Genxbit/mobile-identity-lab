package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.BackendAuthorizationInterceptor
import dev.mobileidentitylab.data.remote.RetrofitIdentityApiServiceFactory
import dev.mobileidentitylab.data.remote.dto.CredentialsRequest
import dev.mobileidentitylab.data.remote.dto.PasskeyVerificationRequest
import dev.mobileidentitylab.data.remote.dto.GoogleSignInRequest
import dev.mobileidentitylab.data.remote.dto.FacebookSignInRequest
import dev.mobileidentitylab.data.remote.dto.OidcSignInRequest
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.session.StoredTokens
import dev.mobileidentitylab.domain.model.TokenStorageMode
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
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
    private lateinit var sessionRepository: SessionRepositoryImpl
    private lateinit var tokenStorage: TestTokenStorage

    @Before fun setUp() {
        server.start()
        tokenStorage = TestTokenStorage()
        runBlocking { tokenStorage.save("held-access", "held-refresh", TokenStorageMode.IN_MEMORY) }
        val authorizationInterceptor = BackendAuthorizationInterceptor(tokenStorage)
        val client = OkHttpClient.Builder().addInterceptor(authorizationInterceptor).build()
        val apiProvider = IdentityApiProvider(
            RetrofitIdentityApiServiceFactory(client),
            authorizationInterceptor,
            server.url("/").toString(),
        )
        developerToolsRepository = DeveloperToolsRepositoryImpl(apiProvider)
        authenticationRepository = AuthenticationRepositoryImpl(apiProvider)
        sessionRepository = SessionRepositoryImpl(apiProvider, tokenStorage)
    }

    @After fun tearDown() = server.shutdown()

    @Test fun `health check reads the status contract`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"status":"ok"}"""))
        assertEquals(BackendConnectionStatus.Available(200), developerToolsRepository.checkBackendConnection())
        assertEquals("/health", server.takeRequest().path)
    }

    @Test fun `login parses the local identity response and posts the typed request`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Signed in","authenticated":true,"sessionStatus":"authenticated","accessToken":"test-access","refreshToken":"test-refresh","expiresInSeconds":900}"""))
        val response = authenticationRepository.login(CredentialsRequest("learner@example.test", "test-password"))
        assertFalse(response.simulated)
        assertTrue(response.authenticated)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login", request.path)
        assertTrue(request.body.readUtf8().contains("\"email\":\"learner@example.test\""))
        assertNull(request.getHeader("Authorization"))
    }

    @Test fun `session repository exposes invalid refresh as unauthorized for the session layer`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Refresh token is invalid"}"""))
        val error = org.junit.Assert.assertThrows(ApiResponseException::class.java) {
            runBlocking { sessionRepository.refreshSession(dev.mobileidentitylab.data.remote.dto.RefreshSessionRequest()) }
        }
        assertEquals(401, error.statusCode)
        assertEquals("held-refresh", tokenStorage.refreshToken())
        assertEquals("/api/v1/session/refresh", server.takeRequest().path)
    }

    @Test fun `passkey options preserve library JSON and registration verification uses ceremony contract`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Options","ceremonyId":"ceremony-1","optionsJson":"{\"challenge\":\"challenge-value\"}"}"""))
        val options = authenticationRepository.getPasskeyRegistrationOptions()
        assertFalse(options.simulated)
        assertEquals("ceremony-1", options.ceremonyId)
        assertTrue(options.optionsJson.contains("challenge-value"))
        assertEquals("/api/v1/passkeys/registration/options", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Passkey registered","userId":"learner@example.test"}"""))
        authenticationRepository.verifyPasskeyRegistration(PasskeyVerificationRequest("ceremony-1", "{\"id\":\"credential\"}"))
        val request = server.takeRequest()
        assertEquals("/api/v1/passkeys/registration/verify", request.path)
        val requestBody = request.body.readUtf8()
        assertTrue(requestBody.contains("\"ceremonyId\":\"ceremony-1\""))
        assertTrue(requestBody.contains("\"credentialJson\":\"{\\\"id\\\":\\\"credential\\\"}\""))
    }

    @Test fun `federated provider endpoints send only the provider token in typed requests`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Nonce","nonce":"one-time-nonce"}"""))
        assertEquals("one-time-nonce", authenticationRepository.createGoogleNonce().nonce)
        assertEquals("/api/v1/providers/google/nonce", server.takeRequest().path)

        server.enqueue(MockResponse().setBody("""{"simulated":false,"authenticated":true,"message":"Google session"}"""))
        authenticationRepository.signInWithGoogle(GoogleSignInRequest("provider-id-token"))
        val googleRequest = server.takeRequest()
        assertEquals("/api/v1/providers/google/sign-in", googleRequest.path)
        assertTrue(googleRequest.body.readUtf8().contains("\"idToken\":\"provider-id-token\""))

        server.enqueue(MockResponse().setBody("""{"simulated":false,"authenticated":true,"message":"Facebook session"}"""))
        authenticationRepository.signInWithFacebook(FacebookSignInRequest("provider-access-token"))
        val facebookRequest = server.takeRequest()
        assertEquals("/api/v1/providers/facebook/sign-in", facebookRequest.path)
        assertTrue(facebookRequest.body.readUtf8().contains("\"accessToken\":\"provider-access-token\""))

        server.enqueue(MockResponse().setBody("""{"simulated":false,"message":"Nonce","nonce":"oidc-nonce"}"""))
        assertEquals("oidc-nonce", authenticationRepository.createOidcNonce().nonce)
        assertEquals("/api/v1/providers/oidc/nonce", server.takeRequest().path)
        server.enqueue(MockResponse().setBody("""{"simulated":false,"authenticated":true,"message":"OIDC session"}"""))
        authenticationRepository.signInWithOidc(OidcSignInRequest("oidc-id-token"))
        val oidcRequest = server.takeRequest()
        assertEquals("/api/v1/providers/oidc/sign-in", oidcRequest.path)
        assertTrue(oidcRequest.body.readUtf8().contains("\"idToken\":\"oidc-id-token\""))
    }

    @Test fun `temporary refresh server error preserves locally held token`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"message":"Try again"}"""))
        val error = org.junit.Assert.assertThrows(ApiResponseException::class.java) {
            runBlocking { sessionRepository.refreshSession(dev.mobileidentitylab.data.remote.dto.RefreshSessionRequest()) }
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
