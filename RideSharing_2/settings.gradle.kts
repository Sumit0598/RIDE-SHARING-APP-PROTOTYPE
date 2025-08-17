pluginManagement {
    repositories {
        google()              // ✅ Required for Firebase and Maps plugins
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "RideSharing"
include(":app")
