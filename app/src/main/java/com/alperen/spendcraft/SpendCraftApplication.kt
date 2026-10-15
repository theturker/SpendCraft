package com.alperen.spendcraft

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SpendCraftApplication : Application() {

    @javax.inject.Inject
    lateinit var aiRemoteConfig: com.alperen.spendcraft.core.ai.AIRemoteConfig

    
    override fun onCreate() {
        super.onCreate()
        
        // Firebase initialization
        FirebaseApp.initializeApp(this)
        
        // Initialize Firebase services
        FirebaseAnalytics.getInstance(this)
        FirebaseCrashlytics.getInstance()
        FirebasePerformance.getInstance()
        
        // AI ayarlarini (Groq anahtari, kota, acik/kapali) konsoldan cek.
        // Anahtar artik koda gomulu degil; buradan gelmezse AI istegi yapilmaz.
        aiRemoteConfig.fetchAndActivate()

        // Set up theme
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
    }
    
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(com.alperen.spendcraft.core.ui.LocaleHelper.setLocale(base, com.alperen.spendcraft.core.ui.LocaleHelper.getLanguage(base)))
    }
}
