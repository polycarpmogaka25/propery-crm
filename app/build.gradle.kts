plugins {
    id("com.android.application")
}
android {
    namespace = "x1.app"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "0.3"
        val origin=providers.gradleProperty("API_BASE").orElse("https://unblock-showman-baked.ngrok-free.dev").get().trimEnd('/')
        val web=providers.gradleProperty("GOOGLE_WEB_ID").orElse("981512260568-3c2obpda26n14bob3e091qt4cuutpqel.apps.googleusercontent.com").get()
        require(origin.matches(Regex("https://[a-zA-Z0-9.-]+(:[0-9]+)?")))
        require(web.matches(Regex("[a-zA-Z0-9-]+[.]apps[.]googleusercontent[.]com")))
        buildConfigField("String","API_BASE","\"$origin\"")
        buildConfigField("String","GOOGLE_WEB_ID","\"$web\"")
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
dependencies { implementation(project(":tenant")) }
dependencies { implementation(project(":agent")) }
dependencies { implementation(project(":caretaker")) }
dependencies { implementation(project(":admin")) }
dependencies { implementation(project(":landlord")) }
