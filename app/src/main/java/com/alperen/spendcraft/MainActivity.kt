package com.alperen.spendcraft

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.activity.enableEdgeToEdge
import android.content.res.Configuration
import com.alperen.spendcraft.navigation.AppNavHost
import com.alperen.spendcraft.core.ui.SpendCraftTheme
import com.alperen.spendcraft.reminder.ReminderScheduler
import com.alperen.spendcraft.feature.onboarding.OnboardingScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    
    override fun attachBaseContext(newBase: Context?) {
        super.attachBaseContext(com.alperen.spendcraft.core.ui.LocaleHelper.setLocale(newBase!!, com.alperen.spendcraft.core.ui.LocaleHelper.getLanguage(newBase)))
    }
    
    @Inject
    lateinit var firstLaunchHelper: FirstLaunchHelper

    @Inject
    lateinit var analytics: com.alperen.spendcraft.core.analytics.SpendCraftAnalytics
    
    // GoogleAuthService removed - auth is disabled
    // Billing removed - no in-app purchases on Android (like iOS)
    
    // googleSignInResult removed - auth is disabled
    
    // googleSignInLauncher removed - auth is disabled
    
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            ReminderScheduler.scheduleDaily(this)
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Modern edge-to-edge display için enableEdgeToEdge kullan
        enableEdgeToEdge()

        com.alperen.spendcraft.core.ui.AndroidAdConsent.gather(this) {
            com.google.android.gms.ads.MobileAds.initialize(applicationContext) {}
        }
        
        // Window ayarları - Safe area için
        WindowCompat.setDecorFitsSystemWindows(window, false)
        
        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val themeMode by ThemeHelper.getThemeMode(context).collectAsState(initial = ThemeMode.SYSTEM)
            // DataStore okumasi asenkron. Baslangic degeri `true` verildiginde her
            // soguk aciliste, deger diskten gelene kadar onboarding ekrani bir an
            // gorunuyordu. `null` = "henuz bilinmiyor": bu sirada bos yuzey cizilir.
            val isFirstLaunch: Boolean? by firstLaunchHelper.isFirstLaunch
                .collectAsState(initial = null)
            
            // Calculate isDarkMode based on theme mode
            val systemInDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
            val isDarkMode = when (themeMode) {
                ThemeMode.SYSTEM -> systemInDarkTheme
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            
            // currentAuthScreen removed - auth is disabled
            
            // Google Auth Service removed - auth is disabled
            // Billing removed - no in-app purchases on Android (like iOS)
            
            // Google Sign-In result handling removed - auth is disabled

            SpendCraftTheme(darkTheme = isDarkMode) {
                // Sistem barlarının rengini ve ikon renklerini ayarla
                val view = LocalView.current
                val backgroundColor = MaterialTheme.colorScheme.background
                val isLightTheme = !isDarkMode
                
                // isLightTheme değiştiğinde sistem barlarını güncelle
                LaunchedEffect(isLightTheme, backgroundColor) {
                    val window = (view.context as ComponentActivity).window
                    
                    window.statusBarColor = backgroundColor.toArgb()
                    window.navigationBarColor = backgroundColor.toArgb()
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = isLightTheme
                        isAppearanceLightNavigationBars = isLightTheme
                    }
                }
                
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (isFirstLaunch) {
                        // Ilk acilis mi henuz bilinmiyor; ekrani bos birak.
                        null -> Unit

                        true -> {
                            // iOS'taki OnboardingView
                            OnboardingScreen(
                                onFinish = {
                                    // Mark first launch as completed
                                    analytics.logOnboardingCompleted()
                                    scope.launch {
                                        firstLaunchHelper.setFirstLaunchCompleted()
                                    }
                                }
                            )
                        }
                        false -> {
                            // Authentication tamamen devre dışı - kullanıcılar direkt ana ekrana girer
                            AppNavHost()
                        }
                    }
                }
            }
            
            // Request notification permission on Android 13+ (splash sonrası)
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    if (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        ReminderScheduler.scheduleDaily(context as MainActivity)
                    }
                } else {
                    ReminderScheduler.scheduleDaily(context as MainActivity)
                }
            }
        }
    }
    
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        
        // Screen size değişikliklerini handle et
        when (newConfig.screenLayout and Configuration.SCREENLAYOUT_SIZE_MASK) {
            Configuration.SCREENLAYOUT_SIZE_SMALL -> {
                // Küçük ekran
            }
            Configuration.SCREENLAYOUT_SIZE_NORMAL -> {
                // Normal ekran
            }
            Configuration.SCREENLAYOUT_SIZE_LARGE -> {
                // Büyük ekran
            }
            Configuration.SCREENLAYOUT_SIZE_XLARGE -> {
                // Çok büyük ekran
            }
        }
    }
}
