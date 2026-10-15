//
//  AIHistoryStore.swift
//  SpendCraftiOS
//
//  Kullanıcının aldığı AI önerilerinin geçmişi.
//

import Foundation

/// Geçmişte alınmış tek bir AI önerisi.
struct AIHistoryItem: Identifiable, Codable, Equatable {
    let id: UUID
    let date: Date
    /// `AdviceType.rawValue` — başlığı yerelleştirebilmek için tip olarak saklanır,
    /// böylece kullanıcı dili değiştirdiğinde geçmiş de doğru dilde görünür.
    let typeRawValue: String
    let content: String

    init(id: UUID = UUID(), date: Date = Date(), typeRawValue: String, content: String) {
        self.id = id
        self.date = date
        self.typeRawValue = typeRawValue
        self.content = content
    }

    var type: AdviceType? { AdviceType(rawValue: typeRawValue) }

    /// `AdviceType.rawValue` zaten yerelleştirme anahtarı ("ai.expense.analysis" gibi),
    /// bu yüzden başlık doğrudan ondan çözülüyor.
    var title: String {
        guard type != nil else {
            return NSLocalizedString("ai.history.item.fallback", comment: "AI suggestion")
        }
        return NSLocalizedString(typeRawValue, comment: "Advice type title")
    }
}

/// AI geçmişini cihazda saklar.
///
/// Neden Core Data değil: uygulamanın Core Data modeline yeni bir varlık eklemek
/// model sürümü ve geçiş (migration) gerektirir. Geçmiş, kaybı kritik olmayan
/// yardımcı bir veri; bunun için mevcut modeli riske atmaya değmez. Basit bir
/// JSON dosyası hem taşınabilir hem de geçiş gerektirmez.
@MainActor
final class AIHistoryStore: ObservableObject {

    static let shared = AIHistoryStore()

    /// Sınırsız büyümesin: en yeni bu kadar kayıt tutulur.
    private static let maxItems = 100

    @Published private(set) var items: [AIHistoryItem] = []

    private let fileURL: URL

    private init() {
        let dir = FileManager.default
            .urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        fileURL = dir.appendingPathComponent("ai_history.json")
        load()
    }

    // MARK: - Okuma / yazma

    private func load() {
        guard let data = try? Data(contentsOf: fileURL) else { return }
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        items = (try? decoder.decode([AIHistoryItem].self, from: data)) ?? []
    }

    private func persist() {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        guard let data = try? encoder.encode(items) else { return }
        try? data.write(to: fileURL, options: .atomic)
    }

    // MARK: - Değiştirme

    /// Yeni bir öneri kaydeder (en üste).
    func add(type: AdviceType, content: String) {
        let trimmed = content.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }

        items.insert(
            AIHistoryItem(typeRawValue: type.rawValue, content: trimmed),
            at: 0
        )
        if items.count > Self.maxItems {
            items = Array(items.prefix(Self.maxItems))
        }
        persist()
    }

    func delete(at offsets: IndexSet) {
        items.remove(atOffsets: offsets)
        persist()
    }

    func deleteAll() {
        items.removeAll()
        persist()
    }
}
