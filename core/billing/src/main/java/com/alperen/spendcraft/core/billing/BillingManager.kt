package com.alperen.spendcraft.core.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.alperen.spendcraft.core.premium.PremiumStateDataStore
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Google Play Billing entegrasyonu.
 *
 * Sorumluluklar:
 *  - Play ile bağlantı kurmak ve koparsa geri bağlanmak
 *  - Abonelik tekliflerini (fiyat, deneme süresi) çekmek
 *  - Satın alma akışını başlatmak
 *  - Satın alımı **onaylamak** (acknowledge)
 *  - Uygulama her ön plana geldiğinde gerçek durumu Play'den doğrulamak
 *
 * Acknowledge kritik: satın alma 3 gün içinde onaylanmazsa Google ödemeyi
 * otomatik olarak iade eder ve abonelik iptal olur.
 *
 * Premium durumu [PremiumStateDataStore]'a yazılır; orası yalnızca önbellektir,
 * doğruluk kaynağı burada yapılan `queryPurchasesAsync` sorgusudur.
 */
@Singleton
class BillingManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val premiumStateDataStore: PremiumStateDataStore
) : PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectionMutex = Mutex()

    private val _offers = MutableStateFlow<List<PremiumOffer>>(emptyList())
    val offers: StateFlow<List<PremiumOffer>> = _offers.asStateFlow()

    private val _events = MutableSharedFlow<BillingEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<BillingEvent> = _events.asSharedFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    // ------------------------------------------------------------------
    // Bağlantı
    // ------------------------------------------------------------------

    /**
     * Play'e bağlanmayı garanti eder. Zaten bağlıysa hemen döner.
     * Geçici hatalarda üstel bekleme ile birkaç kez dener.
     */
    private suspend fun ensureConnected(): Boolean = connectionMutex.withLock {
        if (billingClient.isReady) return@withLock true

        var backoffMillis = 1_000L
        repeat(MAX_CONNECTION_ATTEMPTS) { attempt ->
            val result = withTimeoutOrNull(CONNECTION_TIMEOUT_MILLIS) { startConnection() }

            if (result?.responseCode == BillingClient.BillingResponseCode.OK) {
                _isReady.value = true
                return@withLock true
            }

            // Cihazda Play Store yoksa / desteklenmiyorsa tekrar denemenin anlamı yok.
            if (result?.responseCode == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ||
                result?.responseCode == BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED
            ) {
                Log.w(TAG, "Billing bu cihazda kullanılamıyor: ${result.debugMessage}")
                _isReady.value = false
                return@withLock false
            }

            if (attempt < MAX_CONNECTION_ATTEMPTS - 1) {
                delay(backoffMillis)
                backoffMillis *= 2
            }
        }

        _isReady.value = false
        false
    }

    // suspendCancellableCoroutine: `suspendCoroutine` iptal edilemediği için
    // withTimeoutOrNull onu kesemez ve Play hiç yanıt vermezse bağlantı mutex'i
    // kalıcı olarak kilitli kalırdı.
    private suspend fun startConnection(): BillingResult = suspendCancellableCoroutine { continuation ->
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (continuation.isActive) continuation.resume(billingResult)
            }

            override fun onBillingServiceDisconnected() {
                _isReady.value = false
                // Yeniden bağlanma bir sonraki ensureConnected() çağrısında olur.
            }
        })
    }

    // ------------------------------------------------------------------
    // Ürünler
    // ------------------------------------------------------------------

    /**
     * Abonelik tekliflerini Play'den çeker. Paywall açılmadan önce çağrılmalı.
     */
    suspend fun refreshOffers() {
        if (!ensureConnected()) {
            _events.tryEmit(BillingEvent.Unavailable)
            return
        }

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                BillingProducts.ALL.map { productId ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                }
            )
            .build()

        val result = billingClient.queryProductDetails(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "Ürünler alınamadı: ${result.billingResult.debugMessage}")
            _events.tryEmit(BillingEvent.Error(result.billingResult.debugMessage))
            return
        }

        val offers = result.productDetailsList
            .orEmpty()
            .flatMap { it.toPremiumOffers() }
            // Kullanıcıya en ucuz dönemden başlayarak göster: aylık, sonra yıllık.
            .sortedBy { if (it.isMonthly) 0 else 1 }

        if (offers.isEmpty()) {
            Log.w(
                TAG,
                "Play hiç abonelik döndürmedi. Play Console'da ürünler aktif mi ve " +
                    "uygulama imzalı bir test kanalından mı yükleniyor?"
            )
        }
        _offers.value = offers
    }

    /**
     * Bir aboneliğin base plan / offer'larını UI modeline çevirir.
     * Ücretsiz deneme içeren teklif varsa onu tercih eder.
     */
    private fun ProductDetails.toPremiumOffers(): List<PremiumOffer> {
        val offerDetails = subscriptionOfferDetails ?: return emptyList()

        // Aynı base plan için birden fazla teklif olabilir (ör. deneme + normal).
        return offerDetails
            .groupBy { it.basePlanId }
            .mapNotNull { (_, offersForPlan) ->
                // Kullanıcı lehine olanı seç: ücretsiz denemesi olan teklif.
                val chosen = offersForPlan.maxByOrNull { it.freeTrialDays() ?: 0 } ?: return@mapNotNull null

                // Son ücretli faz = aboneliğin süregelen gerçek fiyatı.
                // İlk ücretli fazı almak, indirimli giriş fiyatı tanımlıysa
                // kullanıcıya kalıcı fiyatmış gibi düşük bir rakam gösterirdi.
                val paidPhase = chosen.pricingPhases.pricingPhaseList
                    .lastOrNull { it.priceAmountMicros > 0 }
                    ?: return@mapNotNull null

                PremiumOffer(
                    productId = productId,
                    title = name.ifBlank { title },
                    formattedPrice = paidPhase.formattedPrice,
                    billingPeriod = paidPhase.billingPeriod,
                    freeTrialDays = chosen.freeTrialDays(),
                    productDetails = this,
                    offerToken = chosen.offerToken
                )
            }
    }

    private fun ProductDetails.SubscriptionOfferDetails.freeTrialDays(): Int? {
        val trialPhase = pricingPhases.pricingPhaseList.firstOrNull { it.priceAmountMicros == 0L }
            ?: return null
        return trialPhase.billingPeriod.isoPeriodToDays()
    }

    // ------------------------------------------------------------------
    // Satın alma
    // ------------------------------------------------------------------

    /**
     * Satın alma akışını başlatır. Sonuç [onPurchasesUpdated] üzerinden gelir.
     *
     * @param activity Akışın üzerine açılacağı activity (Play'in şartı).
     */
    fun launchPurchase(activity: Activity, offer: PremiumOffer) {
        scope.launch {
            if (!ensureConnected()) {
                _events.tryEmit(BillingEvent.Unavailable)
                return@launch
            }

            val params = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                            .setProductDetails(offer.productDetails)
                            .setOfferToken(offer.offerToken)
                            .build()
                    )
                )
                .build()

            val result = billingClient.launchBillingFlow(activity, params)
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                _events.tryEmit(BillingEvent.Error(result.debugMessage))
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                scope.launch { processPurchases(purchases.orEmpty()) }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _events.tryEmit(BillingEvent.Cancelled)
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                // Kullanıcı zaten abone; durumu Play'den tazeleyip premium'u aç.
                scope.launch { refreshPurchases() }
            }

            else -> {
                _events.tryEmit(BillingEvent.Error(billingResult.debugMessage))
            }
        }
    }

    // ------------------------------------------------------------------
    // Durum doğrulama
    // ------------------------------------------------------------------

    /**
     * Play'deki gerçek abonelik durumunu okuyup premium bayrağını günceller.
     *
     * Uygulama her ön plana geldiğinde çağrılmalı: abonelik iptal, iade veya
     * ödeme hatası nedeniyle düşmüşse erişimin kapanmasını sağlayan tek yer
     * burasıdır. Aynı zamanda "Satın alımları geri yükle" akışını da karşılar
     * (yeni cihaz / yeniden kurulum).
     */
    suspend fun refreshPurchases() {
        if (!ensureConnected()) {
            // Bağlantı yoksa mevcut önbelleğe dokunma: çevrimdışı kullanıcının
            // premium'unu yanlışlıkla kapatmayalım.
            _events.tryEmit(BillingEvent.Unavailable)
            return
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        val result = billingClient.queryPurchasesAsync(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "Satın alımlar sorgulanamadı: ${result.billingResult.debugMessage}")
            return
        }

        processPurchases(result.purchasesList)
    }

    private suspend fun processPurchases(purchases: List<Purchase>) {
        val premiumPurchase = purchases.firstOrNull { purchase ->
            purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
                purchase.products.any { it in BillingProducts.ALL }
        }

        if (premiumPurchase == null) {
            val pending = purchases.any { it.purchaseState == Purchase.PurchaseState.PENDING }
            if (pending) {
                // Ödeme onay bekliyor (ör. havale). Henüz erişim verilmez.
                _events.tryEmit(BillingEvent.Pending)
            }
            premiumStateDataStore.setSubscription(
                isActive = false,
                productId = null,
                willAutoRenew = false
            )
            return
        }

        // Acknowledge edilmemişse et: 3 gün içinde yapılmazsa Google iade eder.
        if (!premiumPurchase.isAcknowledged) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(premiumPurchase.purchaseToken)
                .build()
            val ackResult = billingClient.acknowledgePurchase(ackParams)
            if (ackResult.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.e(TAG, "Satın alma onaylanamadı: ${ackResult.debugMessage}")
                // Erişimi yine de veriyoruz; bir sonraki refreshPurchases() tekrar dener.
            }
        }

        premiumStateDataStore.setSubscription(
            isActive = true,
            productId = premiumPurchase.products.firstOrNull(),
            willAutoRenew = premiumPurchase.isAutoRenewing
        )
        _events.tryEmit(BillingEvent.PremiumActivated)
    }

    /** Play Store'daki abonelik yönetimi sayfasının derin bağlantısı. */
    fun manageSubscriptionUrl(productId: String?): String {
        val base = "https://play.google.com/store/account/subscriptions"
        return if (productId != null) {
            "$base?sku=$productId&package=${context.packageName}"
        } else {
            base
        }
    }

    private companion object {
        const val TAG = "BillingManager"
        const val MAX_CONNECTION_ATTEMPTS = 3
        const val CONNECTION_TIMEOUT_MILLIS = 10_000L
    }
}

/** Paywall'ın kullanıcıya geri bildirim verebilmesi için tek seferlik olaylar. */
sealed interface BillingEvent {
    data object PremiumActivated : BillingEvent
    data object Cancelled : BillingEvent
    data object Pending : BillingEvent
    data object Unavailable : BillingEvent
    data class Error(val message: String) : BillingEvent
}

/**
 * "P3D", "P1W", "P1M", "P1Y" gibi ISO-8601 dönemleri gün sayısına çevirir.
 * Play deneme sürelerini bu formatta döndürür.
 */
internal fun String.isoPeriodToDays(): Int? {
    val match = Regex("^P(?:(\\d+)Y)?(?:(\\d+)M)?(?:(\\d+)W)?(?:(\\d+)D)?$").find(this) ?: return null
    val (years, months, weeks, days) = match.destructured
    val total = (years.toIntOrNull() ?: 0) * 365 +
        (months.toIntOrNull() ?: 0) * 30 +
        (weeks.toIntOrNull() ?: 0) * 7 +
        (days.toIntOrNull() ?: 0)
    return total.takeIf { it > 0 }
}
