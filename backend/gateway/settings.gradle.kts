// The Kairos backend's gateway module (ARCH-SYSTEM §4 backend/gateway; DOM-GATEWAY). A separate
// Gradle build from android/: it targets JVM 21 and ships as one fat jar (ADR-0007).
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}

rootProject.name = "kairos-gateway"
