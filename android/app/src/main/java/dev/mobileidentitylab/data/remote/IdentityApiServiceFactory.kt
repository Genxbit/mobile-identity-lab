package dev.mobileidentitylab.data.remote

import dev.mobileidentitylab.domain.repository.PreparedBackend
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

class RetrofitIdentityApiServiceFactory @Inject constructor(
    private val okHttpClient: OkHttpClient,
) {
    fun create(baseUrl: String): IdentityApiServices {
        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl.ensureTrailingSlash())
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        return IdentityApiServices(
            authentication = retrofit.create(AuthenticationApi::class.java),
            passkeys = retrofit.create(PasskeyApi::class.java),
            providers = retrofit.create(ProviderAuthApi::class.java),
            session = retrofit.create(SessionApi::class.java),
            account = retrofit.create(AccountApi::class.java),
            profile = retrofit.create(ProfileApi::class.java),
            backendTools = retrofit.create(BackendToolsApi::class.java),
        )
    }

    private fun String.ensureTrailingSlash(): String = if (endsWith('/')) this else "$this/"
}

/** Shares one configured set of API interfaces so changing the base URL affects every repository. */
@Singleton
class IdentityApiProvider @Inject constructor(
    private val factory: RetrofitIdentityApiServiceFactory,
    private val authorizationInterceptor: BackendAuthorizationInterceptor,
    @Named("api_base_url") baseUrl: String,
) {
    private data class Backend(val url: String, val services: IdentityApiServices)

    @Volatile private var backend = Backend(baseUrl.trimEnd('/'), factory.create(baseUrl.trimEnd('/')))

    init {
        authorizationInterceptor.configureBackend(backend.url)
    }

    val backendUrl: String get() = backend.url

    fun services(): IdentityApiServices = backend.services

    fun prepareBackend(baseUrl: String): PreparedBackend {
        val candidate = buildBackend(baseUrl)
        return PreparedBackend(candidate.url) {
            authorizationInterceptor.configureBackend(candidate.url)
            backend = candidate
        }
    }

    private fun buildBackend(baseUrl: String): Backend {
        val parsed = baseUrl.trim().toHttpUrlOrNull()
        require(parsed != null && parsed.isHttps && parsed.username.isEmpty() && parsed.password.isEmpty() &&
            parsed.query == null && parsed.fragment == null
        ) { "Enter a valid HTTPS backend URL" }
        val url = parsed.toString().trimEnd('/')
        return Backend(url, factory.create(url))
    }
}
