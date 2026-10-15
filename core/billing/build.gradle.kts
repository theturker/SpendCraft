plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.alperen.spendcraft.core.billing"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.minSdk.get().toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":core:common"))
    // PremiumOffer/BillingManager tuketicileri premium state'i de goruyor
    api(project(":core:premium"))

    // Play Billing - Google Play en az 7.0.0 istiyor.
    // PremiumOffer public API'sinde ProductDetails gectigi icin `api`.
    api(libs.play.billing.ktx)
    
    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    
    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    
    // Coroutines
    implementation(libs.kotlinx.coroutines.core)
}
