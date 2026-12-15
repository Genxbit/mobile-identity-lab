package dev.mobileidentitylab.server

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IdentityOperationContractTest {
    @Test
    fun `registration creates a session and profile is protected`() = testApplication {
        application { module(labControlsEnabled = true) }
        val registration = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"learner@example.test","password":"demo","requireMfa":false}""")
        }
        assertEquals(200, registration.status.value)
        assertTrue(registration.bodyAsText().contains("\"simulated\":true"))

        val profile = client.get("/api/v1/profile")
        assertEquals(200, profile.status.value)
        assertTrue(profile.bodyAsText().contains("learner@example.test"))
    }

    @Test
    fun `passkey options have webauthn shaped simulated fields`() = testApplication {
        application { module(labControlsEnabled = true) }
        val response = client.post("/api/v1/passkeys/registration/options") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"learner@example.test"}""")
        }
        val body = response.bodyAsText()
        assertEquals(200, response.status.value)
        assertTrue(body.contains("\"challenge\":"))
        assertTrue(body.contains("\"pubKeyCredParams\":"))
        assertTrue(body.contains("\"simulated\":true"))
    }

    @Test
    fun `lab controls are disabled unless explicitly enabled`() = testApplication {
        application { module(labControlsEnabled = false) }
        val response = client.post("/api/v1/lab/reset")
        assertEquals(404, response.status.value)
    }

    @Test
    fun `MFA requirement blocks protected profile until demo challenge passes`() = testApplication {
        application { module(labControlsEnabled = true) }
        client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"learner@example.test","requireMfa":true}""")
        }
        assertEquals(400, client.get("/api/v1/profile").status.value)
        client.post("/api/v1/mfa/enrollment") { contentType(ContentType.Application.Json); setBody("{}") }
        client.post("/api/v1/mfa/challenge") { contentType(ContentType.Application.Json); setBody("{}") }
        val verified = client.post("/api/v1/mfa/verify") {
            contentType(ContentType.Application.Json)
            setBody("""{"code":"123456"}""")
        }
        assertEquals(200, verified.status.value)
        assertEquals(200, client.get("/api/v1/profile").status.value)
    }

    @Test
    fun `refresh token rotation follows the request toggle`() = testApplication {
        application { module(labControlsEnabled = true) }
        val login = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"learner@example.test"}""")
        }.bodyAsText()
        val firstRefreshToken = Regex("\\\"refreshToken\\\":\\\"([^\\\"]+)\\\"").find(login)?.groupValues?.get(1)
        val kept = client.post("/api/v1/session/refresh") {
            contentType(ContentType.Application.Json)
            setBody("""{"rotateRefreshToken":false}""")
        }.bodyAsText()
        val keptRefreshToken = Regex("\\\"refreshToken\\\":\\\"([^\\\"]+)\\\"").find(kept)?.groupValues?.get(1)
        assertEquals(firstRefreshToken, keptRefreshToken)
        val rotated = client.post("/api/v1/session/refresh") {
            contentType(ContentType.Application.Json)
            setBody("""{"rotateRefreshToken":true}""")
        }.bodyAsText()
        val rotatedRefreshToken = Regex("\\\"refreshToken\\\":\\\"([^\\\"]+)\\\"").find(rotated)?.groupValues?.get(1)
        assertTrue(rotatedRefreshToken != firstRefreshToken)
    }
}
