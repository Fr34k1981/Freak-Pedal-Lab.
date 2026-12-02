plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.freakpedallab.mobile"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.freakpedallab.mobile"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "0.12.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
