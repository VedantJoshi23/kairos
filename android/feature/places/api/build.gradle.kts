plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

// BC6 Places' public contract (DOM-PLACES §4). feature/*/api depends only on core/* (ARCH-SYSTEM §4 rule 1).
dependencies {
    api(project(":core:kernel"))
}
