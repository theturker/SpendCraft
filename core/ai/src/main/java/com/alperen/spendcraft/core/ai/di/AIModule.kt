package com.alperen.spendcraft.core.ai.di

import android.content.Context
import com.alperen.spendcraft.core.ai.AIKeyManager
import com.alperen.spendcraft.core.ai.AIRemoteConfig
import com.alperen.spendcraft.core.ai.GroqClient
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AIModule {
    
    @Provides
    @Singleton
    fun provideAIRemoteConfig(): AIRemoteConfig = AIRemoteConfig()

    @Provides
    @Singleton
    fun provideGroqClient(remoteConfig: AIRemoteConfig): GroqClient {
        return GroqClient(remoteConfig)
    }

    @Provides
    @Singleton
    fun provideAIKeyManager(
        @ApplicationContext context: Context,
        remoteConfig: AIRemoteConfig
    ): AIKeyManager {
        return AIKeyManager(context, remoteConfig)
    }
}
