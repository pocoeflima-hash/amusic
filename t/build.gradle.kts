plugins { id("com.android.application") }
android {
    namespace = "com.example.frames"
    compileSdk = 35
    defaultConfig { applicationId = "com.example.frames"; minSdk = 24; targetSdk = 35 }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    lint { checkReleaseBuilds = false }
}
