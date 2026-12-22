import org.gradle.api.JavaVersion

plugins {
    id("com.android.library")
    kotlin("android")
}
android {
    namespace = "x1.admin"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { api(project(":ui")) }

