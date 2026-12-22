plugins {
    id("com.android.application")
    kotlin("android")
}
android {
    namespace = "x1.app"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"
        for (key in listOf("API_BASE","GOOGLE_WEB_ID"))
            buildConfigField("String",key,"\""+providers.gradleProperty(key).orElse("").get()+"\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
}
dependencies { implementation(project(":tenant")) }
dependencies { implementation(project(":agent")) }
dependencies { implementation(project(":caretaker")) }
dependencies { implementation(project(":admin")) }
dependencies { implementation(project(":landlord")) }
