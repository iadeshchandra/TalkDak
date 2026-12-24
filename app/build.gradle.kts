import java.util.Base64
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}
android {
    namespace = "app.talkdak.dialer"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.talkdak.dialer"
        minSdk = 28 // Linphone AAR needs Android 9+ (msAAudio)
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-phase1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Voice only: keep APK floor-proof on 2GB phones
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }
    flavorDimensions += "distribution"
    productFlavors {
        create("play") { dimension = "distribution" } // FCM push later
        create("foss") { dimension = "distribution"; applicationIdSuffix = ".foss" } // UnifiedPush/background, F-Droid-clean
    }
    signingConfigs {
        // Pinned shared DEBUG key (public, debug-only): every CI APK updates
        // in place on test phones instead of "app wasn't installed" from a
        // fresh per-run debug key. Never used for release/Play signing.
        getByName("debug") {
            val b64 = rootProject.file("debug.keystore.b64")
            if (b64.exists()) {
                val ks = layout.buildDirectory.file("debug.keystore").get().asFile
                ks.parentFile.mkdirs()
                ks.writeBytes(Base64.getMimeDecoder().decode(b64.readText()))
                storeFile = ks
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
                storeType = "PKCS12"
            }
        }
    }
    buildTypes {
        release { isMinifyEnabled = false } // enable after first device proof; keep stack traces honest
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    sourceSets {
        // Single source of truth: repo data/providers/*.json bundled as assets, no copy drift.
        getByName("main").assets.srcDirs("src/main/assets", "../data/providers")
    }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}
dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.media) // Linphone audio-focus handling
    implementation(libs.linphone)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
