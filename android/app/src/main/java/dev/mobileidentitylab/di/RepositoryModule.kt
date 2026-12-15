package dev.mobileidentitylab.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.mobileidentitylab.data.repository.AccountRepositoryImpl
import dev.mobileidentitylab.data.repository.AuthenticationRepositoryImpl
import dev.mobileidentitylab.data.repository.DeveloperToolsRepositoryImpl
import dev.mobileidentitylab.data.repository.ProfileRepositoryImpl
import dev.mobileidentitylab.data.repository.SessionRepositoryImpl
import dev.mobileidentitylab.domain.repository.AccountRepository
import dev.mobileidentitylab.domain.repository.AuthenticationRepository
import dev.mobileidentitylab.domain.repository.DeveloperToolsRepository
import dev.mobileidentitylab.domain.repository.ProfileRepository
import dev.mobileidentitylab.domain.repository.SessionRepository
import dev.mobileidentitylab.domain.auth.PlatformAuthenticator
import dev.mobileidentitylab.domain.auth.StubPlatformAuthenticator
import dev.mobileidentitylab.domain.auth.PasskeyAuthenticator
import dev.mobileidentitylab.data.auth.CredentialManagerPasskeyAuthenticator
import dev.mobileidentitylab.domain.auth.OidcPkceClient
import dev.mobileidentitylab.domain.auth.StubOidcPkceClient
import dev.mobileidentitylab.data.session.AndroidTokenStorage
import dev.mobileidentitylab.domain.session.InMemorySessionManager
import dev.mobileidentitylab.domain.session.TokenStorage
import dev.mobileidentitylab.domain.session.SessionManager

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun bindAuthenticationRepository(implementation: AuthenticationRepositoryImpl): AuthenticationRepository
    @Binds abstract fun bindSessionRepository(implementation: SessionRepositoryImpl): SessionRepository
    @Binds abstract fun bindAccountRepository(implementation: AccountRepositoryImpl): AccountRepository
    @Binds abstract fun bindProfileRepository(implementation: ProfileRepositoryImpl): ProfileRepository
    @Binds abstract fun bindDeveloperToolsRepository(implementation: DeveloperToolsRepositoryImpl): DeveloperToolsRepository

    @Binds abstract fun bindPlatformAuthenticator(implementation: StubPlatformAuthenticator): PlatformAuthenticator
    @Binds abstract fun bindPasskeyAuthenticator(implementation: CredentialManagerPasskeyAuthenticator): PasskeyAuthenticator
    @Binds abstract fun bindOidcPkceClient(implementation: StubOidcPkceClient): OidcPkceClient
    @Binds abstract fun bindTokenStorage(implementation: AndroidTokenStorage): TokenStorage
    @Binds abstract fun bindSessionManager(implementation: InMemorySessionManager): SessionManager
}
