package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.GoogleSignInRequest
import dev.mobileidentitylab.data.remote.dto.NonceResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.PlatformAuthenticator
import dev.mobileidentitylab.domain.auth.PlatformAuthResult
import dev.mobileidentitylab.domain.model.AuthenticationMethod
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class GoogleSignInUseCaseTest {
    @Test fun `nonce and platform credential are passed to the named provider operation`() = runBlocking {
        var received: GoogleSignInRequest? = null
        val repository = Proxy.newProxyInstance(
            AuthenticationRepository::class.java.classLoader,
            arrayOf(AuthenticationRepository::class.java),
        ) { _, method, args ->
            when (method.name) {
                "createGoogleNonce" -> NonceResponse(nonce = "demo-nonce")
                "signInWithGoogle" -> {
                    received = args[0] as GoogleSignInRequest
                    SessionResponse(message = "simulated sign in", authenticated = true)
                }
                else -> error("Unexpected repository call: ${method.name}")
            }
        } as AuthenticationRepository
        val authenticator = object : PlatformAuthenticator {
            override suspend fun authenticate(method: AuthenticationMethod, email: String, challenge: String?) =
                PlatformAuthResult(true, mapOf("demo" to true), "simulated")
        }

        val result = GoogleSignInUseCase(repository, authenticator)("learner@example.test", true, false)

        assertTrue(result.authenticated)
        assertEquals("learner@example.test", received?.email)
        assertEquals("demo-nonce", received?.nonce)
        assertEquals(mapOf("demo" to true), received?.credential)
        assertTrue(received?.validateNonce == true)
    }
}
