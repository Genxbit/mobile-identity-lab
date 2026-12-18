package dev.mobileidentitylab.domain.usecase

import android.app.Activity
import dev.mobileidentitylab.data.remote.dto.SessionResponse
import dev.mobileidentitylab.domain.auth.GoogleCredentialProvider
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSignInUseCaseTest {
    @Test fun `provider token is passed to the typed Google operation without an email claim`() = runBlocking {
        var received: String? = null
        val repository = Proxy.newProxyInstance(
            AuthenticationRepository::class.java.classLoader,
            arrayOf(AuthenticationRepository::class.java),
        ) { _, method, args ->
            when (method.name) {
                "createGoogleNonce" -> "demo-nonce"
                "signInWithGoogle" -> {
                    received = args[0] as String
                    SessionResponse(message = "simulated sign in", authenticated = true)
                }
                else -> error("Unexpected repository call: ${method.name}")
            }
        } as AuthenticationRepository
        val credentialProvider = object : GoogleCredentialProvider {
            override suspend fun getIdToken(activity: Activity, nonce: String) = "provider-issued-token"
        }

        val result = GoogleSignInUseCase(repository, credentialProvider)(Activity())

        assertTrue(result.authenticated)
        assertEquals("provider-issued-token", received)
    }
}
