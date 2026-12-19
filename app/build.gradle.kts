plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Trên GitHub Actions: tag v1.2.3 -> versionName 1.2.3, versionCode = số lần chạy workflow (luôn tăng).
val tagName: String? = System.getenv("GITHUB_REF_NAME")?.takeIf { it.startsWith("v") }
val ciVersionName: String = tagName?.removePrefix("v") ?: "0.1.0-dev"
val ciVersionCode: Int = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.thao.carvoice"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.thao.carvoice"
        minSdk = 24
        targetSdk = 34
        versionCode = ciVersionCode
        versionName = ciVersionName
    }

    signingConfigs {
        // Keystore debug cố định nằm trong repo, để bản mới cài đè được lên bản cũ trên xe.
        // CHỈ dùng cho bản debug, không dùng cho bản phát hành chính thức.
        getByName("debug") {
            storeFile = file("debug.keystore.p12")
            storeType = "pkcs12"
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
        getByName("release") {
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
