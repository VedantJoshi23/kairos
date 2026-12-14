// BC10, the provider gateway (FEAT-PROVIDER-GATEWAY; ADR-0007: Ktor on JVM 21, heap capped).
// `./gradlew test shadowJar` builds build/libs/kairos-gateway-all.jar. CI builds it; never the VM.
plugins {
    kotlin("jvm") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
    id("com.gradleup.shadow") version "8.3.5"
    application
}

group = "io.github.vedantjoshi23.kairos"
version = "0.2.0"

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("io.github.vedantjoshi23.kairos.gateway.MainKt")
}

val ktor = "3.0.3"

dependencies {
    implementation("io.ktor:ktor-server-core:$ktor")
    implementation("io.ktor:ktor-server-cio:$ktor")
    implementation("io.ktor:ktor-client-core:$ktor")
    implementation("io.ktor:ktor-client-java:$ktor")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("ch.qos.logback:logback-classic:1.5.12")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("io.ktor:ktor-server-test-host:$ktor")
    testImplementation("io.ktor:ktor-client-mock:$ktor")
}

tasks.test {
    useJUnit()
}

tasks.shadowJar {
    archiveBaseName.set("kairos-gateway")
    archiveClassifier.set("all")
    archiveVersion.set("")
    mergeServiceFiles()
}
