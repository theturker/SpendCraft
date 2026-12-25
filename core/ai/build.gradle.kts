plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("kotlin-kapt")
    id("dagger.hilt.android.plugin")
}

android {
    namespace = "com.alperen.spendcraft.core.ai"
    compileSdk = 36

    defaultConfig {
        minSdk = 24
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    buildFeatures {
        // AIRemoteConfig, debug'da fetch araligini sifirlamak icin BuildConfig.DEBUG okuyor
        buildConfig = true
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

    // Firebase Remote Config - Groq anahtari uzaktan yonetiliyor
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.config.ktx)

    // Security
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    
    // Hilt
    implementation("com.google.dagger:hilt-android:2.48")
    kapt("com.google.dagger:hilt-android-compiler:2.48")

    testImplementation("junit:junit:4.13.2")
}
