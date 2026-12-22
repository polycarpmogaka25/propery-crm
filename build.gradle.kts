plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.library") version "9.5.3" apply false
    kotlin("android") version "2.2.10" apply false
}
val sourceCompatibility by extra(JavaVersion.VERSION_25)
val targetCompatibility by extra(JavaVersion.VERSION_25)
