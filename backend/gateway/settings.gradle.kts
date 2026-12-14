// The Kairos backend's gateway module (ARCH-SYSTEM §4 backend/gateway; DOM-GATEWAY). A separate
// Gradle build from android/: it targets JVM 21 and ships as one fat jar (ADR-0007).
// Google's mirror of Maven Central comes first: the runners' shared IPs are often throttled (429)
// by repo.maven.apache.org. Same artifacts; Maven Central and the plugin portal follow.
pluginManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "kairos-gateway"
