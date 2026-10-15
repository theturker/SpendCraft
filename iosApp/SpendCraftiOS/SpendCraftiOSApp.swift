import SwiftUI
import BackgroundTasks
import Firebase

@main
struct SpendCraftiOSApp: App {
    let persistenceController = CoreDataStack.shared

    // Abonelik durumunun tek dogruluk kaynagi. StoreKit 2'de Transaction.updates
    // dinleyicisi acilista baslatilmazsa, uygulama disinda tamamlanan islemler
    // (bekleyen odeme, aile paylasimi, iade) hicbir zaman finish() edilmez ve
    // tekrar tekrar teslim edilir.
    @Environment(\.scenePhase) private var scenePhase
    
    init() {
        // Configure Firebase
        FirebaseApp.configure()
        
        // Initialize Google Mobile Ads
        AdsManager.shared.initializeAds()
        
        // Seed initial data on first launch
        CoreDataStack.shared.seedInitialData()
        
        // Register background tasks for recurring transactions
        RecurringAutomationManager.shared.registerBackgroundTasks()
        
        // Request notification authorization on first launch
        // (-showPaywall ile baslatildiginda atlanir: ekran goruntusu alirken
        //  izin diyalogu paywall'in ustunu kapatiyor. Yalnizca DEBUG.)
        var skipsPermissionPrompt = false
        #if DEBUG
        skipsPermissionPrompt = ProcessInfo.processInfo.arguments.contains("-showPaywall")
            || ProcessInfo.processInfo.arguments.contains("-showAIHistory")
        #endif
        if !skipsPermissionPrompt {
            Task {
                _ = await NotificationManager.shared.requestAuthorization()
            }
        }
        
        // Preload interstitial ads for better UX (hemen yükle)
        DispatchQueue.main.async {
            print("📱 App started - Preloading interstitial ads...")
            AdsManager.shared.loadInterstitialAd()
        }

        // AI ayarlarini (Groq anahtari, kota, acik/kapali) konsoldan cek.
        AIRemoteConfig.shared.fetchAndActivate()

        // StoreKit dinleyicisini baslat ve mevcut yetkilendirmeyi dogrula.
        Task { @MainActor in
            StoreManager.shared.start()
        }
    }

    var body: some Scene {
        WindowGroup {
            RootView()
                .environment(\.managedObjectContext, persistenceController.container.viewContext)
                .onAppear {
                    // Schedule background task on app launch
                    RecurringAutomationManager.shared.scheduleBackgroundTask()
                    
                    // Schedule all notifications
                    NotificationManager.shared.scheduleAllNotifications()
                    
                    // Clear app icon badge on app open
                    NotificationManager.shared.clearBadge()
                    
                    // Preload interstitial ad if needed
                    AdsManager.shared.loadInterstitialAd()
                }
                .onChange(of: scenePhase) { phase in
                    // Uygulama one geldiginde abonelik durumunu Apple'dan tazele:
                    // iptal/iade sonrasi erisimin kapanmasini saglayan yer burasi.
                    if phase == .active {
                        Task { await StoreManager.shared.refreshPurchasedProducts() }
                    }
                }
        }
    }
}
