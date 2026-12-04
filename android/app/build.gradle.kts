plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "ai.signal.mobile"
    compileSdk = 35
    defaultConfig {
        applicationId = "ai.omnia.mobile"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.0"
    }
}
