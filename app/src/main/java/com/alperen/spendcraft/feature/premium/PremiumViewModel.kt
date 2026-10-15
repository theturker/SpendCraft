package com.alperen.spendcraft.feature.premium

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alperen.spendcraft.core.billing.BillingEvent
import com.alperen.spendcraft.core.billing.BillingManager
import com.alperen.spendcraft.core.billing.PremiumOffer
import com.alperen.spendcraft.core.analytics.SpendCraftAnalytics
import com.alperen.spendcraft.core.premium.PremiumStateDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Premium/abonelik durumunun tek sahibi.
 *
 * Play ile konuşan her şey [BillingManager]'da; burası yalnızca UI'ın ihtiyaç
 * duyduğu durumu toplar ve kullanıcı eylemlerini iletir.
 */
@HiltViewModel
class PremiumViewModel @Inject constructor(
    private val billingManager: BillingManager,
    private val premiumStateDataStore: PremiumStateDataStore,
    private val analytics: SpendCraftAnalytics
) : ViewModel() {

    val isPremium: StateFlow<Boolean> = premiumStateDataStore.isPremium
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val activeProductId: StateFlow<String?> = premiumStateDataStore.activeProductId
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val willAutoRenew: StateFlow<Boolean> = premiumStateDataStore.willAutoRenew
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val offers: StateFlow<List<PremiumOffer>> = billingManager.offers

    private val _uiState = MutableStateFlow(PaywallUiState())
    val uiState: StateFlow<PaywallUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            billingManager.events.collect { event ->
                _uiState.value = when (event) {
                    BillingEvent.PremiumActivated -> {
                        analytics.logPurchaseCompleted(activeProductId.value)
                        _uiState.value.copy(isPurchasing = false, message = PaywallMessage.Activated)
                    }

                    BillingEvent.Cancelled -> {
                        analytics.logPurchaseFailed("cancelled")
                        _uiState.value.copy(isPurchasing = false, message = null)
                    }

                    BillingEvent.Pending ->
                        _uiState.value.copy(isPurchasing = false, message = PaywallMessage.Pending)

                    BillingEvent.Unavailable ->
                        _uiState.value.copy(isPurchasing = false, message = PaywallMessage.Unavailable)

                    is BillingEvent.Error -> {
                        analytics.logPurchaseFailed("error")
                        _uiState.value.copy(isPurchasing = false, message = PaywallMessage.Error)
                    }
                }
            }
        }
        refresh()
    }

    /**
     * Play'deki gerçek durumu tazeler. Uygulama her ön plana geldiğinde ve
     * paywall açıldığında çağrılır; abonelik iptal edildiyse erişimin kapanmasını
     * sağlayan yer burasıdır.
     */
    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            billingManager.refreshPurchases()
            billingManager.refreshOffers()
            _uiState.value = _uiState.value.copy(isLoading = false)
        }
    }

    fun purchase(activity: Activity, offer: PremiumOffer) {
        analytics.logPurchaseStarted(offer.productId)
        _uiState.value = _uiState.value.copy(isPurchasing = true, message = null)
        billingManager.launchPurchase(activity, offer)
    }

    /** Paywall acildiginda bir kez cagrilir. */
    fun onPaywallShown(source: String) = analytics.logPaywallViewed(source)

    /** "Satın alımları geri yükle" — yeni cihaz / yeniden kurulum için. */
    fun restorePurchases() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, message = null)
            billingManager.refreshPurchases()
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                message = if (isPremium.value) PaywallMessage.Restored else PaywallMessage.NothingToRestore
            )
        }
    }

    fun manageSubscriptionUrl(): String = billingManager.manageSubscriptionUrl(activeProductId.value)

    /**
     * Yalnizca debug derlemelerinde: premium'u satin alma yapmadan ac/kapa.
     * Reklamsiz surumu ve premium'a ozel ekranlari cihazda test edebilmek icin.
     * Release'de cagrilmaz -- cagiran UI BuildConfig.DEBUG ile korunuyor.
     */
    fun setDebugPremium(enabled: Boolean) {
        if (!com.alperen.spendcraft.BuildConfig.DEBUG) return
        viewModelScope.launch {
            premiumStateDataStore.setPremium(enabled)
        }
    }

    fun consumeMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }
}

data class PaywallUiState(
    val isLoading: Boolean = false,
    val isPurchasing: Boolean = false,
    val message: PaywallMessage? = null
)

enum class PaywallMessage {
    Activated,
    Restored,
    NothingToRestore,
    Pending,
    Unavailable,
    Error
}
