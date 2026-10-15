package com.alperen.spendcraft.core.billing

/**
 * Play Console'da tanımlanan abonelik ürünleri.
 *
 * Buradaki id'ler Play Console > Monetize > Subscriptions altındaki
 * "Product ID" alanlarıyla birebir aynı olmalı. Aylık plan için tek bir
 * subscription ürünü + tek bir base plan yeterli; ücretsiz deneme ve indirimli
 * giriş fiyatı base plan'a bağlı "offer" olarak tanımlanır ve koda dokunmadan
 * Play Console'dan değiştirilebilir.
 */
object BillingProducts {

    /** Aylık reklamsız + premium abonelik. */
    const val PREMIUM_MONTHLY = "premium_monthly"

    /** Yıllık plan (opsiyonel; Play Console'da tanımlanınca otomatik listelenir). */
    const val PREMIUM_YEARLY = "premium_yearly"

    /** Premium erişimi sağlayan tüm ürünler. */
    val ALL = listOf(PREMIUM_MONTHLY, PREMIUM_YEARLY)
}
