plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.maskcast.sender"
    defaultConfig {
        applicationId = "com.maskcast.sender"
        minSdk = 23
        targetSdk = 35
        versionCode = 4
        versionName = "0.6"
    }
    compileSdk = 35
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation(project(":core")) }
dependencies { implementation("com.journeyapps:zxing-android-embedded:4.3.0") }
// zxing 3.3.3 mantém o suporte a Android 6 (API 23)
configurations.all { resolutionStrategy.force("com.google.zxing:core:3.3.3") }
