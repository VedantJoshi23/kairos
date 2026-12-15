pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "kairos"

// Pure-Kotlin (JVM) modules: domain logic and api contracts. These build and test
// without an Android SDK (KC-169).
include(
    ":core:kernel",
    ":core:eventbus",
    ":core:config",
    ":feature:trip:api",
    ":feature:trip:domain",
    ":feature:location:api",
    ":feature:location:domain",
    ":feature:map:api",
    ":feature:map:domain",
    ":feature:routing:api",
    ":feature:routing:domain",
    // The gateway adapters (slice 3): HTTP through core/config, no Android.
    ":feature:routing:platform",
    ":feature:places:api",
    ":feature:places:domain",
    ":feature:places:platform",
    // Custom detekt rules (STD-CODE rules 5-6). Build tooling, not app code.
    ":detekt-rules",
)

// Android modules (ARCH-SYSTEM §4). They are skipped with -PjvmOnly=true, e.g. on
// the aarch64 VM, which has no Android SDK.
val jvmOnly = providers.gradleProperty("jvmOnly").orNull == "true"
if (!jvmOnly) {
    include(
        ":app",
        // Startup Macrobenchmark against the minified release build (STD-PERFORMANCE); test-only.
        ":benchmark",
        ":core:designsystem",
        ":feature:trip:data",
        ":feature:trip:platform",
        ":feature:trip:ui",
        ":feature:location:data",
        ":feature:location:platform",
        ":feature:location:ui",
        ":feature:map:platform",
        ":feature:map:ui",
    )
}
