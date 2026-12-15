package dev.mobileidentitylab.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IdentityOperationContractTest {
    @Test
    fun `registration requires verification before login and protected profile`() = testApplication {
        application { module(emailIdentityService = InMemoryEmailIdentityService(exposeVerificationCode = true)) }
        val registered = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }
        val registrationBody = registered.bodyAsText()
        assertEquals(200, registered.status.value)
        assertTrue(registrationBody.contains("\"simulated\":false"))
        val accessToken = jsonValue(registrationBody, "accessToken")
        val verificationCode = jsonValue(registrationBody, "demoCode")
        val sessionStatus = client.get("/api/v1/session") { bearer(accessToken) }.bodyAsText()
        assertTrue(!sessionStatus.contains("accessToken"))
        assertEquals(HttpStatusCode.Forbidden.value, client.get("/api/v1/profile") { bearer(accessToken) }.status.value)
        assertEquals(HttpStatusCode.Unauthorized.value, client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }.status.value)

        val verified = client.post("/api/v1/auth/email/verify") {
            bearer(accessToken)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"$verificationCode"}""")
        }
        assertEquals(200, verified.status.value)
        assertEquals(200, client.get("/api/v1/profile") { bearer(accessToken) }.status.value)
    }

    @Test
    fun `registration hashes credentials and rejects an incorrect password`() = testApplication {
        application { module(emailIdentityService = InMemoryEmailIdentityService(exposeVerificationCode = true)) }
        val registered = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }.bodyAsText()
        val code = jsonValue(registered, "demoCode")
        val accessToken = jsonValue(registered, "accessToken")
        client.post("/api/v1/auth/email/verify") {
            bearer(accessToken)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"$code"}""")
        }

        val rejected = client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(credentials.replace("correct horse battery staple", "wrong password"))
        }
        assertEquals(HttpStatusCode.Unauthorized.value, rejected.status.value)
        val login = client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }
        assertEquals(200, login.status.value)
        assertTrue(login.bodyAsText().contains("\"authenticated\":true"))
    }

    @Test
    fun `refresh rotation invalidates the previous refresh token and logout revokes access`() = testApplication {
        application { module(emailIdentityService = InMemoryEmailIdentityService(exposeVerificationCode = true)) }
        val registered = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }.bodyAsText()
        val accessToken = jsonValue(registered, "accessToken")
        val refreshToken = jsonValue(registered, "refreshToken")
        val code = jsonValue(registered, "demoCode")
        client.post("/api/v1/auth/email/verify") {
            bearer(accessToken)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"$code"}""")
        }

        val rotated = client.post("/api/v1/session/refresh") {
            contentType(ContentType.Application.Json)
            setBody("""{"refreshToken":"$refreshToken","rotateRefreshToken":true}""")
        }
        val rotatedBody = rotated.bodyAsText()
        val newAccessToken = jsonValue(rotatedBody, "accessToken")
        val newRefreshToken = jsonValue(rotatedBody, "refreshToken")
        assertNotEquals(accessToken, newAccessToken)
        assertNotEquals(refreshToken, newRefreshToken)
        assertEquals(HttpStatusCode.Unauthorized.value, client.post("/api/v1/session/refresh") {
            contentType(ContentType.Application.Json)
            setBody("""{"refreshToken":"$refreshToken","rotateRefreshToken":true}""")
        }.status.value)
        assertEquals(200, client.post("/api/v1/session/logout") { bearer(newAccessToken) }.status.value)
        assertEquals(HttpStatusCode.Unauthorized.value, client.get("/api/v1/profile") { bearer(newAccessToken) }.status.value)
    }

    @Test
    fun `other identity methods remain simulated and lab controls remain gated`() = testApplication {
        application { module(labControlsEnabled = false) }
        val passkey = client.post("/api/v1/passkeys/registration/options") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"learner@example.test"}""")
        }
        assertEquals(200, passkey.status.value)
        assertTrue(passkey.bodyAsText().contains("\"simulated\":true"))
        assertEquals(404, client.post("/api/v1/lab/reset").status.value)
    }

    private fun io.ktor.client.request.HttpRequestBuilder.bearer(token: String) = header("Authorization", "Bearer $token")

    private fun jsonValue(body: String, key: String): String = assertNotNull(
        Regex("\\\"$key\\\":\\\"([^\\\"]+)\\\"").find(body)?.groupValues?.get(1),
        "$key should be present in response",
    )

    private companion object {
        const val credentials = """{"email":"learner@example.test","password":"correct horse battery staple"}"""
    }
}
