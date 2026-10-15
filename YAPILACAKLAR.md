# SpendCraft — Yapılacaklar

Aylık reklamsız abonelik modeline geçiş ve canlıdaki sorunların kapatılması için
yol haritası. Kod tarafında tamamlananlar ve **senin yapman gerekenler** ayrı
bölümlerde.

> `docs/` klasörü GitHub Pages olarak yayınlandığı için bu dosya kökte duruyor.

---

## 0. ŞU AN YAPILMASI GEREKEN: Groq anahtarı geçersiz

Firebase'deki `groq_api_key` değerini doğrudan Groq'a karşı test ettim:

```
HTTP 401 — invalid_api_key
```

Boru hattında sorun yok: Remote Config hem emülatörde hem senin cihazında
çalışıyor (`AIRemoteConfig: Remote Config güncellendi` log'u ikisinde de var).
Anahtar uygulamaya **ulaşıyor**, Groq onu **reddediyor**.

- [ ] Groq konsolundan yeni bir anahtar üret
- [ ] Firebase → Remote Config → `groq_api_key` → yapıştır → **Yayınla**
- [ ] Uygulamayı yeniden aç (debug'da fetch aralığı 0, anında gelir)

Artık `GroqClient` HTTP durum kodunu logluyor; bir daha olursa
`adb logcat | grep GroqClient` tek satırda sebebi söyler.

---

## 0. iOS'u mağazaya atmadan önce — sıra önemli

✅ **iOS artık Groq anahtarını Remote Config'ten okuyor** — gömülü anahtar iki
platformdan da kaldırıldı. CocoaPods engeli aşıldı (aşağıya bak).

Anahtar döndürme sırası:
1. Groq'tan **yeni** anahtar al
2. Firebase → Remote Config → `groq_api_key` = yeni anahtar → **Yayınla**
3. **Ancak ondan sonra** eski anahtarı Groq'ta iptal et

Her iki uygulama da aynı parametreyi okur; ayrı sürüm çıkmaya gerek yok.

### iOS gönderimi için kalanlar

- [ ] **Sürüm numarasını artır** — şu an `MARKETING_VERSION 2.0`, build `8`.
      Aynı sürümle tekrar gönderilemez.
- [ ] **App Store Connect'te uygulama adını değiştir.** Binary artık
      "Cüzdan Takip" diyor ama mağaza listesi hâlâ "Masraf Takip 2026: Gelir Gider".
      Tutarsızlık incelemede sorun çıkarabilir.
- [ ] **Aboneliği "Add for Review" ile ekle** — hâlâ *Prepare for Submission*.
      İlk abonelik grubu yeni uygulama sürümüyle birlikte gönderilmeli.
- [ ] App Privacy formunu satın alma için güncelle.
- [ ] (Android için de) `versionCode`/`versionName` artır — şu an 18 / 2.0.0.

---

## 0. Önce bunu oku: sıralama

Aboneliği açmadan önce yapılması gerekenler var. Önerilen sıra:

1. **Migration hotfix'ini yayınla.** Veri kaybeden bir bütçe uygulaması hiçbir
   monetizasyonu taşımaz.
2. **Analytics verisi topla (2–3 hafta).** Kullanıcının nerede düştüğünü
   görmeden paywall koymak, neyin dönüşmediğini de göremeyeceğin anlamına gelir.
3. **AI'yı ya çalıştır ya kaldır.** Şu an her deneyen kullanıcı hata görüyor.
4. **Sonra abonelik.**

---

## 1. Android

### 1.1 Play Console — durum (8 Eyl 2026 itibarıyla)

Ürünler **zaten vardı**, yeni oluşturmaya gerek kalmadı. Gerçek ürün kimlikleri:

| Ürün Kimliği | Ad | Durum |
|---|---|---|
| `premium_monthly` | Aylık Abonelik | Etkin, 174 ülke/bölge |
| `premium_yearly` | Yıllık Abonelik | 1 temel plan |
| `ai_weekly` | Haftalık AI Raporları | 1 temel plan |

Kod bu kimliklere göre güncellendi ([`BillingProducts.kt`](core/billing/src/main/java/com/alperen/spendcraft/core/billing/BillingProducts.kt)).

**Yapıldı:**
- [x] `premium_monthly` / `monthly` temel planının fiyatları güncellendi ve kaydedildi:
      **Türkiye ₺79,00** · **ABD $2,99** · Almanya/Avusturya €3,09 · Avustralya AUD 4,59
      (177 ülke USD 2,99 tabanından dönüştürüldü, Türkiye elle 79'a çekildi)
- [x] `freetrial-7d` teklifi oluşturuldu: 7 gün ücretsiz deneme, "Yeni müşteri edinme"

**Senin yapman gerekenler:**
- [ ] **`freetrial-7d` teklifini "Etkinleştir"** — şu an *Taslak*. Aboneliğin
      altındaki teklife girip Etkinleştir'e basman yeterli.
- [ ] **Euro fiyatı kararı.** Euro ülkelerinde fiyat €3,09 çıktı, €2,99 değil.
      Sebep: KDV. Toplu fiyat diyaloğu girilen rakamı **KDV hariç** alıyor,
      üstüne ülkenin KDV'sini ekliyor (Almanya %19, Fransa %20, İtalya %22...).
      Tam €2,99 istiyorsan her euro ülkesini tek tek düzenlemek gerekiyor
      (~20 ülke). Söyle, yapayım.
- [ ] (Opsiyonel) `premium_yearly` fiyatını da güncelle — ona dokunmadım.

⚠️ **Not:** Toplu "Set prices" diyaloğu KDV **hariç** rakam alır; satır içindeki
kalem (✏️) ikonu ise **nihai fiyatı** alır. Bu yüzden ₺79 girince ₺94,99 çıkmıştı;
satır içi düzenlemeyle ₺79,00'a sabitlendi.

### 1.2 Test

- [ ] **Internal testing kanalına imzalı bir sürüm yükle.**
      Debug build'de Play **hiç ürün döndürmez** — paywall boş görünür,
      bu normaldir. Billing yalnızca Play'den yüklenmiş, imzalı sürümde çalışır.
- [ ] Satın alma akışını test et: paywall → satın al → reklamların kapandığını gör.
- [ ] **Uygulamayı sil, tekrar kur, "Satın alımları geri yükle" ile premium'un
      geri geldiğini doğrula.** (Ayarlar → Abonelik)
- [ ] Play'den aboneliği iptal et → uygulamayı arka plandan öne al →
      premium'un kapandığını doğrula. (Her `onResume`'da Play'e sorulur.)

### 1.3 Yayın öncesi

- [ ] 🔴 **Ödeme profilinde vergi bilgisi eksik.** Ödeme profili sayfasında iki uyarı:
      *"Ödemenizin bir sonraki ödeme döngüsüne dahil edilmesi için lütfen vergi
      bilgilerinizi girin"* ve *"vergi stopajının doğru tutarda kesilebilmesi için
      İrlanda vergi bilgilerinizi gönderin"*. Bu çözülmeden ödeme alınamaz.
      Vergi/finansal bilgi olduğu için bunu **sen girmelisin**.
      (Mevcut bakiye ₺427,81; son ödeme 15 Tem'de ₺424,95.)
- [ ] **Gizlilik politikasını** abonelik için güncelle.
- [ ] **Data Safety formunu** güncelle (satın alma geçmişi toplanıyor mu vb.).
- [ ] `versionCode`/`versionName` artır: [`app/build.gradle.kts`](app/build.gradle.kts)
- [ ] Migration hotfix'i ile birlikte çık — bu sürüm veri kaybını kapatıyor.

### 1.4 Teknik borç (kodda, ben yapmadım)

- [ ] **`signingConfig` yok.** Release imzalama elle yapılıyor; CI'a geçince sorun olur.
- [x] ~~Billing 7.1.1~~ → **8.0.0'a yükseltildi.** Play Console politika uyarısı:
      *"Uygulamada Google Play Faturalandırma Kitaplığı'nın 8.0.0 veya sonraki bir
      sürümünün kullanılması gerekir"* — son tarih **1 Kasım 2026**, ve o tarihten
      sonra *bu sorunu taşıyan güncellemeler reddediliyor*. Kod 8.0.0 ile sorunsuz
      derleniyor, API değişikliği gerekmedi.
- [ ] **Tema seçici UI'ı yok.** `ThemeHelper`, `ThemeMode` ve
      `showThemeDialog` state'i var ama hiçbir ekran göstermiyor — kullanıcı
      Açık/Koyu seçemiyor. Bottom bar artık uygulama temasını doğru takip
      ediyor, sadece seçim arayüzü eksik.
- [ ] **Uygulama sistem teması değişimine anında tepki vermiyor.**
      `MainActivity.attachBaseContext` içindeki `LocaleHelper.setLocale`
      sarmalayıcısı `Configuration`'ı donduruyor; tema ancak uygulama yeniden
      başlayınca değişiyor.
- [ ] **`iosApp/Pods` hâlâ git index'inde** (8182 dosyanın 7460'ı).
      `.gitignore`'a eklendi ama index'ten çıkarılmadı:
      ```bash
      git rm -r --cached iosApp/Pods
      ```
- [ ] **Firebase Auth / Firestore / play-services-auth bağımlılıkları duruyor**
      ama Android'de auth kapalı — ölü ağırlık, kaldırılabilir.
- [ ] **`WRITE_EXTERNAL_STORAGE` / `READ_EXTERNAL_STORAGE`** hâlâ manifest'te.

---

## 2. iOS

iOS tarafında **hiç StoreKit kodu yok** — tek bir referans bile bulunmuyor.
Android'de kurulan yapının birebir karşılığını yazman gerekiyor.

### 2.1 App Store Connect — durum (8 Eyl 2026 itibarıyla)

**Paid Apps Agreement: Active** (23 Mar – 13 Eki 2026), banka hesabı bağlı
(Türkiye Garanti Bankası, TRY / royalty USD). Endişelendiğim engel yokmuş.

**Yapıldı:**
- [x] Subscription Group: **Premium** (id 22369097)
- [x] Abonelik: **Aylık Premium**, 1 ay, Apple ID 6809858071
- [x] **Ürün Kimliği: `masraftakip_premium_monthly`**
- [x] 175 ülke/bölge açık
- [x] Fiyat: **Türkiye ₺79,99** · **ABD $2,99** · **Euro ülkeleri €2,99** · İngiltere £2,99
- [x] Yerelleştirme (Türkçe): "Premium" / "Reklamsız, sınırsız bütçe ve AI önerileri."
- [x] Introductory Offer: **7 gün ücretsiz** (1 hafta), 8 Eyl 2026'dan itibaren, bitiş tarihi yok

⚠️ **Ürün kimliği Android'den farklı olmak zorunda kaldı.** `premium_monthly`
denendi, Apple *"The Product ID you entered is already being used by another
subscription"* dedi — hesabındaki başka bir uygulama o kimliği kullanmış.
Apple ürün kimlikleri hesap genelinde benzersiz ve silinse bile geri
kullanılamıyor. Bu yüzden:

| Platform | Aylık ürün kimliği |
|---|---|
| Android | `premium_monthly` |
| iOS | `masraftakip_premium_monthly` |

StoreKit kodunu yazarken bu kimliği kullan.

**Kalan (senin/kodun):**
- [ ] **Review Information → Screenshot** zorunlu. Paywall ekranının görüntüsü
      gerekiyor; iOS paywall'ı henüz yazılmadığı için bu adım koda bağlı.
- [ ] İlk abonelik grubu **yeni bir uygulama sürümüyle birlikte** incelemeye
      gönderilmeli (App Store Connect böyle uyarıyor).
- [ ] (Opsiyonel) Yıllık abonelik — yalnızca aylık oluşturuldu.
- [ ] (Opsiyonel) İngilizce yerelleştirme — yalnızca Türkçe eklendi.
- [ ] Paid Apps sözleşmesi **13 Eki 2026**'da bitiyor, yenilenmesi gerekebilir.

### 2.2 Kod — yazıldı

- [x] [`StoreManager.swift`](iosApp/SpendCraftiOS/StoreManager.swift) — StoreKit 2
  - `Product.products(for:)`, `product.purchase()`
  - **`Transaction.updates` dinleyicisi açılışta başlatılıyor** (Android'deki
    `acknowledge` karşılığı; yapılmazsa işlemler tekrar tekrar teslim edilir)
  - `Transaction.currentEntitlements` ile açılışta ve uygulama öne geldiğinde
    doğrulama (`scenePhase == .active`)
  - `AppStore.sync()` → satın alımları geri yükle
  - Premium bayrağı `AdsManager.shared.updatePremiumState` ile reklam katmanına
    aktarılıyor (önceden hiçbir yerden `true` yapılmıyordu)
- [x] [`PaywallView.swift`](iosApp/SpendCraftiOS/PaywallView.swift) — fiyat
      `product.displayPrice` ile, elle biçimlendirme yok
- [x] Ayarlar → **Abonelik** bölümü: Premium'a geç / Aboneliği yönet /
      Satın alımları geri yükle
- [x] Türkçe + İngilizce yerelleştirme dizeleri
- [x] [`Products.storekit`](iosApp/Products.storekit) — mağazasız test için
      StoreKit yapılandırması, scheme'e bağlandı
- [x] Simülatörde doğrulandı: paywall "Aylık / İlk 7 gün ücretsiz / $2.99" ve
      çalışan CTA ile render ediliyor
- [x] **Review Information ekran görüntüsü ve notu App Store Connect'e yüklendi**

⚠️ Not: `StoreManager.swift` ve `PaywallView.swift` projeye elle kaydedildi.
Proje yalnızca `Resources` klasörünü senkronize ediyor, diğer Swift dosyaları
`project.pbxproj`'da tek tek listeleniyor — yeni dosya eklerken bunu unutma.

ℹ️ DEBUG'a özel iki kolaylık eklendi (yayına çıkmaz):
`-showPaywall` başlatma argümanı doğrudan paywall'ı açar ve o modda bildirim
izni istemi atlanır. Ekran görüntüsü/QA için.

**Kalan:**
- [ ] **"Add for Review"e basılmadı.** Abonelik *Prepare for Submission*
      durumunda; ilk grup yeni bir uygulama sürümüyle birlikte gönderilmeli.
- [ ] Ayarlar'daki Abonelik bölümü derleniyor ama simülatörde görsel olarak
      doğrulanmadı (oraya ulaşmak dokunma gerektiriyordu).
- [ ] Sandbox hesabıyla gerçek satın alma testi.

### 2.3 iOS'ta ayrıca

- [ ] `AuthManager.deleteAccount` var ama Android'de karşılığı yok — iki platform
      arasında hesap silme davranışı tutarsız.
- [ ] Android'de düzelttiğim CSV hatalarının iOS karşılığı var mı kontrol et
      (`ExportManager.swift`) — özellikle ondalık ayracı ve `Type` sütunu.

---

## 3. Her iki platform

### 3.1 AI özelliği — Remote Config'e taşındı

**Düzeltme:** Daha önce "AI tamamen ölü, her çağrı hata veriyor" demiştim. **Yanlıştı.**
`AIKeyManager.getGroqApiKey()` gövdesi depolamayı yok sayıp doğrudan gömülü bir
anahtar döndürüyordu; yani AI çalışıyordu. `setGroqApiKey` çağrılmıyor diye
sonuca atlamıştım, fonksiyonun gövdesini okumamıştım.

**Yapıldı (Android):**
- [x] Gömülü Groq anahtarı koddan kaldırıldı
- [x] [`AIRemoteConfig.kt`](core/ai/src/main/java/com/alperen/spendcraft/core/ai/AIRemoteConfig.kt)
      — Firebase Remote Config; anahtar, açık/kapalı bayrağı ve haftalık kota
- [x] `AIKeyManager` sırası: Remote Config → cihazda şifreli değer → yok
- [x] Uygulama açılışında `fetchAndActivate()`
- [x] Firebase konsolunda parametreler oluşturuldu (**taslak, yayınlanmadı**):
      `groq_api_key` (boş), `ai_enabled` (true), `ai_weekly_quota` (2)

**Senin yapman gerekenler:**
- [ ] 🔴 **Anahtarı döndür (rotate).** Eski anahtar git geçmişinde ve yayınlanmış
      APK/IPA'ların içinde. Groq konsolundan yeni anahtar üret, eskisini iptal et.
- [ ] Firebase → Remote Config → `groq_api_key` değerine **yeni** anahtarı yapıştır
      ve **"Pubblica modifiche" (Yayınla)** de. Anahtarı ben giremem.
- [ ] iOS'ta anahtar hâlâ [`AIManager.swift`](iosApp/SpendCraftiOS/AIManager.swift)
      içinde gömülü — aşağıya bak.

⚠️ Remote Config anahtarı **gizlemez**, yalnızca **döndürülebilir** yapar. Değer
istemciye indiği için hâlâ çıkarılabilir. Gerçek koruma proxy backend ile olur.

### 3.1b iOS Remote Config — çözüldü

`pod install`, CocoaPods 1.16.2'nin Xcode'un yeni proje formatını (`objectVersion 71`)
tanımaması yüzünden çalışmıyordu. Çözüm: `project.pbxproj`'daki `objectVersion`
geçici olarak gem'in tanıdığı `77`'ye çekildi, `pod install` çalıştırıldı, sonra
`71`'e geri alındı. Proje dosyası son halinde 71.

- [x] `Firebase/RemoteConfig` (12.4.0) kuruldu
- [x] [`AIRemoteConfig.swift`](iosApp/SpendCraftiOS/AIRemoteConfig.swift) — Android'deki
      `AIRemoteConfig.kt` ile aynı parametreler
- [x] `AIManager` gömülü anahtarı bıraktı; anahtar yoksa veya `ai_enabled=false`
      ise istek hiç yapılmıyor
- [x] Uygulama açılışında `fetchAndActivate()`

⚠️ CocoaPods'u ileride güncellersen bu geçici numaraya gerek kalmaz. Şimdilik
yeni bir pod eklerken aynı adımı tekrarlaman gerekir.

### 3.1c AI öneri geçmişi — eklendi (iki platform)

Kullanıcının aldığı AI önerileri saklanıyor; AI önerileri ekranının **sağ üstündeki
saat ikonundan** geçmişe ulaşılıyor.

- iOS: [`AIHistoryStore.swift`](iosApp/SpendCraftiOS/AIHistoryStore.swift) +
  [`AIHistoryView.swift`](iosApp/SpendCraftiOS/AIHistoryView.swift)
- Android: [`AIHistoryStore.kt`](feature/ai/src/main/java/com/alperen/spendcraft/feature/ai/AIHistoryStore.kt) +
  [`AIHistoryScreen.kt`](feature/ai/src/main/java/com/alperen/spendcraft/feature/ai/AIHistoryScreen.kt)

Liste, detay, tek tek silme ve tümünü silme var; en yeni 100 kayıt tutuluyor.

ℹ️ **Neden Core Data/Room değil:** yeni bir varlık/tablo, model sürümü ve
migration gerektirirdi. Geçmiş kaybı kritik olmayan yardımcı bir veri; mevcut
şemayı riske atmamak için iki platformda da JSON dosyası kullanıldı.

### 3.2 Analytics

Kod tarafı hazır ([`SpendCraftAnalytics.kt`](core/analytics/src/main/java/com/alperen/spendcraft/core/analytics/SpendCraftAnalytics.kt)),
Firebase'de bakman gerekenler:

- [ ] **`first_transaction_added`** — aktivasyon metriği. Bir bütçe uygulamasında
      ilk işlemini eklemeyen kullanıcı neredeyse hiç geri dönmez. Asıl izlenecek sayı bu.
- [ ] `onboarding_completed` → `first_transaction_added` dönüşüm oranı
- [ ] `paywall_viewed` → `purchase_completed` dönüşüm oranı
- [ ] D1 / D7 retention
- [ ] iOS'ta aynı event adlarını kullan ki iki platform karşılaştırılabilsin

### 3.3 Ürün kararları

- [ ] **Reklamsız'ı tek başına satma.** Zayıf bir teklif. AI + sınırsız bütçe +
      reklamsız'ı tek pakette birleştir.
- [ ] **7 gün ücretsiz deneme koy.**
- [ ] **Interstitial reklamları gözden geçir.** AI ve Export ekranlarında 5 saniye
      sonra tam ekran reklam çıkıyor
      ([`AdMobInterstitial.kt`](core/ui/src/main/java/com/alperen/spendcraft/core/ui/AdMobInterstitial.kt)).
      Tutunmamış bir kullanıcı tabanı için agresif; churn üretiyor olabilir.

---

## 4. Kodda tamamlananlar (referans)

Bunlar yapıldı, tekrar uğraşma:

### Veri kaybı
- Eksik `MIGRATION_5_6` ve `MIGRATION_6_7` yazıldı
- `fallbackToDestructiveMigration()` kaldırıldı (sessiz veri silme)
- `MIGRATION_4_TO_5`'te unutulan `recurring_rules.lastRunEpoch` onarıldı
- `DbModule.onCreate` içindeki ikinci Room instance'ı kaldırıldı
- `exportSchema = true` + `data/db/schemas/` (artık migration doğrulanabilir)
- `MigrationTest` baştan yazıldı (öncekisi derlenmiyordu)

### Abonelik
- `core/billing` modülü sıfırdan yazıldı (bağlantı, teklifler, satın alma,
  acknowledge, `onResume`'da doğrulama)
- `rememberIsPremium()` gerçek duruma bağlandı (sabit `false` idi)
- `PremiumGate` artık `isPremium`'u dikkate alıyor
- Paywall ekranı + Ayarlar'da Abonelik bölümü

### Bottom bar
- Tema uygulamanın kendi temasından türetiliyor (`isSystemInDarkTheme()` değil)
- `Role.Tab` + `selectableGroup()` — TalkBack seçili sekmeyi duyuruyor
- Haptik kullanıcı ayarına saygı duyuyor
- `selectedIcon` gerçekten kullanılıyor
- Etiketler 8sp → 10sp; büyük yazı tipi ölçeğinde (>1.3×) etiketler gizlenip
  ikona yer açılıyor, bar kırılmıyor
- Bildirim rozeti

### İkonlar
Bozuk vektörler doğru Material path verisiyle yeniden yazıldı:
`ic_done_all_vector` (bildirimler sağ üst), `ic_savings`, `ic_savings_vector`,
`ic_trophy_vector`, `ic_pie_chart_vector`, `ic_wallet_vector`,
`ic_whatshot_vector`, `ic_local_fire_department_vector`, `ic_pills_fill`.

Bottom bar ikonları `SFSymbolsTabBar` içindeki elle yazılmış vektörlerden
(dişli 13 köşeli bir çokgendi) `core:ui` drawable'larına geçirildi.

### Diğer hatalar
- **CSV dışa/içe aktarım bozuktu:** `Type` sütunu tanınmıyordu (tüm gelirler gider
  oluyordu) ve Türkçe cihazda `%.2f` virgül üretip satırları bozuyordu
  (içe aktarımda tüm satırlar sessizce atlanıyordu)
- **`assembleRelease` kırıktı** — varsayılan dilde eksik 15 string
- **Her soğuk açılışta onboarding bir an görünüyordu**
- Tekrarlayan işlem editöründe Kaydet butonu kalıcı olarak devre dışıydı
- Ölü kod temizliği: `core/ads`, `core/recurring`, `core/ai` kopyaları,
  `FirebaseAnalyticsService`, derlenmeyen iki test dosyası
