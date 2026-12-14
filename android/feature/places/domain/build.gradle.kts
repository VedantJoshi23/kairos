plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kover)
}

kotlin {
    jvmToolchain(17)
}

// BC6 Places' pure logic (STD-CODE rule 2: no Android): the debounce, the 3-character rule, the
// coarsened bias and the online-to-offline fallback. The gateway adapter is in feature/places/platform.
dependencies {
    api(project(":core:kernel"))
    api(project(":feature:places:api"))
    api(libs.kotlinx.coroutines.core)
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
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
