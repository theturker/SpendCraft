//
//  AIRemoteConfig.swift
//  SpendCraftiOS
//
//  AI ayarlarının uzaktan yönetimi (Firebase Remote Config).
//  Android karşılığı: core/ai/AIRemoteConfig.kt
//

import Foundation
import FirebaseRemoteConfig

/// Groq anahtarı ve AI ayarlarını Firebase konsolundan okur.
///
/// Neden: anahtar daha önce koda gömülüydü. Değiştirmek için yeni sürüm çıkıp
/// App Store incelemesini beklemek ve kullanıcıların güncellemesini ummak
/// gerekiyordu. Remote Config ile anahtar konsoldan anında döndürülebiliyor.
///
/// ⚠️ Bu bir **gizlilik** değil **yönetilebilirlik** çözümü. Değer istemciye
/// indiği için anahtar hâlâ cihazdan çıkarılabilir. Gerçek koruma için istekler
/// bir proxy backend üzerinden geçmeli; o zaman anahtar hiç istemciye inmez.
final class AIRemoteConfig {

    static let shared = AIRemoteConfig()

    /// Firebase konsolunda oluşturulan parametre adları.
    private enum Key {
        static let groqApiKey = "groq_api_key"
        static let aiEnabled = "ai_enabled"
        static let weeklyQuota = "ai_weekly_quota"
        static let model = "ai_model"
    }

    /// Groq modelleri düzenli olarak kullanımdan kalkıyor (llama-3.1-8b-instant
    /// 16.08.2026'da kapandı ve tüm AI istekleri hata verdi). Konsoldan `ai_model`
    /// ile güncelleme beklemeden değiştirilebilir.
    static let defaultModel = "openai/gpt-oss-20b"

    private let remoteConfig: RemoteConfig

    private init() {
        remoteConfig = RemoteConfig.remoteConfig()

        let settings = RemoteConfigSettings()
        // Debug'da anında görebilmek için sıfır; yayında 1 saat (Firebase'in
        // istemci başına çekme kotasını aşmamak için).
        #if DEBUG
        settings.minimumFetchInterval = 0
        #else
        settings.minimumFetchInterval = 3600
        #endif
        remoteConfig.configSettings = settings

        remoteConfig.setDefaults([
            Key.groqApiKey: "" as NSObject,
            Key.aiEnabled: true as NSObject,
            Key.model: Self.defaultModel as NSObject,
            Key.weeklyQuota: 2 as NSObject
        ])
    }

    /// Konsoldaki değerleri çeker ve etkinleştirir. Uygulama açılışında çağrılır.
    /// Başarısız olursa son bilinen (veya varsayılan) değerlerle devam edilir.
    func fetchAndActivate() {
        remoteConfig.fetchAndActivate { status, error in
            if let error {
                print("⚠️ Remote Config çekilemedi: \(error.localizedDescription)")
                return
            }
            print("✅ Remote Config: \(status == .successFetchedFromRemote ? "sunucudan güncellendi" : "önbellekten")")
        }
    }

    /// Konsolda tanımlıysa Groq anahtarı, değilse nil.
    var groqApiKey: String? {
        let value = remoteConfig[Key.groqApiKey].stringValue
        return value.isEmpty ? nil : value
    }

    /// AI özelliğini uzaktan kapatabilmek için (ör. kota aşımı, sağlayıcı arızası).
    var isAiEnabled: Bool {
        remoteConfig[Key.aiEnabled].boolValue
    }

    /// Ücretsiz kullanıcıların haftalık AI hakkı; konsoldan ayarlanabilir.
    var weeklyQuota: Int {
        max(0, remoteConfig[Key.weeklyQuota].numberValue.intValue)
    }

    /// Kullanılacak Groq modeli; konsolda boşsa varsayılan.
    var aiModel: String {
        let value = remoteConfig[Key.model].stringValue
        return value.isEmpty ? Self.defaultModel : value
    }
}
