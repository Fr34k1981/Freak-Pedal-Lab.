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
        versionCode = 22
        versionName = "0.18.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
