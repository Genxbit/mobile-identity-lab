package dev.mobileidentitylab.data.remote

import dev.mobileidentitylab.domain.session.TokenStorage
import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import javax.inject.Inject
import javax.inject.Singleton

/** Adds the in-memory bearer token only to HTTPS requests for the configured backend origin. */
@Singleton
class BackendAuthorizationInterceptor @Inject constructor(
    private val tokenStorage: TokenStorage,
) : Interceptor {
    @Volatile private var backendOrigin: HttpUrl? = null

    fun configureBackend(url: String) {
        backendOrigin = url.toHttpUrlOrNull()?.takeIf { it.isHttps }
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val backend = backendOrigin
        val token = tokenStorage.accessToken()
        val authorizedRequest = if (backend != null &&
            request.url.isHttps &&
            request.url.host == backend.host &&
            request.url.port == backend.port &&
            !token.isNullOrBlank()
        ) {
            request.newBuilder().header("Authorization", "Bearer $token").build()
        } else request
        return chain.proceed(authorizedRequest)
    }
}
