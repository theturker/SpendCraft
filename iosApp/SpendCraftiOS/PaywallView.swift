//
//  PaywallView.swift
//  SpendCraftiOS
//
//  Abonelik satın alma ekranı.
//  Android karşılığı: app/.../feature/premium/ui/PaywallScreen.kt
//

import SwiftUI
import StoreKit

struct PaywallView: View {
    @Environment(\.dismiss) private var dismiss
    @StateObject private var store = StoreManager.shared

    @State private var selectedProductID: String?
    @State private var message: String?

    private var selectedProduct: Product? {
        store.products.first { $0.id == selectedProductID } ?? store.products.first
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    header
                    benefits
                    offers
                    ctaSection
                    terms
                }
                .padding(24)
            }
            .navigationTitle(NSLocalizedString("paywall.title", comment: "Premium"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark")
                    }
                    .accessibilityLabel(NSLocalizedString("common.close", comment: "Close"))
                }
            }
            .task {
                if store.products.isEmpty { await store.loadProducts() }
                selectedProductID = store.products.first?.id
            }
            // Satın alma tamamlandığında ekranı kapat.
            .onChange(of: store.isPremium) { isPremium in
                if isPremium { dismiss() }
            }
            .onChange(of: store.lastEvent) { event in
                guard let event else { return }
                message = Self.text(for: event)
                store.lastEvent = nil
            }
            .alert(
                message ?? "",
                isPresented: Binding(get: { message != nil }, set: { if !$0 { message = nil } })
            ) {
                Button("OK", role: .cancel) { message = nil }
            }
        }
    }

    // MARK: - Bölümler

    private var header: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(NSLocalizedString("paywall.headline", comment: "Headline"))
                .font(.title2.bold())
            Text(NSLocalizedString("paywall.subtitle", comment: "Subtitle"))
                .font(.subheadline)
                .foregroundColor(.secondary)
        }
    }

    private var benefits: some View {
        VStack(alignment: .leading, spacing: 12) {
            benefitRow("paywall.benefit.noads")
            benefitRow("paywall.benefit.budgets")
            benefitRow("paywall.benefit.ai")
            benefitRow("paywall.benefit.recurring")
            benefitRow("paywall.benefit.reports")
        }
    }

    private func benefitRow(_ key: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: "checkmark.circle.fill")
                .foregroundColor(.accentColor)
            Text(NSLocalizedString(key, comment: ""))
                .font(.body)
            Spacer(minLength: 0)
        }
    }

    @ViewBuilder
    private var offers: some View {
        if store.isLoadingProducts && store.products.isEmpty {
            HStack {
                Spacer()
                ProgressView()
                Spacer()
            }
        } else if store.products.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                Text(NSLocalizedString("paywall.unavailable", comment: "Unavailable"))
                    .font(.subheadline)
                    .foregroundColor(.red)
                Button(NSLocalizedString("paywall.retry", comment: "Retry")) {
                    Task { await store.loadProducts() }
                }
            }
        } else {
            VStack(spacing: 12) {
                ForEach(store.products, id: \.id) { product in
                    offerRow(product)
                }
            }
        }
    }

    private func offerRow(_ product: Product) -> some View {
        let isSelected = product.id == selectedProduct?.id
        return Button {
            selectedProductID = product.id
        } label: {
            HStack(spacing: 12) {
                Image(systemName: isSelected ? "largecircle.fill.circle" : "circle")
                    .foregroundColor(isSelected ? .accentColor : .secondary)
                VStack(alignment: .leading, spacing: 2) {
                    Text(store.periodLabel(for: product))
                        .font(.headline)
                        .foregroundColor(.primary)
                    if let days = store.freeTrialDays(for: product) {
                        Text(String(
                            format: NSLocalizedString("paywall.freetrial", comment: "Free trial"),
                            days
                        ))
                        .font(.caption)
                        .foregroundColor(.accentColor)
                    }
                }
                Spacer()
                // Fiyat asla elle biçimlendirilmez; App Store'dan yerelleştirilmiş gelir.
                Text(product.displayPrice)
                    .font(.headline)
                    .foregroundColor(.primary)
            }
            .padding(16)
            .overlay(
                RoundedRectangle(cornerRadius: 12)
                    .stroke(isSelected ? Color.accentColor : Color.secondary.opacity(0.3),
                            lineWidth: isSelected ? 2 : 1)
            )
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? [.isSelected] : [])
    }

    private var ctaSection: some View {
        VStack(spacing: 8) {
            Button {
                guard let product = selectedProduct else { return }
                Task { await store.purchase(product) }
            } label: {
                Group {
                    if store.isPurchasing {
                        ProgressView().tint(.white)
                    } else if let product = selectedProduct,
                              let days = store.freeTrialDays(for: product) {
                        Text(String(
                            format: NSLocalizedString("paywall.cta.trial", comment: "CTA with trial"),
                            days
                        ))
                    } else {
                        Text(NSLocalizedString("paywall.cta", comment: "CTA"))
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
            }
            .buttonStyle(.borderedProminent)
            .disabled(selectedProduct == nil || store.isPurchasing)

            Button(NSLocalizedString("paywall.restore", comment: "Restore")) {
                Task { await store.restorePurchases() }
            }
            .font(.subheadline)
        }
    }

    private var terms: some View {
        // App Store politikası: yenilenme ve iptal koşulları satın almadan önce görünmeli.
        Text(NSLocalizedString("paywall.terms", comment: "Terms"))
            .font(.caption)
            .foregroundColor(.secondary)
    }

    private static func text(for event: StoreEvent) -> String? {
        switch event {
        case .premiumActivated: return NSLocalizedString("paywall.msg.activated", comment: "")
        case .restored:         return NSLocalizedString("paywall.msg.restored", comment: "")
        case .nothingToRestore: return NSLocalizedString("paywall.msg.nothing", comment: "")
        case .pending:          return NSLocalizedString("paywall.msg.pending", comment: "")
        case .failed:           return NSLocalizedString("paywall.msg.error", comment: "")
        case .cancelled:        return nil
        }
    }
}

#Preview {
    PaywallView()
}
