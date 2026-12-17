plugins {
    id("com.android.application")
    id("com.chaquo.python")
}

android {
    namespace = "dev.ayazmirza.gdl"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.ayazmirza.gdl"
        // shortcut: API 30+ so writing to Download/ needs no storage permission; lower it only with legacy storage handling
        minSdk = 30
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
        // shortcut: arm64 only (real phones); add "x86_64" to run in an emulator
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

chaquopy {
    defaultConfig {
        version = "3.13"
        // unpinned on purpose: sites change often, so every rebuild picks up the newest gallery-dl
        pip { install("gallery-dl") }
    }
}
