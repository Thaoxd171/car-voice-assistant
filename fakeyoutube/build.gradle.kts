// "YouTube giả" chỉ dùng trên máy ảo (scripts/device-test.sh), không đưa vào bản phát hành.
plugins {
    id("com.android.application")
}

android {
    namespace = "com.thao.fakeyoutube"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.google.android.youtube"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
