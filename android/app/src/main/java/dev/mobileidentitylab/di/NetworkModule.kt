package dev.mobileidentitylab.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.mobileidentitylab.BuildConfig
import dev.mobileidentitylab.data.remote.BackendAuthorizationInterceptor
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(authorizationInterceptor: BackendAuthorizationInterceptor): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(authorizationInterceptor)
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()

    @Provides
    @Named(API_BASE_URL)
    fun provideApiBaseUrl(): String = BuildConfig.API_BASE_URL.also {
        require(it.startsWith("https://")) { "The Android client requires HTTPS for backend requests" }
    }
}

const val API_BASE_URL = "api_base_url"
