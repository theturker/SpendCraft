package com.alperen.spendcraft.core.analytics

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Uygulamanın huni (funnel) olayları.
 *
 * Neden tipli bir sarmalayıcı: olay adları tek yerde durur, çağrı yerlerinde
 * yazım hatası olamaz ve hangi olayların var olduğu tek bakışta görülür.
 *
 * Kapsam bilinçli olarak dar tutuldu — "her şeyi logla" yerine, kullanıcı
 * kaybının nerede olduğunu gösterecek asgari huni:
 *
 *   uygulama açılış -> onboarding bitti -> **ilk işlem** -> tekrar eden kullanım
 *                                                 -> paywall -> satın alma
 *
 * Buradaki en kritik metrik [logFirstTransaction]: bir bütçe uygulamasında
 * "ilk işlemini ekleyen kullanıcı" aktivasyon eşiğidir; bunu geçmeyen kullanıcı
 * neredeyse hiç geri dönmez.
 */
@Singleton
class SpendCraftAnalytics @Inject constructor(
    @ApplicationContext context: Context,
    private val logger: AnalyticsLogger
) {
    private val prefs = context.getSharedPreferences("analytics_state", Context.MODE_PRIVATE)

    fun logOnboardingCompleted() = logger.logEvent(ONBOARDING_COMPLETED)

    /**
     * Her işlem eklemede çağrılır. İlk kez ekleniyorsa ayrıca aktivasyon olayını
     * bir defaya mahsus gönderir.
     */
    fun logTransactionAdded(isIncome: Boolean) {
        logger.logEvent(
            TRANSACTION_ADDED,
            mapOf("type" to if (isIncome) "income" else "expense")
        )
        logFirstTransaction()
    }

    private fun logFirstTransaction() {
        if (prefs.getBoolean(KEY_FIRST_TRANSACTION_LOGGED, false)) return
        prefs.edit { putBoolean(KEY_FIRST_TRANSACTION_LOGGED, true) }
        logger.logEvent(FIRST_TRANSACTION_ADDED)
    }

    fun logBudgetCreated() = logger.logEvent(BUDGET_CREATED)

    fun logPaywallViewed(source: String) =
        logger.logEvent(PAYWALL_VIEWED, mapOf("source" to source))

    fun logPurchaseStarted(productId: String) =
        logger.logEvent(PURCHASE_STARTED, mapOf("product_id" to productId))

    fun logPurchaseCompleted(productId: String?) =
        logger.logEvent(PURCHASE_COMPLETED, mapOf("product_id" to (productId ?: "unknown")))

    fun logPurchaseFailed(reason: String) =
        logger.logEvent(PURCHASE_FAILED, mapOf("reason" to reason))

    private companion object {
        const val KEY_FIRST_TRANSACTION_LOGGED = "first_transaction_logged"

        const val ONBOARDING_COMPLETED = "onboarding_completed"
        const val FIRST_TRANSACTION_ADDED = "first_transaction_added"
        const val TRANSACTION_ADDED = "transaction_added"
        const val BUDGET_CREATED = "budget_created"
        const val PAYWALL_VIEWED = "paywall_viewed"
        const val PURCHASE_STARTED = "purchase_started"
        const val PURCHASE_COMPLETED = "purchase_completed"
        const val PURCHASE_FAILED = "purchase_failed"
    }
}
