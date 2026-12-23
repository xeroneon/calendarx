plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// P0 ships a debug APK; the release lane injects -PversionCode / -PversionName
// (the plan's release contract) without editing this file.
val injectedVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
val injectedVersionName = project.findProperty("versionName") as String?

// Release signing comes from Gradle -P properties or CALENDARX_* environment
// variables supplied at build time (never committed). Values are read in-process
// and never logged.
fun signingValue(property: String, env: String): String? =
    (project.findProperty(property) as String?)?.takeIf { it.isNotBlank() }
        ?: System.getenv(env)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("signingStoreFile", "CALENDARX_KEYSTORE_PATH")
val releaseStorePassword = signingValue("signingStorePassword", "CALENDARX_KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("signingKeyAlias", "CALENDARX_KEY_ALIAS")
val releaseKeyPassword = signingValue("signingKeyPassword", "CALENDARX_KEY_PASSWORD")
val hasReleaseSigning = listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { !it.isNullOrBlank() }

android {
    namespace = "dev.calendarx.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.calendarx.app"
        minSdk = 26
        targetSdk = 36
        versionCode = injectedVersionCode ?: 2
        versionName = injectedVersionName ?: "0.2.0-p2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Release signing config: keystore path/passwords/alias come from the
        // build environment or -P properties; the repo never stores secrets.
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources.excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1")
    }
}

// Build guardrails from the wrapper's proven UnifiedPush config (XER-335 / plan §4):
// the connector is compiled with a newer Kotlin than our 2.0.21 toolchain, so pin the
// stdlib it drags in to 2.0.21; it also pulls JVM `com.google.crypto.tink:tink`, which
// collides with `tink-android` used by androidx.security:security-crypto — force the
// single Android tink 1.18.0 (excluded `tink` on the connector dependency below).
configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-stdlib:2.0.21")
        force("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.0.21")
        force("com.google.crypto.tink:tink-android:1.18.0")
    }
}

dependencies {
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.util)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.security.crypto)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    // UnifiedPush connector 3.1.2 (no Google/FCM): distributor-first registration,
    // NEW_ENDPOINT/MESSAGE intents. 3.3.x requires compileSdk 37; ours is 36.
    implementation(libs.unifiedpush.connector) {
        exclude(group = "com.google.crypto.tink", module = "tink")
    }

    testImplementation(libs.junit)
}
