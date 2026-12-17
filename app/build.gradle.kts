import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.chaquo.python")
}

// CI writes release.jks from the KEYSTORE_B64 secret; without it builds fall back to a throwaway debug key
val releaseKeystore = rootProject.file("release.jks")

android {
    namespace = "dev.ayazmirza.gdl"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.ayazmirza.gdl"
        // shortcut: API 30+ so writing to Download/ needs no storage permission; lower it only with legacy storage handling
        minSdk = 30
        targetSdk = 35
        versionCode = 3
        versionName = "0.3"
        // x86_64 is only there so CI can run the app in an emulator
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    signingConfigs {
        create("release") {
            if (releaseKeystore.exists()) {
                storeFile = releaseKeystore
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "gallery-dl"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (releaseKeystore.exists()) "release" else "debug")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
    }
}

chaquopy {
    defaultConfig {
        version = "3.13"
        // unpinned on purpose: sites change often, so every rebuild picks up the newest gallery-dl
        pip { install("gallery-dl") }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("io.coil-kt.coil3:coil-compose:3.1.0")
    implementation("io.coil-kt.coil3:coil-video:3.1.0")
    implementation("androidx.webkit:webkit:1.12.1")
}
