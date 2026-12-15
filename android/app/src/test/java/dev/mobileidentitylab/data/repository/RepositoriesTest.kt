package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.BackendAuthorizationInterceptor
import dev.mobileidentitylab.data.remote.RetrofitIdentityApiServiceFactory
import dev.mobileidentitylab.data.remote.dto.CredentialsRequest
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import dev.mobileidentitylab.domain.session.InMemoryTokenStorage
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

    @Before fun setUp() {
        server.start()
        val tokenStorage = InMemoryTokenStorage()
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
}
