package dev.mobileidentitylab.data.repository

import dev.mobileidentitylab.data.remote.IdentityApiProvider
import dev.mobileidentitylab.data.remote.RetrofitIdentityApiServiceFactory
import dev.mobileidentitylab.data.remote.dto.CredentialsRequest
import dev.mobileidentitylab.domain.model.BackendConnectionStatus
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RepositoriesTest {
    private val server = MockWebServer()
    private lateinit var developerToolsRepository: DeveloperToolsRepositoryImpl
    private lateinit var authenticationRepository: AuthenticationRepositoryImpl

    @Before fun setUp() {
        server.start()
        val apiProvider = IdentityApiProvider(RetrofitIdentityApiServiceFactory(OkHttpClient()), server.url("/").toString())
        developerToolsRepository = DeveloperToolsRepositoryImpl(apiProvider)
        authenticationRepository = AuthenticationRepositoryImpl(apiProvider)
    }

    @After fun tearDown() = server.shutdown()

    @Test fun `health check reads the status contract`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"status":"ok"}"""))
        assertEquals(BackendConnectionStatus.Available(200), developerToolsRepository.checkBackendConnection())
        assertEquals("/health", server.takeRequest().path)
    }

    @Test fun `login posts its named request to its endpoint`() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"simulated":true,"message":"Simulated login succeeded","authenticated":true,"sessionStatus":"authenticated"}"""))
        val response = authenticationRepository.login(CredentialsRequest("learner@example.test", "test-password"))
        assertTrue(response.simulated)
        assertTrue(response.authenticated)
        val request = server.takeRequest()
        assertEquals("/api/v1/auth/login", request.path)
        assertTrue(request.body.readUtf8().contains("\"email\":\"learner@example.test\""))
    }
}
