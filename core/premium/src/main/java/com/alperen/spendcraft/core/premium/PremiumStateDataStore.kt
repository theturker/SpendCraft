package com.alperen.spendcraft.core.premium

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.premiumDataStore: DataStore<Preferences> by preferencesDataStore(name = "premium_state")

/**
 * Premium durumunu DataStore ile yönetir.
 *
 * Not: buradaki değer yalnızca bir **önbellektir**. Tek doğruluk kaynağı Google
 * Play'dir; uygulama her ön plana geldiğinde BillingManager satın alımları
 * yeniden sorgulayıp burayı günceller. Böylece abonelik iptal/iade edildiğinde
 * premium erişimi de kapanır.
 */
@Singleton
class PremiumStateDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.premiumDataStore

    companion object {
        private val IS_PREMIUM = booleanPreferencesKey("is_premium")
        private val PREMIUM_EXPIRY_EPOCH = longPreferencesKey("premium_expiry_epoch")
        private val ACTIVE_PRODUCT_ID = stringPreferencesKey("active_product_id")
        private val WILL_AUTO_RENEW = booleanPreferencesKey("will_auto_renew")
    }

    val isPremium: Flow<Boolean> = dataStore.data.map { preferences ->
        val isFlagPremium = preferences[IS_PREMIUM] ?: false
        val expiry = preferences[PREMIUM_EXPIRY_EPOCH] ?: 0L
        isFlagPremium || expiry > System.currentTimeMillis()
    }

    /** Kullanıcının satın aldığı ürün (ör. aylık abonelik) — Ayarlar ekranı için. */
    val activeProductId: Flow<String?> = dataStore.data.map { it[ACTIVE_PRODUCT_ID] }

    /** Abonelik dönem sonunda yenilenecek mi? İptal edilmişse false. */
    val willAutoRenew: Flow<Boolean> = dataStore.data.map { it[WILL_AUTO_RENEW] ?: false }

    suspend fun setPremium(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[IS_PREMIUM] = enabled
            if (!enabled) {
                preferences.remove(ACTIVE_PRODUCT_ID)
                preferences[WILL_AUTO_RENEW] = false
            }
        }
    }

    /**
     * Play'den gelen abonelik durumunu yazar. BillingManager tarafından çağrılır.
     */
    suspend fun setSubscription(
        isActive: Boolean,
        productId: String?,
        willAutoRenew: Boolean
    ) {
        dataStore.edit { preferences ->
            preferences[IS_PREMIUM] = isActive
            preferences[WILL_AUTO_RENEW] = willAutoRenew
            if (isActive && productId != null) {
                preferences[ACTIVE_PRODUCT_ID] = productId
            } else {
                preferences.remove(ACTIVE_PRODUCT_ID)
            }
        }
    }

    suspend fun grantPremiumForDays(days: Int) {
        val millis = days.toLong() * 24L * 60L * 60L * 1000L
        val expiry = System.currentTimeMillis() + millis
        dataStore.edit { preferences ->
            preferences[PREMIUM_EXPIRY_EPOCH] = expiry
        }
    }

    /**
     * Anlık premium durumu.
     *
     * (Önceki hali, DataStore'da ne yazarsa yazsın her zaman `false` dönüyordu.)
     */
    suspend fun getPremiumStatus(): Boolean = isPremium.first()
}
