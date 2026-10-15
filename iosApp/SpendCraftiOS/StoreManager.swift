//
//  StoreManager.swift
//  SpendCraftiOS
//
//  StoreKit 2 abonelik yönetimi.
//  Android karşılığı: core/billing/BillingManager.kt
//

import Foundation
import StoreKit

/// App Store Connect'te tanımlı ürünler.
///
/// Not: Android'de aylık ürünün kimliği `premium_monthly`. Apple'da o kimlik
/// hesaptaki başka bir uygulama tarafından kullanıldığı ve ürün kimlikleri
/// hesap genelinde benzersiz olup silinse bile geri alınamadığı için iOS'ta
/// farklı bir kimlik kullanmak zorunda kaldık.
enum StoreProducts {
    static let premiumMonthly = "masraftakip_premium_monthly"

    /// Premium erişimi sağlayan tüm ürünler.
    static let all: [String] = [premiumMonthly]
}

/// Paywall'ın kullanıcıya geri bildirim verebilmesi için tek seferlik olaylar.
enum StoreEvent: Equatable {
    case premiumActivated
    case cancelled
    case pending
    case restored
    case nothingToRestore
    case failed
}

/// Google Play Billing entegrasyonunun iOS karşılığı.
///
/// Sorumluluklar:
///  - Ürünleri (fiyat, deneme süresi) App Store'dan çekmek
///  - Satın alma akışını başlatmak
///  - **`Transaction.updates`'i dinlemek** — StoreKit 2'de `finish()` edilmemiş
///    işlemler buradan gelir; Android'deki `acknowledge`'ın karşılığıdır.
///    Dinlenmezse işlem tekrar tekrar teslim edilir.
///  - Uygulama her ön plana geldiğinde gerçek yetkilendirmeyi doğrulamak
///
/// Premium durumu `UserDefaults`'a yazılır ama orası yalnızca önbellektir;
/// doğruluk kaynağı `Transaction.currentEntitlements`'tır.
@MainActor
final class StoreManager: ObservableObject {

    static let shared = StoreManager()

    @Published private(set) var products: [Product] = []
    @Published private(set) var isPremium: Bool = false
    @Published private(set) var isLoadingProducts: Bool = false
    @Published private(set) var isPurchasing: Bool = false
    @Published var lastEvent: StoreEvent?

    /// Dönem sonunda yenilenecek mi? İptal edilmişse false.
    @Published private(set) var willAutoRenew: Bool = false

    private var updatesTask: Task<Void, Never>?

    private init() {
        // Önbellekten başla ki uygulama açılışında bir kare reklamlı görünmesin.
        isPremium = UserDefaults.standard.bool(forKey: "isPremium")
    }

    deinit {
        updatesTask?.cancel()
    }

    // MARK: - Yaşam döngüsü

    /// Uygulama açılışında bir kez çağrılır.
    func start() {
        listenForTransactions()
        Task {
            await refreshPurchasedProducts()
            await loadProducts()
        }
    }

    /// StoreKit 2'de satın almalar uygulama dışında da tamamlanabilir (App Store'dan
    /// devam eden ödeme, aile paylaşımı, iade). Bu dinleyici açılışta başlatılmazsa
    /// o işlemler hiçbir zaman `finish()` edilmez ve tekrar tekrar teslim edilir.
    private func listenForTransactions() {
        updatesTask?.cancel()
        updatesTask = Task.detached(priority: .background) {
            for await update in Transaction.updates {
                guard case .verified(let transaction) = update else { continue }
                await transaction.finish()
                await MainActor.run {
                    Task { await StoreManager.shared.refreshPurchasedProducts() }
                }
            }
        }
    }

    // MARK: - Ürünler

    func loadProducts() async {
        isLoadingProducts = true
        defer { isLoadingProducts = false }

        do {
            let fetched = try await Product.products(for: StoreProducts.all)
            products = fetched.sorted { $0.price < $1.price }
            if products.isEmpty {
                print("⚠️ StoreKit hiç ürün döndürmedi. App Store Connect'te ürün hazır mı, " +
                      "cihaz sandbox hesabıyla mı giriş yapmış?")
            }
        } catch {
            print("❌ Ürünler alınamadı: \(error.localizedDescription)")
        }
    }

    // MARK: - Satın alma

    func purchase(_ product: Product) async {
        isPurchasing = true
        defer { isPurchasing = false }

        do {
            let result = try await product.purchase()

            switch result {
            case .success(let verification):
                guard case .verified(let transaction) = verification else {
                    // İmza doğrulaması başarısız — erişim verme.
                    lastEvent = .failed
                    return
                }
                // Android'deki acknowledge karşılığı: bitirilmeyen işlem tekrar teslim edilir.
                await transaction.finish()
                await refreshPurchasedProducts()
                lastEvent = .premiumActivated

            case .userCancelled:
                lastEvent = .cancelled

            case .pending:
                // Ör. "Satın Alma İzni İste". Onaylanana kadar erişim verilmez.
                lastEvent = .pending

            @unknown default:
                lastEvent = .failed
            }
        } catch {
            print("❌ Satın alma hatası: \(error.localizedDescription)")
            lastEvent = .failed
        }
    }

    /// "Satın alımları geri yükle" — App Store'un zorunlu tuttuğu akış.
    func restorePurchases() async {
        do {
            try await AppStore.sync()
        } catch {
            print("⚠️ AppStore.sync başarısız: \(error.localizedDescription)")
        }
        await refreshPurchasedProducts()
        lastEvent = isPremium ? .restored : .nothingToRestore
    }

    // MARK: - Durum doğrulama

    /// Gerçek yetkilendirmeyi okuyup premium bayrağını günceller.
    ///
    /// Açılışta ve uygulama her ön plana geldiğinde çağrılmalı: abonelik iptal,
    /// iade veya ödeme hatası nedeniyle düştüyse erişimin kapanmasını sağlayan
    /// tek yer burasıdır.
    func refreshPurchasedProducts() async {
        var active = false
        var autoRenew = false

        for await entitlement in Transaction.currentEntitlements {
            guard case .verified(let transaction) = entitlement else { continue }
            guard StoreProducts.all.contains(transaction.productID) else { continue }
            if transaction.revocationDate != nil { continue }
            if let expiration = transaction.expirationDate, expiration < Date() { continue }
            active = true
        }

        // Yenilenme bilgisi ayrı bir API'den geliyor; abonelik iptal edildiğinde
        // dönem sonuna kadar erişim sürer ama willAutoRenew false olur.
        if active, let product = products.first(where: { $0.id == StoreProducts.premiumMonthly }),
           let statuses = try? await product.subscription?.status {
            for status in statuses ?? [] {
                if case .verified(let info) = status.renewalInfo {
                    autoRenew = info.willAutoRenew
                }
            }
        }

        isPremium = active
        willAutoRenew = autoRenew
        persist(active)
    }

    private func persist(_ premium: Bool) {
        UserDefaults.standard.set(premium, forKey: "isPremium")
        // Reklam katmanı da aynı bayrağı okuyor.
        AdsManager.shared.updatePremiumState(premium)
    }

    #if DEBUG
    /// Yalnızca debug derlemelerinde: satın alma yapmadan premium'u aç/kapa.
    /// Reklamsız sürümü ve premium'a özel ekranları cihazda test edebilmek için.
    /// Release derlemesinde bu kod hiç derlenmez.
    func setDebugPremium(_ enabled: Bool) {
        isPremium = enabled
        willAutoRenew = enabled
        persist(enabled)
    }
    #endif

    // MARK: - Yardımcılar

    /// App Store abonelik yönetimi sayfası.
    var manageSubscriptionsURL: URL? {
        URL(string: "https://apps.apple.com/account/subscriptions")
    }

    /// Ürünün ücretsiz deneme süresi (gün); tanımlı değilse nil.
    func freeTrialDays(for product: Product) -> Int? {
        guard let offer = product.subscription?.introductoryOffer,
              offer.paymentMode == .freeTrial else { return nil }
        return offer.period.days
    }

    /// "Aylık" / "Yıllık" gibi okunabilir dönem etiketi.
    func periodLabel(for product: Product) -> String {
        guard let period = product.subscription?.subscriptionPeriod else { return "" }
        switch period.unit {
        case .month where period.value == 1:
            return NSLocalizedString("paywall.period.monthly", comment: "Monthly")
        case .year where period.value == 1:
            return NSLocalizedString("paywall.period.yearly", comment: "Yearly")
        default:
            return "\(period.value)"
        }
    }
}

private extension Product.SubscriptionPeriod {
    /// Dönemi gün sayısına çevirir (deneme süresini göstermek için).
    var days: Int {
        switch unit {
        case .day: return value
        case .week: return value * 7
        case .month: return value * 30
        case .year: return value * 365
        @unknown default: return value
        }
    }
}
