package com.knowra.core.firebase.di

import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.firebase.ailogic.FirebaseGeminiProvider
import com.knowra.core.firebase.auth.AuthRepository
import com.knowra.core.firebase.auth.FirebaseAuthRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FirebaseModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: FirebaseAuthRepository
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindLLMProvider(
        impl: FirebaseGeminiProvider
    ): LLMProvider

    companion object {
        @Provides
        @Singleton
        fun provideModelConfiguration(): ModelConfiguration {
            return ModelConfiguration()
        }
    }
}
