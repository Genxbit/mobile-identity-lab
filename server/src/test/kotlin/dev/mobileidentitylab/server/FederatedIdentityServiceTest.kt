package dev.mobileidentitylab.server

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import java.net.URI
import java.time.Instant
import java.util.Date
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.test.assertFailsWith

class FederatedIdentityServiceTest {
    private val signingKey = RSAKeyGenerator(2048).keyID(KEY_ID).generate()
    private val server = MockWebServer()
    private lateinit var httpClient: OkHttpClient
    private lateinit var baseUrl: String
    private var oidcJwksUri = ""
    private var redirectOidcDiscovery = false
    private var facebookDebugResponse = ""

    @Before
    fun setUp() {
        val certificate = HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val serverTls = HandshakeCertificates.Builder().heldCertificate(certificate).build()
        val clientTls = HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        server.useHttps(serverTls.sslSocketFactory(), false)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = when (request.path?.substringBefore('?')) {
                "/google-keys" -> json(JWKSet(signingKey.toPublicJWK()).toString())
                "/issuer/.well-known/openid-configuration" -> if (redirectOidcDiscovery) {
                    MockResponse().setResponseCode(302).addHeader("Location", "$baseUrl/discovery-target")
                } else json("""{"issuer":"$issuer","jwks_uri":"$oidcJwksUri"}""")
                "/oidc-keys" -> json(JWKSet(signingKey.toPublicJWK()).toString())
                "/redirect-keys" -> MockResponse().setResponseCode(302).addHeader("Location", "$baseUrl/key-target")
                "/discovery-target", "/key-target" -> json("{}")
                "/v26.0/debug_token" -> json(facebookDebugResponse)
                else -> MockResponse().setResponseCode(404)
            }
        }
        server.start()
        baseUrl = server.url("/").toString().trimEnd('/')
        oidcJwksUri = "$baseUrl/oidc-keys"
        facebookDebugResponse = """{"data":{"is_valid":true,"app_id":"$FACEBOOK_APP_ID","expires_at":${Instant.now().plusSeconds(600).epochSecond},"user_id":"facebook-subject"}}"""
        httpClient = OkHttpClient.Builder()
            .sslSocketFactory(clientTls.sslSocketFactory(), clientTls.trustManager)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `google token signature claims and one-use nonce are verified`() = runBlocking {
        val service = service()
        val nonce = service.createGoogleNonce().nonce
        val token = signedToken(nonce = nonce)

        val session = service.signInWithGoogle(GoogleIdentityRequest(token))
        assertTrue(session.authenticated)
        assertEquals("user@example.test", session.userId)

        val replay = assertFailsWith<IdentityOperationRequestException> {
            service.signInWithGoogle(GoogleIdentityRequest(token))
        }
        assertEquals(401, replay.statusCode)
    }

    @Test
    fun `google rejects invalid signature issuer audience and expiration`() = runBlocking {
        val service = service()
        val wrongSigningKey = RSAKeyGenerator(2048).keyID(KEY_ID).generate()
        val invalidTokens = listOf(
            signedToken(nonce = service.createGoogleNonce().nonce, key = wrongSigningKey),
            signedToken(nonce = service.createGoogleNonce().nonce, issuer = "https://attacker.example"),
            signedToken(nonce = service.createGoogleNonce().nonce, audience = "another-client"),
            signedToken(nonce = service.createGoogleNonce().nonce, expiresAt = Instant.now().minusSeconds(1)),
        )

        invalidTokens.forEach { token ->
            val failure = assertFailsWith<IdentityOperationRequestException> {
                service.signInWithGoogle(GoogleIdentityRequest(token))
            }
            assertEquals(401, failure.statusCode)
        }
    }

    @Test
    fun `oidc rejects insecure jwks urls and https redirects`() = runBlocking {
        oidcJwksUri = "http://localhost/keys"
        val insecureService = service()
        val insecureFailure = assertFailsWith<IdentityOperationRequestException> {
            insecureService.signInWithOidc(OidcIdentityRequest(signedToken(
                nonce = insecureService.createOidcNonce().nonce,
                issuer = issuer,
                audience = OIDC_CLIENT_ID,
            )))
        }
        assertEquals(503, insecureFailure.statusCode)

        oidcJwksUri = "$baseUrl/redirect-keys"
        val service = service()
        val redirectToken = signedToken(nonce = service.createOidcNonce().nonce, issuer = issuer, audience = OIDC_CLIENT_ID)
        val redirectFailure = assertFailsWith<IdentityOperationRequestException> {
            service.signInWithOidc(OidcIdentityRequest(redirectToken))
        }
        assertEquals(401, redirectFailure.statusCode)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `oidc discovery redirect is rejected`() = runBlocking {
        redirectOidcDiscovery = true
        val service = service()
        val token = signedToken(nonce = service.createOidcNonce().nonce, issuer = issuer, audience = OIDC_CLIENT_ID)

        val failure = assertFailsWith<IdentityOperationRequestException> {
            service.signInWithOidc(OidcIdentityRequest(token))
        }

        assertEquals(502, failure.statusCode)
        assertEquals("/issuer/.well-known/openid-configuration", server.takeRequest().path)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `oidc verifies discovery issuer audience signature and nonce`() = runBlocking {
        val service = service()
        val nonce = service.createOidcNonce().nonce
        val session = service.signInWithOidc(
            OidcIdentityRequest(signedToken(nonce = nonce, issuer = issuer, audience = OIDC_CLIENT_ID)),
        )
        assertTrue(session.authenticated)
        assertEquals("user@example.test", session.userId)
    }

    @Test
    fun `oidc rejects wrong issuer audience signature and google nonce`() = runBlocking {
        val service = service()
        val wrongSigningKey = RSAKeyGenerator(2048).keyID(KEY_ID).generate()
        val invalidTokens = listOf(
            signedToken(nonce = service.createOidcNonce().nonce, issuer = "https://attacker.example", audience = OIDC_CLIENT_ID),
            signedToken(nonce = service.createOidcNonce().nonce, issuer = issuer, audience = "another-client"),
            signedToken(nonce = service.createOidcNonce().nonce, key = wrongSigningKey, issuer = issuer, audience = OIDC_CLIENT_ID),
            signedToken(nonce = service.createGoogleNonce().nonce, issuer = issuer, audience = OIDC_CLIENT_ID),
        )

        invalidTokens.forEach { token ->
            val failure = assertFailsWith<IdentityOperationRequestException> {
                service.signInWithOidc(OidcIdentityRequest(token))
            }
            assertEquals(401, failure.statusCode)
        }
    }

    @Test
    fun `facebook debug token binds app user and expiry without a profile request`() = runBlocking {
        val service = service()
        val session = service.signInWithFacebook(FacebookIdentityRequest("test-user-access-token"))
        assertTrue(session.authenticated)
        assertEquals("Facebook account", session.userId)
        assertEquals("/v26.0/debug_token?input_token=test-user-access-token&access_token=$FACEBOOK_APP_ID%7Ctest-app-secret", server.takeRequest().path)
        assertEquals(1, server.requestCount)

        facebookDebugResponse = """{"data":{"is_valid":true,"app_id":"wrong-app","expires_at":${Instant.now().plusSeconds(600).epochSecond},"user_id":"facebook-subject"}}"""
        val wrongApp = assertFailsWith<IdentityOperationRequestException> {
            service.signInWithFacebook(FacebookIdentityRequest("test-user-access-token"))
        }
        assertEquals(401, wrongApp.statusCode)

        facebookDebugResponse = """{"data":{"is_valid":true,"app_id":"$FACEBOOK_APP_ID","expires_at":1,"user_id":"facebook-subject"}}"""
        val expired = assertFailsWith<IdentityOperationRequestException> {
            service.signInWithFacebook(FacebookIdentityRequest("test-user-access-token"))
        }
        assertEquals(401, expired.statusCode)
    }

    private fun service() = ConfiguredFederatedIdentityService(
        emailIdentityService = InMemoryEmailIdentityService(exposeVerificationCode = false),
        googleClientId = GOOGLE_CLIENT_ID,
        facebookAppId = FACEBOOK_APP_ID,
        facebookAppSecret = "test-app-secret",
        oidcIssuer = issuer,
        oidcClientId = OIDC_CLIENT_ID,
        graphApiVersion = "v26.0",
        httpClient = httpClient,
        googleJwksUrl = URI("$baseUrl/google-keys").toURL(),
        facebookGraphBaseUrl = baseUrl,
    )

    private fun signedToken(
        nonce: String,
        key: RSAKey = signingKey,
        issuer: String = GOOGLE_ISSUER,
        audience: String = GOOGLE_CLIENT_ID,
        expiresAt: Instant = Instant.now().plusSeconds(600),
    ): String {
        val claims = JWTClaimsSet.Builder()
            .issuer(issuer)
            .subject("provider-subject")
            .audience(audience)
            .expirationTime(Date.from(expiresAt))
            .claim("nonce", nonce)
            .claim("email", "user@example.test")
            .claim("email_verified", true)
            .build()
        return SignedJWT(JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY_ID).build(), claims)
            .also { it.sign(RSASSASigner(key)) }
            .serialize()
    }

    private fun json(body: String) = MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody(body)

    private val issuer: String
        get() = "$baseUrl/issuer"

    private companion object {
        const val KEY_ID = "test-key"
        const val GOOGLE_CLIENT_ID = "google-client"
        const val FACEBOOK_APP_ID = "123456"
        const val OIDC_CLIENT_ID = "oidc-client"
        const val GOOGLE_ISSUER = "https://accounts.google.com"
    }
}
