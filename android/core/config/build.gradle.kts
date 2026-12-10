plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core:kernel"))
    // The bootstrap client (FEAT-SKINNED-MAP §3): StateFlow in its API, a JSON file, and the
    // last-known-good value in a Preferences DataStore (the JVM artifact, no Android needed).
    api(libs.kotlinx.coroutines.core)
    api(libs.androidx.datastore.preferences.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
