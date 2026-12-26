plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.camera.ai"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.camera.ai"; minSdk = 24; targetSdk = 35
        ndk { abiFilters += "arm64-v8a" }
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false }
}
dependencies { implementation("com.microsoft.onnxruntime:onnxruntime-android:1.19.2") }
