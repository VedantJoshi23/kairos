plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kover)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core:kernel"))
    api(project(":feature:location:api"))
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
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
