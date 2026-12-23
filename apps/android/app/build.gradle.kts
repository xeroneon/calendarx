plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// P0 ships a debug APK; the release lane injects -PversionCode / -PversionName
// (the plan's release contract) without editing this file.
val injectedVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
val injectedVersionName = project.findProperty("versionName") as String?

android {
    namespace = "dev.calendarx.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.calendarx.app"
        minSdk = 26
        targetSdk = 36
        versionCode = injectedVersionCode ?: 1
        versionName = injectedVersionName ?: "0.1.0-p0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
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

    testImplementation(libs.junit)
}
