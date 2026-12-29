plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.maskcast.receiver"
    defaultConfig {
        applicationId = "com.maskcast.receiver"
        minSdk = 23
        targetSdk = 35
        versionCode = 3
        versionName = "0.5"
    }
    compileSdk = 35
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation(project(":core")) }
dependencies { implementation("com.google.zxing:core:3.3.3") }
