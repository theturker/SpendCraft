//
//  AIHistoryView.swift
//  SpendCraftiOS
//
//  Geçmiş AI önerileri.
//

import SwiftUI

struct AIHistoryView: View {
    @Environment(\.dismiss) private var dismiss
    @StateObject private var store = AIHistoryStore.shared
    @State private var showClearConfirm = false

    var body: some View {
        NavigationStack {
            Group {
                if store.items.isEmpty {
                    emptyState
                } else {
                    list
                }
            }
            .navigationTitle(NSLocalizedString("ai.history.title", comment: "AI history"))
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundColor(.secondary)
                    }
                    .accessibilityLabel(NSLocalizedString("common.close", comment: "Close"))
                }
                if !store.items.isEmpty {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button(role: .destructive) {
                            showClearConfirm = true
                        } label: {
                            Image(systemName: "trash")
                        }
                        .accessibilityLabel(NSLocalizedString("ai.history.clear", comment: "Clear history"))
                    }
                }
            }
            .confirmationDialog(
                NSLocalizedString("ai.history.clear.confirm", comment: "Clear all?"),
                isPresented: $showClearConfirm,
                titleVisibility: .visible
            ) {
                Button(NSLocalizedString("ai.history.clear", comment: "Clear"), role: .destructive) {
                    store.deleteAll()
                }
                Button(NSLocalizedString("common.cancel", comment: "Cancel"), role: .cancel) {}
            }
        }
    }

    private var list: some View {
        List {
            ForEach(store.items) { item in
                NavigationLink {
                    AIHistoryDetailView(item: item)
                } label: {
                    row(item)
                }
            }
            .onDelete { store.delete(at: $0) }
        }
        .listStyle(.insetGrouped)
    }

    private func row(_ item: AIHistoryItem) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: item.type?.icon ?? "sparkles")
                .font(.system(size: 18))
                .foregroundColor(.accentColor)
                .frame(width: 28, height: 28)

            VStack(alignment: .leading, spacing: 4) {
                Text(item.title)
                    .font(.subheadline.weight(.semibold))
                Text(item.content)
                    .font(.caption)
                    .foregroundColor(.secondary)
                    .lineLimit(2)
                Text(item.date.formatted(date: .abbreviated, time: .shortened))
                    .font(.caption2)
                    .foregroundColor(.secondary)
            }
        }
        .padding(.vertical, 4)
    }

    private var emptyState: some View {
        VStack(spacing: 12) {
            Image(systemName: "clock.arrow.circlepath")
                .font(.system(size: 44))
                .foregroundColor(.secondary)
            Text(NSLocalizedString("ai.history.empty.title", comment: "No history"))
                .font(.headline)
            Text(NSLocalizedString("ai.history.empty.subtitle", comment: "Explanation"))
                .font(.subheadline)
                .foregroundColor(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 40)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// Tek bir geçmiş önerinin tam metni.
struct AIHistoryDetailView: View {
    let item: AIHistoryItem

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 10) {
                    Image(systemName: item.type?.icon ?? "sparkles")
                        .foregroundColor(.accentColor)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.title)
                            .font(.headline)
                        Text(item.date.formatted(date: .long, time: .shortened))
                            .font(.caption)
                            .foregroundColor(.secondary)
                    }
                }

                Divider()

                Text(item.content)
                    .font(.body)
                    .textSelection(.enabled)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(20)
        }
        .navigationTitle(item.title)
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                ShareLink(item: item.content) {
                    Image(systemName: "square.and.arrow.up")
                }
            }
        }
    }
}

#Preview {
    AIHistoryView()
}
