plugins {
    id("com.android.library")
    kotlin("android")
}
android {
    namespace = "x1.ui"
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
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
dependencies {
    api(project(":core"))
    api("androidx.fragment:fragment-ktx:1.8.5")
    api("com.google.android.material:material:1.12.0")
}
