plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

// BC7's adapter to the provider gateway (BC10) over HTTP (ARCH-SYSTEM §4: BC7 reaches BC10 over
// HTTP only), through core/config's transport. Pure JVM, tested without Android.
dependencies {
    api(project(":feature:routing:domain"))
    implementation(project(":core:config"))
    implementation(libs.kotlinx.serialization.json)
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
}
