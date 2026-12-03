plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mizan.os"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mizan.os"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "3.0-Mizan"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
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
    // Pure Android framework + Kotlin stdlib only for ultra-low RAM (<30MB) on 2GB tablets
}
