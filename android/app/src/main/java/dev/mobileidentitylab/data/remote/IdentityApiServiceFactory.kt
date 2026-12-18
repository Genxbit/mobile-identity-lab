package dev.mobileidentitylab.data.remote

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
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
class IdentityApiProvider internal constructor(
    private val factory: RetrofitIdentityApiServiceFactory,
    private val authorizationInterceptor: BackendAuthorizationInterceptor,
    baseUrl: String,
    savedUrl: String?,
    private val saveUrl: (String) -> Unit,
) {
    @Inject constructor(
        factory: RetrofitIdentityApiServiceFactory,
        authorizationInterceptor: BackendAuthorizationInterceptor,
        @Named("api_base_url") baseUrl: String,
        @ApplicationContext context: Context,
    ) : this(
        factory,
        authorizationInterceptor,
        baseUrl,
        context.backendPreferences.getString(URL_KEY, null),
        { url -> context.backendPreferences.edit().putString(URL_KEY, url).apply() },
    )

    private companion object {
        const val URL_KEY = "base_url"
        val Context.backendPreferences get() = getSharedPreferences("identity_backend", Context.MODE_PRIVATE)
    }

    private data class Backend(val url: String, val services: IdentityApiServices)

    @Volatile private var backend = savedUrl?.let { url ->
        try {
            buildBackend(url)
        } catch (_: IllegalArgumentException) {
            null
        }
    } ?: Backend(baseUrl.trimEnd('/'), factory.create(baseUrl.trimEnd('/')))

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
            saveUrl(candidate.url)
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
