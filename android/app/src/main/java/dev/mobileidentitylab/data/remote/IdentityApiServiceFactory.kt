package dev.mobileidentitylab.data.remote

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
    @Volatile private var services = factory.create(baseUrl.trimEnd('/'))

    init {
        authorizationInterceptor.configureBackend(baseUrl)
    }

    fun services(): IdentityApiServices = services

    fun configureBaseUrl(baseUrl: String) {
        require(baseUrl.startsWith("https://")) { "The Android client requires HTTPS for backend requests" }
        authorizationInterceptor.configureBackend(baseUrl)
        services = factory.create(baseUrl.trimEnd('/'))
    }
}
