package com.alperen.spendcraft.core.ai

import android.util.Log
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI ayarlarının uzaktan yönetimi (Firebase Remote Config).
 *
 * Neden: Groq anahtarı daha önce koda gömülüydü. Anahtarı değiştirmek için yeni
 * sürüm çıkmak, mağaza incelemesini beklemek ve kullanıcıların güncellemesini
 * ummak gerekiyordu. Remote Config ile anahtar konsoldan anında döndürülebiliyor.
 *
 * ⚠️ Bu bir **gizlilik** çözümü değil, bir **yönetilebilirlik** çözümüdür.
 * Remote Config değerleri istemciye indiği için anahtar hâlâ cihazdan
 * çıkarılabilir. Gerçek koruma için isteklerin bir proxy backend üzerinden
 * geçmesi gerekir; o zaman anahtar hiç istemciye inmez.
 */
@Singleton
class AIRemoteConfig @Inject constructor() {

    private val remoteConfig: FirebaseRemoteConfig by lazy {
        FirebaseRemoteConfig.getInstance().apply {
            setConfigSettingsAsync(
                remoteConfigSettings {
                    // Debug'da anında görebilmek için sıfır; yayında 1 saat
                    // (Firebase'in istemci başına çekme kotasını aşmamak için).
                    minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 0 else 3600
                }
            )
            setDefaultsAsync(
                mapOf(
                    KEY_GROQ_API_KEY to "",
                    KEY_AI_ENABLED to true,
                    KEY_AI_MODEL to DEFAULT_MODEL,
                    KEY_AI_WEEKLY_QUOTA to DEFAULT_WEEKLY_QUOTA
                )
            )
        }
    }

    /**
     * Konsoldaki değerleri çeker ve etkinleştirir. Uygulama açılışında çağrılır.
     * Başarısız olursa son bilinen (veya varsayılan) değerler kullanılmaya devam eder.
     */
    fun fetchAndActivate() {
        remoteConfig.fetchAndActivate()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "Remote Config güncellendi (değişti mi: ${task.result})")
                } else {
                    Log.w(TAG, "Remote Config çekilemedi; mevcut değerlerle devam ediliyor")
                }
            }
    }

    /** Konsolda tanımlıysa Groq anahtarı, değilse null. */
    val groqApiKey: String?
        get() = remoteConfig.getString(KEY_GROQ_API_KEY).takeIf { it.isNotBlank() }

    /** AI özelliğini uzaktan kapatabilmek için (ör. kota aşımı, sağlayıcı arızası). */
    val isAiEnabled: Boolean
        get() = remoteConfig.getBoolean(KEY_AI_ENABLED)

    /**
     * Kullanılacak Groq modeli. Groq modelleri düzenli olarak kullanımdan kaldırıyor
     * (llama-3.1-8b-instant 16.08.2026'da kapandı ve tüm AI istekleri hata verdi);
     * konsoldan `ai_model` ile uygulama güncellemesi beklemeden değiştirilebilir.
     */
    val aiModel: String
        get() = remoteConfig.getString(KEY_AI_MODEL).takeIf { it.isNotBlank() } ?: DEFAULT_MODEL

    /** Ücretsiz kullanıcıların haftalık AI hakkı; konsoldan ayarlanabilir. */
    val weeklyQuota: Int
        get() = remoteConfig.getLong(KEY_AI_WEEKLY_QUOTA).toInt().coerceAtLeast(0)

    companion object {
        private const val TAG = "AIRemoteConfig"

        /** Firebase konsolunda oluşturulması gereken parametre adları. */
        const val KEY_GROQ_API_KEY = "groq_api_key"
        const val KEY_AI_ENABLED = "ai_enabled"
        const val KEY_AI_WEEKLY_QUOTA = "ai_weekly_quota"
        const val KEY_AI_MODEL = "ai_model"

        const val DEFAULT_MODEL = "openai/gpt-oss-20b"

        const val DEFAULT_WEEKLY_QUOTA = 2L
    }
}
