// Custom detekt rules (STD-CODE rules 5-6; DIV-001). CI builds the jar and passes it to detekt.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    compileOnly(libs.detekt.api)
    testImplementation(libs.detekt.api)
    testImplementation(libs.detekt.test)
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
}
