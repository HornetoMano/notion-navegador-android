plugins {
    id("com.android.application")
}

android {
    namespace = "br.felipe.notionbrowser"
    compileSdk = 34

    defaultConfig {
        applicationId = "br.felipe.notionbrowser"
        // API 21 (Android 5.0): o codigo so usa APIs do framework bem antigas;
        // antes do Android 8 o icone vem dos PNGs em mipmap-*/ (fallback).
        minSdk = 21
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Sem dependências (sem AndroidX, sem WebView): apenas o framework do Android.
dependencies {}
