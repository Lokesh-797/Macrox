plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.lokesh.macrox"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.lokesh.macrox"
        minSdk = 26
        targetSdk = 35
        val buildNum = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 1
        versionCode = buildNum
        versionName = "1.$buildNum"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
