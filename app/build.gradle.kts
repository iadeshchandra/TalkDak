import java.util.Base64
import java.util.Properties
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
        versionCode = 10000
        versionName = "1.0.0"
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
        // Release key: local keystore.properties (gitignored) first, then
        // TD_* environment variables in CI. Never commit the keystore.
        create("release") {
            val propsFile = rootProject.file("keystore.properties")
            val props = Properties()
            if (propsFile.exists()) {
                propsFile.inputStream().use { props.load(it) }
            }
            val propsPath = props.getProperty("storeFile")
            val envPath = System.getenv("TD_KEYSTORE_PATH")
            when {
                propsPath != null -> {
                    storeFile = rootProject.file(propsPath)
                    storePassword = props.getProperty("storePassword")
                    keyAlias = props.getProperty("keyAlias")
                    keyPassword = props.getProperty("keyPassword")
                }
                envPath != null -> {
                    storeFile = rootProject.file(envPath)
                    storePassword = System.getenv("TD_KEYSTORE_PASSWORD")
                    keyAlias = System.getenv("TD_KEY_ALIAS")
                    keyPassword = System.getenv("TD_KEY_PASSWORD")
                }
            }
        }
    }
    buildTypes {
        release {
            // R8 on for release: smaller APK, no readable class names.
            // Rules in proguard-rules.pro (Linphone/Telecom keeps).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro")
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            } else if (System.getenv("TD_ALLOW_DEBUG_RELEASE") == "1") {
                // Explicit local escape hatch only; never set in CI/store.
                logger.warn("TD WARNING: TD_ALLOW_DEBUG_RELEASE=1 - release build uses the PUBLIC debug key. Do NOT distribute.")
                signingConfig = signingConfigs.getByName("debug")
            } else {
                // Fail closed (anti-clone) ONLY when a release task is
                // actually requested: the debug key is public, so a
                // debug-signed "release" could be re-signed by anyone and
                // update over real installs. No keystore = no release.
                // Debug/unit-test/Appetize CI must still run without secrets.
                val wantsRelease = gradle.startParameter.taskNames.any {
                    it.contains("Release", ignoreCase = true) ||
                    it.contains("bundle", ignoreCase = true)
                }
                if (wantsRelease) {
                    throw GradleException(
                        "TalkDak release signing not configured (TD_KEYSTORE_PATH / keystore.properties). " +
                        "Refusing to sign a release with the public debug key. See docs/OFFICIAL.md.")
                }
                logger.warn("TD WARNING: release signing not configured; debug tasks only.")
                signingConfig = signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
            isDebuggable = true
        }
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
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.zxing.core)
    debugImplementation(libs.androidx.compose.ui.tooling.preview)
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
