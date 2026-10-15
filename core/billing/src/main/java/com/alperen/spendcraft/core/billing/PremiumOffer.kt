package com.alperen.spendcraft.core.billing

import com.android.billingclient.api.ProductDetails

/**
 * Paywall'da gösterilecek tek bir abonelik teklifi.
 *
 * Fiyat metni Play'den yerelleştirilmiş olarak gelir (`formattedPrice`);
 * uygulama içinde asla elle para birimi biçimlendirmesi yapılmamalı.
 */
data class PremiumOffer(
    val productId: String,
    val title: String,
    /** Örn. "₺49,99" — Play'den geldiği gibi, yerelleştirilmiş. */
    val formattedPrice: String,
    /** ISO-8601 dönem, örn. "P1M" (aylık) veya "P1Y" (yıllık). */
    val billingPeriod: String,
    /** Ücretsiz deneme gün sayısı; teklif tanımlı değilse null. */
    val freeTrialDays: Int?,
    val productDetails: ProductDetails,
    val offerToken: String
) {
    val isMonthly: Boolean get() = billingPeriod == "P1M"
    val isYearly: Boolean get() = billingPeriod == "P1Y"
}
