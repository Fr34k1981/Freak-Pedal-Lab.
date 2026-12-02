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
        versionCode = 24
        versionName = "0.20.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
    buildFeatures { prefab = true }
    defaultConfig {
        externalNativeBuild {
            cmake { arguments += listOf("-DANDROID_STL=c++_shared") }
        }
    }
    externalNativeBuild {
        cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" }
    }
}

dependencies {
    implementation("com.google.oboe:oboe:1.11.0")
    testImplementation("junit:junit:4.13.2")
}
