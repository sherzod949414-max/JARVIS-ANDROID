
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jarvis.assistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jarvis.assistant"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    dependencies {\n        implementation("androidx.work:work-runtime-ktx:2.10.0")\n        implementation("androidx.core:core-ktx:1.15.0")\n    }\n\n    kotlinOptions {
        jvmTarget = "17"
    }
}
