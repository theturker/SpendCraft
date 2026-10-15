package com.alperen.spendcraft.core.analytics.di

import android.content.Context
import com.alperen.spendcraft.core.analytics.AnalyticsLogger
import com.google.firebase.analytics.FirebaseAnalytics
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Binding, kullanıldığı modülün yanında dursun diye app modülünden buraya taşındı;
 * böylece `:data:repository` gibi alt modüller de AnalyticsLogger enjekte edebilir.
 */
@Module
@InstallIn(SingletonComponent::class)
object AnalyticsModule {

    @Provides
    @Singleton
    fun provideAnalyticsLogger(@ApplicationContext context: Context): AnalyticsLogger =
        AnalyticsLogger(FirebaseAnalytics.getInstance(context))
}
