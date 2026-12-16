package dev.mobileidentitylab.server

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.proc.SecurityContext
import com.nimbusds.jose.jwk.source.JWKSourceBuilder
import com.nimbusds.jose.proc.JWSVerificationKeySelector
import com.nimbusds.jwt.proc.DefaultJWTProcessor
import com.nimbusds.jose.util.Resource
import com.nimbusds.jose.util.ResourceRetriever
import java.net.URL
import java.net.URI
import java.io.IOException
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.BufferedSource
import io.ktor.http.HttpStatusCode

data class ProviderNonceResult(val simulated: Boolean = false, val message: String, val nonce: String)
data class GoogleIdentityRequest(val idToken: String)
data class FacebookIdentityRequest(val accessToken: String)
data class OidcIdentityRequest(val idToken: String)

interface FederatedIdentityService {
    fun createGoogleNonce(): ProviderNonceResult
    suspend fun signInWithGoogle(request: GoogleIdentityRequest): SessionResult
    suspend fun signInWithFacebook(request: FacebookIdentityRequest): SessionResult
    fun createOidcNonce(): ProviderNonceResult
    suspend fun signInWithOidc(request: OidcIdentityRequest): SessionResult
    fun reset()
}

/** Validates real provider-issued credentials; missing configuration fails closed. */
class ConfiguredFederatedIdentityService(
    private val emailIdentityService: EmailIdentityService,
    private val googleClientId: String = System.getenv("GOOGLE_OIDC_CLIENT_ID").orEmpty(),
    private val facebookAppId: String = System.getenv("FACEBOOK_APP_ID").orEmpty(),
    private val facebookAppSecret: String = System.getenv("FACEBOOK_APP_SECRET").orEmpty(),
    private val oidcIssuer: String = System.getenv("OIDC_ISSUER").orEmpty(),
    private val oidcClientId: String = System.getenv("OIDC_CLIENT_ID").orEmpty(),
    private val graphApiVersion: String = System.getenv("FACEBOOK_GRAPH_API_VERSION").orEmpty(),
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .callTimeout(java.time.Duration.ofSeconds(8))
        .followRedirects(false)
        .followSslRedirects(false)
        .build(),
    private val googleJwksUrl: URL = GOOGLE_JWKS_URL,
    private val facebookGraphBaseUrl: String = FACEBOOK_GRAPH_BASE_URL,
) : FederatedIdentityService {
    private data class PendingNonce(val expiresAt: Instant, val provider: String)

    private val random = SecureRandom()
    private val pendingNonces = ConcurrentHashMap<String, PendingNonce>()
    private val resourceRetriever = ResourceRetriever(::retrieveProviderResource)
    private val googleProcessor by lazy { jwtProcessor(googleJwksUrl) }
    private val oidcProcessor by lazy { jwtProcessor(fetchOidcJwksUri(), setOf(JWSAlgorithm.RS256, JWSAlgorithm.ES256)) }

    override fun createGoogleNonce() = createNonce("google")
    override fun createOidcNonce() = createNonce("oidc")

    override suspend fun signInWithGoogle(request: GoogleIdentityRequest): SessionResult = withContext(Dispatchers.IO) {
        ensureConfigured(googleClientId, "Google Sign-In")
        requireCredential(request.idToken)
        val claims = verifyJwt(googleProcessor, request.idToken, setOf("https://accounts.google.com", "accounts.google.com"), googleClientId)
        val nonce = claims.getStringClaim("nonce")
        consumeNonce("google", nonce)
        emailIdentityService.createFederatedSession(
            "google", claims.subject, verifiedEmail(claims.getStringClaim("email"), claims.getBooleanClaim("email_verified")), true,
        )
    }

    override suspend fun signInWithFacebook(request: FacebookIdentityRequest): SessionResult = withContext(Dispatchers.IO) {
        ensureConfigured(facebookAppId, "Facebook Login")
        ensureConfigured(facebookAppSecret, "Facebook Login")
        ensureConfigured(graphApiVersion, "Facebook Graph API")
        if (!graphApiVersion.matches(Regex("v[0-9]+\\.[0-9]+"))) {
            throw IdentityOperationRequestException("Facebook Graph API version is invalid", HttpStatusCode.ServiceUnavailable.value)
        }
        requireCredential(request.accessToken)
        val appToken = "$facebookAppId|$facebookAppSecret"
        val debug = graphGet("$facebookGraphBaseUrl/$graphApiVersion/debug_token".toHttpUrl().newBuilder()
            .addQueryParameter("input_token", request.accessToken)
            .addQueryParameter("access_token", appToken).build().toString())
        val data = debug.getAsJsonObject("data") ?: invalidProviderToken()
        val valid = data.get("is_valid")?.asBoolean == true
        val correctApp = data.get("app_id")?.asString == facebookAppId
        val expiry = data.get("expires_at")?.asLong ?: 0L
        val tokenSubject = data.get("user_id")?.asString ?: ""
        if (!valid || !correctApp || tokenSubject.isBlank() || expiry <= Instant.now().epochSecond) invalidProviderToken()

        emailIdentityService.createFederatedSession("facebook", tokenSubject, email = null, emailVerified = false)
    }

    override suspend fun signInWithOidc(request: OidcIdentityRequest): SessionResult = withContext(Dispatchers.IO) {
        ensureConfigured(oidcIssuer, "OIDC")
        ensureConfigured(oidcClientId, "OIDC")
        requireCredential(request.idToken)
        val claims = verifyJwt(oidcProcessor, request.idToken, setOf(oidcIssuer), oidcClientId)
        consumeNonce("oidc", claims.getStringClaim("nonce"))
        emailIdentityService.createFederatedSession(
            "oidc", claims.subject, verifiedEmail(claims.getStringClaim("email"), claims.getBooleanClaim("email_verified")), true,
        )
    }

    override fun reset() = pendingNonces.clear()

    private fun createNonce(provider: String): ProviderNonceResult {
        val now = Instant.now()
        pendingNonces.entries.removeIf { !it.value.expiresAt.isAfter(now) }
        val bytes = ByteArray(32).also(random::nextBytes)
        val nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        pendingNonces[nonce] = PendingNonce(Instant.now().plusSeconds(NONCE_TTL_SECONDS), provider)
        return ProviderNonceResult(message = "One-time $provider nonce issued", nonce = nonce)
    }

    private fun consumeNonce(provider: String, nonce: String?) {
        val pending = nonce?.let(pendingNonces::remove)
        if (pending == null || pending.provider != provider || !pending.expiresAt.isAfter(Instant.now())) invalidProviderToken()
    }

    private fun fetchOidcJwksUri(): URL {
        ensureConfigured(oidcIssuer, "OIDC")
        requireHttpsUrl(oidcIssuer, "OIDC issuer")
        val metadataUrl = URI("${oidcIssuer.trimEnd('/')}/.well-known/openid-configuration").toURL()
        val metadata = graphGet(metadataUrl.toString())
        val metadataIssuer = metadata.get("issuer")?.asString
        if (metadataIssuer != oidcIssuer) invalidProviderToken()
        val jwksUrl = metadata.get("jwks_uri")?.asString ?: invalidProviderToken()
        return requireHttpsUrl(jwksUrl, "OIDC JWKS URL")
    }

    private fun requireHttpsUrl(value: String, description: String): URL {
        val uri = runCatching { URI(value) }.getOrNull()
        if (uri == null || !uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank() || uri.userInfo != null || uri.fragment != null) {
            throw IdentityOperationRequestException("$description must be a valid HTTPS URL", HttpStatusCode.ServiceUnavailable.value)
        }
        return uri.toURL()
    }

    private fun jwtProcessor(
        jwksUrl: URL,
        algorithms: Set<JWSAlgorithm> = setOf(JWSAlgorithm.RS256),
    ): DefaultJWTProcessor<SecurityContext> =
        DefaultJWTProcessor<SecurityContext>().apply {
            jwsKeySelector = JWSVerificationKeySelector(
                algorithms,
                JWKSourceBuilder.create<SecurityContext>(jwksUrl, resourceRetriever).build(),
            )
        }

    private fun verifyJwt(
        processor: DefaultJWTProcessor<SecurityContext>,
        token: String,
        acceptedIssuers: Set<String>,
        audience: String,
    ) = try {
        val claims = processor.process(token, null)
        val now = Instant.now()
        val issuedAt = claims.issueTime?.toInstant()
        val notBefore = claims.notBeforeTime?.toInstant()
        val expiresAt = claims.expirationTime?.toInstant()
        val audienceValid = audience in claims.audience &&
            (claims.audience.size == 1 || claims.getStringClaim("azp") == audience)
        if (claims.issuer !in acceptedIssuers || !audienceValid || claims.subject.isNullOrBlank() ||
            expiresAt == null || !expiresAt.isAfter(now) ||
            (issuedAt != null && issuedAt.isAfter(now.plusSeconds(60))) ||
            (notBefore != null && notBefore.isAfter(now.plusSeconds(60)))
        ) invalidProviderToken()
        claims
    } catch (error: IdentityOperationRequestException) {
        throw error
    } catch (_: com.nimbusds.jose.RemoteKeySourceException) {
        throw IdentityOperationRequestException("Provider verification service is unavailable", HttpStatusCode.BadGateway.value)
    } catch (_: Exception) {
        invalidProviderToken()
    }

    private fun graphGet(url: String): JsonObject {
        val request = Request.Builder().url(requireHttpsUrl(url, "Provider endpoint")).get().build()
        try {
            return httpClient.newCall(request).execute().use { response ->
                if (response.isRedirect) providerUnavailable()
                if (response.code >= 500) {
                    providerUnavailable()
                }
                if (!response.isSuccessful) invalidProviderToken()
                val body = readProviderBody(response.body)
                val json = JsonParser.parseString(body)
                if (!json.isJsonObject) invalidProviderToken()
                json.asJsonObject
            }
        } catch (error: IdentityOperationRequestException) {
            throw error
        } catch (_: IOException) {
            throw IdentityOperationRequestException("Provider verification service is unavailable", HttpStatusCode.BadGateway.value)
        } catch (_: Exception) {
            invalidProviderToken()
        }
    }

    private fun retrieveProviderResource(url: URL): Resource {
        requireHttpsUrl(url.toString(), "Provider key URL")
        val request = Request.Builder().url(url).get().build()
        return httpClient.newCall(request).execute().use { response ->
            if (response.isRedirect || !response.isSuccessful) throw IOException("Provider key endpoint request failed")
            val body = response.body
            Resource(readProviderBody(body), response.header("Content-Type") ?: "application/json")
        }
    }

    private fun readProviderBody(body: okhttp3.ResponseBody): String {
        if (body.contentLength() > MAX_PROVIDER_RESPONSE_BYTES) throw IOException("Provider response is too large")
        val source: BufferedSource = body.source()
        source.request(MAX_PROVIDER_RESPONSE_BYTES + 1L)
        if (source.buffer.size > MAX_PROVIDER_RESPONSE_BYTES) throw IOException("Provider response is too large")
        return source.readString(Charsets.UTF_8)
    }

    private fun requireCredential(value: String) {
        if (value.isBlank() || value.length > MAX_CREDENTIAL_LENGTH) invalidProviderToken()
    }

    private fun verifiedEmail(email: String?, verified: Boolean?): String {
        if (verified != true || email.isNullOrBlank() || email.length > 254) invalidProviderToken()
        return email
    }

    private fun ensureConfigured(value: String, provider: String) {
        if (value.isBlank()) throw IdentityOperationRequestException("$provider is not configured on this server", HttpStatusCode.ServiceUnavailable.value)
    }

    private fun providerUnavailable(): Nothing =
        throw IdentityOperationRequestException("Provider verification service is unavailable", HttpStatusCode.BadGateway.value)

    private fun invalidProviderToken(): Nothing =
        throw IdentityOperationRequestException("Provider sign-in could not be verified", HttpStatusCode.Unauthorized.value)

    private companion object {
        const val NONCE_TTL_SECONDS = 300L
        const val MAX_CREDENTIAL_LENGTH = 16_384
        const val MAX_PROVIDER_RESPONSE_BYTES = 64 * 1024L
        val GOOGLE_JWKS_URL: URL = URI("https://www.googleapis.com/oauth2/v3/certs").toURL()
        const val FACEBOOK_GRAPH_BASE_URL = "https://graph.facebook.com"
    }
}
