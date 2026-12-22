pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name="ProjectX1"
include(":app",":core",":ui",":tenant")
include(":agent")
include(":caretaker")
include(":admin")
include(":landlord")
