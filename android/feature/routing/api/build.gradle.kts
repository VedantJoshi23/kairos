plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

// BC7 Routing's public contract (DOM-ROUTING §4). feature/*/api depends only on core/* (ARCH-SYSTEM §4 rule 1).
dependencies {
    api(project(":core:kernel"))
    // GuidanceApi exposes a StateFlow (slice N2).
    api(libs.kotlinx.coroutines.core)
}
