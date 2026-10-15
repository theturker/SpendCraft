package com.alperen.spendcraft.core.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Groq anahtarını çözer.
 *
 * Öncelik sırası:
 *  1. Firebase Remote Config (`groq_api_key`) — konsoldan anında döndürülebilir
 *  2. Cihazda şifreli olarak saklanan değer (geliştirici/QA için)
 *
 * Anahtar daha önce doğrudan bu sınıfa gömülüydü; APK'dan çıkarılabildiği ve
 * değiştirmek için yeni sürüm gerektirdiği için Remote Config'e taşındı.
 */
@Singleton
class AIKeyManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val remoteConfig: AIRemoteConfig
) {
    
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()
    
    private val sharedPreferences: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "ai_keys",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    
    private val GROQ_API_KEY = "groq_api_key"
    
    fun getGroqApiKey(): String? {
        remoteConfig.groqApiKey?.let { return it }
        val local = sharedPreferences.getString(GROQ_API_KEY, null)
        if (local == null) {
            android.util.Log.w("AIKeyManager", "Groq anahtarı yok: Firebase > Remote Config > groq_api_key dolu ve yayında mı?")
        }
        return local
    }

    /** AI uzaktan kapatıldıysa istek atmaya gerek yok. */
    fun isAiEnabled(): Boolean = remoteConfig.isAiEnabled

    /** Ücretsiz kullanıcının haftalık AI hakkı (Remote Config'ten). */
    fun weeklyQuota(): Int = remoteConfig.weeklyQuota
    
    fun setGroqApiKey(apiKey: String) {
        sharedPreferences.edit()
            .putString(GROQ_API_KEY, apiKey)
            .apply()
    }
    
    fun hasGroqApiKey(): Boolean {
        return getGroqApiKey() != null
    }
    
    fun clearApiKey() {
        sharedPreferences.edit()
            .remove(GROQ_API_KEY)
            .apply()
    }
}
