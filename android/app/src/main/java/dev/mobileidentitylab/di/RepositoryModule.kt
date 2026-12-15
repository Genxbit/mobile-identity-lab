package dev.mobileidentitylab.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.mobileidentitylab.data.repository.IdentityRepositoryImpl
import dev.mobileidentitylab.domain.repository.IdentityRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun bindIdentityRepository(implementation: IdentityRepositoryImpl): IdentityRepository
}
