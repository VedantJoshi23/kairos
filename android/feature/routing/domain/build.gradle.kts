plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kover)
}

kotlin {
    jvmToolchain(17)
}

// BC7 Routing's pure logic (STD-CODE rule 2: no Android). DOM-ROUTING §7: kernel only here,
// never DOM-TRIP or DOM-MAP; the order and the line reach them through app/.
dependencies {
    api(project(":core:kernel"))
    api(project(":feature:routing:api"))
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
}

// STD-TESTING rule 7: branch coverage of at least 70% for the other domain modules. CI runs koverVerify.
kover {
    reports {
        total {
            log {
                coverageUnits.set(kotlinx.kover.gradle.plugin.dsl.CoverageUnit.BRANCH)
                format.set("<entity> branch coverage: <value>%")
            }
        }
        verify {
            rule {
                minBound(70, kotlinx.kover.gradle.plugin.dsl.CoverageUnit.BRANCH)
            }
        }
    }
}
