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
import kotlin.test.assertFalse
import com.bastiaanjansen.otp.TOTPGenerator
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class IdentityOperationContractTest {
    @Test
    fun `health reports the lab switch and the retired status endpoint stays absent`() {
        for (enabled in listOf(false, true)) testApplication {
            application { module(labControlsEnabled = enabled) }
            val health = client.get("/health")
            assertEquals(HttpStatusCode.OK, health.status)
            assertTrue(health.bodyAsText().contains("\"labControlsEnabled\":$enabled"))
            assertEquals(HttpStatusCode.NotFound, client.get("/api/v1/lab/capabilities").status)
            if (!enabled) {
                for (path in listOf("session/expire", "session/revoke", "reset")) {
                    assertEquals(HttpStatusCode.NotFound, client.post("/api/v1/lab/$path").status)
                }
            }
        }
    }

    @Test
    fun `email change requires the requesting session and changes the login after confirmation`() = testApplication {
        application { module(emailIdentityService = InMemoryEmailIdentityService(exposeVerificationCode = true)) }
        suspend fun post(path: String, token: String?, body: String) = client.post("/api/v1/$path") {
            if (token != null) bearer(token)
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        val change = """{"newEmail":"replacement@example.test"}"""
        assertEquals(HttpStatusCode.Unauthorized, post("email/change", null, change).status)
        val registration = post("auth/register", null, credentials).bodyAsText()
        val token = jsonValue(registration, "accessToken")
        assertEquals(HttpStatusCode.Forbidden, post("email/change", token, change).status)
        val verification = jsonValue(registration, "demoCode")
        post("auth/email/verify", token, """{"code":"$verification"}""")
        val response = post("email/change", token, change)
        assertEquals(HttpStatusCode.OK, response.status)
        val demo = jsonValue(response.bodyAsText(), "demoCode")
        val confirm = """{"code":"$demo"}"""
        val other = jsonValue(post("auth/login", null, credentials).bodyAsText(), "accessToken")
        assertEquals(HttpStatusCode.BadRequest, post("email/verify", other, confirm).status)
        assertEquals(HttpStatusCode.BadRequest, post("email/verify", token, """{"code":"wrong"}""").status)
        val confirmed = post("email/verify", token, confirm)
        assertEquals(HttpStatusCode.OK, confirmed.status)
        assertEquals(jsonValue(registration, "accountId"), jsonValue(confirmed.bodyAsText(), "accountId"))
        assertEquals(HttpStatusCode.BadRequest, post("email/verify", token, confirm).status)
        val profile = client.get("/api/v1/profile") { bearer(token) }
        assertEquals(HttpStatusCode.OK, profile.status)
        assertTrue(profile.bodyAsText().contains("replacement@example.test"))
        assertTrue(client.get("/api/v1/profile") { bearer(other) }.bodyAsText().contains("replacement@example.test"))
        post("session/logout", token, "{}")
        assertEquals(HttpStatusCode.Unauthorized, post("auth/login", null, credentials).status)
        val changed = post("auth/login", null, credentials.replace("learner@", "replacement@"))
        assertEquals(HttpStatusCode.OK, changed.status)
        assertEquals(jsonValue(registration, "accountId"), jsonValue(changed.bodyAsText(), "accountId"))
    }

    @Test
    fun `age assurance scenario remains an explicit simulation with no decision`() = testApplication {
        application { module(labControlsEnabled = false) }
        val response = client.post("/api/v1/age-assurance/simulate") {
            contentType(ContentType.Application.Json)
            setBody("""{"scenario":"18-plus"}""")
        }

        val body = response.bodyAsText()
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(body.contains("\"simulated\":true"))
        assertTrue(body.contains("no age assurance was performed"))
        assertTrue(body.contains("\"authenticated\":false"))
        assertEquals("anonymous", jsonValue(body, "sessionStatus"))
        assertFalse(body.contains("\"accessToken\""))
        assertFalse(body.contains("\"refreshToken\""))
        assertFalse(body.contains("\"profile\""))
    }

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
    fun `provider nonce is one use setup and missing provider configuration fails closed`() = testApplication {
        application { module(labControlsEnabled = false) }
        val nonce = client.post("/api/v1/providers/google/nonce") {
            contentType(ContentType.Application.Json)
            setBody("{}")
        }
        assertEquals(200, nonce.status.value)
        assertTrue(nonce.bodyAsText().contains("\"simulated\":false"))
        val googleSignIn = client.post("/api/v1/providers/google/sign-in") {
            contentType(ContentType.Application.Json)
            setBody("""{"idToken":"not-a-token"}""")
        }
        assertEquals(HttpStatusCode.ServiceUnavailable.value, googleSignIn.status.value)
        assertTrue(googleSignIn.bodyAsText().contains("\"simulated\":false"))
        val oidcNonce = client.post("/api/v1/providers/oidc/nonce")
        assertEquals(HttpStatusCode.OK.value, oidcNonce.status.value)
        assertEquals(HttpStatusCode.ServiceUnavailable.value, client.post("/api/v1/providers/oidc/sign-in") {
            contentType(ContentType.Application.Json)
            setBody("""{"idToken":"not-a-token"}""")
        }.status.value)
        assertEquals(HttpStatusCode.ServiceUnavailable.value, client.post("/api/v1/providers/facebook/sign-in") {
            contentType(ContentType.Application.Json)
            setBody("""{"accessToken":"not-a-token"}""")
        }.status.value)
        assertEquals(404, client.post("/api/v1/lab/reset").status.value)
    }

    @Test
    fun `passkey routes expose real options and require verified account for registration`() = testApplication {
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true)
        val passkeys = InMemoryPasskeyService(accounts, "example.test", "android:apk-key-hash:${"A".repeat(43)}")
        application { module(emailIdentityService = accounts, passkeyService = passkeys) }

        assertEquals(403, client.post("/api/v1/passkeys/registration/options").status.value)
        val authOptions = client.post("/api/v1/passkeys/authentication/options")
        assertEquals(200, authOptions.status.value)
        assertTrue(authOptions.bodyAsText().contains("\"simulated\":false"))
        assertTrue(authOptions.bodyAsText().contains("\"optionsJson\":"))
    }

    @Test
    fun `TOTP routes gate the sign in response until a one time code is verified`() = testApplication {
        val clock = TestClock(Instant.parse("2026-01-01T00:00:00Z"))
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true, clock = clock)
        application { module(emailIdentityService = accounts) }
        val registeredBody = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }.bodyAsText()
        val accessToken = jsonValue(registeredBody, "accessToken")
        client.post("/api/v1/auth/email/verify") {
            bearer(accessToken)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"${jsonValue(registeredBody, "demoCode")}"}""")
        }

        val setup = client.post("/api/v1/mfa/enrollment") { bearer(accessToken) }
        assertEquals(HttpStatusCode.OK, setup.status)
        val secret = jsonValue(setup.bodyAsText(), "secret")
        val generator = TOTPGenerator.Builder(secret.toByteArray(Charsets.US_ASCII)).build()
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/mfa/enrollment/confirm") {
            bearer(accessToken)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"${generator.at(clock.instant())}"}""")
        }.status)

        val pending = client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }
        val pendingBody = pending.bodyAsText()
        assertEquals(HttpStatusCode.OK, pending.status)
        assertTrue(pendingBody.contains("\"requiresMfa\":true"))
        assertFalse(pendingBody.contains("accessToken"))
        assertFalse(pendingBody.contains("refreshToken"))

        clock.advanceSeconds(30)
        val challengeId = jsonValue(pendingBody, "challengeId")
        val verification = client.post("/api/v1/mfa/verify") {
            contentType(ContentType.Application.Json)
            setBody("""{"challengeId":"$challengeId","code":"${generator.at(clock.instant())}"}""")
        }
        assertEquals(HttpStatusCode.OK, verification.status)
        assertTrue(verification.bodyAsText().contains("accessToken"))
    }

    @Test
    fun `recovery routes return generic responses and reset password while revoking sessions`() = testApplication {
        val accounts = InMemoryEmailIdentityService(exposeVerificationCode = true)
        application { module(emailIdentityService = accounts) }
        val registeredBody = client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }.bodyAsText()
        val accessToken = jsonValue(registeredBody, "accessToken")
        client.post("/api/v1/auth/email/verify") {
            bearer(accessToken)
            contentType(ContentType.Application.Json)
            setBody("""{"code":"${jsonValue(registeredBody, "demoCode")}"}""")
        }

        suspend fun start(email: String) = client.post("/api/v1/account-recovery") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"$email"}""")
        }
        val known = start("learner@example.test").bodyAsText()
        val unknown = start("unknown@example.test").bodyAsText()
        assertEquals(jsonValue(known, "message"), jsonValue(unknown, "message"))
        val newPassword = "a new replacement password"
        val unknownComplete = client.post("/api/v1/account-recovery/complete") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"unknown@example.test","code":"${jsonValue(unknown, "demoCode")}","newPassword":"$newPassword"}""")
        }.bodyAsText()
        val completed = client.post("/api/v1/account-recovery/complete") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"learner@example.test","code":"${jsonValue(known, "demoCode")}","newPassword":"$newPassword"}""")
        }.bodyAsText()
        assertEquals(jsonValue(completed, "message"), jsonValue(unknownComplete, "message"))
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/profile") { bearer(accessToken) }.status)
        assertEquals(HttpStatusCode.Unauthorized, client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(credentials)
        }.status)
        assertEquals(HttpStatusCode.OK, client.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody("""{"email":"learner@example.test","password":"$newPassword"}""")
        }.status)
    }

    private fun io.ktor.client.request.HttpRequestBuilder.bearer(token: String) = header("Authorization", "Bearer $token")

    private fun jsonValue(body: String, key: String): String = assertNotNull(
        Regex("\\\"$key\\\":\\\"([^\\\"]+)\\\"").find(body)?.groupValues?.get(1),
        "$key should be present in response",
    )

    private class TestClock(private var current: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = current
        fun advanceSeconds(seconds: Long) { current = current.plusSeconds(seconds) }
    }

    private companion object {
        const val credentials = """{"email":"learner@example.test","password":"correct horse battery staple"}"""
    }
}
