package dev.mobileidentitylab.domain.usecase

import dev.mobileidentitylab.data.remote.dto.GoogleSignInRequest
import dev.mobileidentitylab.data.remote.dto.NonceResponse
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import android.app.Activity
import dev.mobileidentitylab.domain.auth.GoogleCredentialProvider
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class GoogleSignInUseCaseTest {
    @Test fun `provider token is passed to the typed Google operation without an email claim`() = runBlocking {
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
        val credentialProvider = object : GoogleCredentialProvider {
            override suspend fun getIdToken(activity: Activity, nonce: String) = "provider-issued-token"
        }

        val result = GoogleSignInUseCase(repository, credentialProvider)(Activity(), false)

        assertTrue(result.authenticated)
        assertEquals("provider-issued-token", received?.idToken)
    }
}
