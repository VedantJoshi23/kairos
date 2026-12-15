plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.kotlin.android)
}

// Cold-start Macrobenchmark (STD-PERFORMANCE: cold start to interactive map). It measures the
// minified release build, installed debug-signed for the run only (-Pkairos.testSign=true).
// Test-only: nothing here ships. Numbers from the CI emulator are relative, not device numbers.
android {
    namespace = "io.github.vedantjoshi23.kairos.benchmark"
    compileSdk = 36
    defaultConfig {
        minSdk = 26
        targetSdk = 36
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
    buildTypes {
        // The test module has no release type of its own: this one selects the app's release.
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

// Only the benchmark variant is meant to run: the debug one would measure a debuggable app, which
// Macrobenchmark refuses, and `connectedDebugAndroidTest` (the emulator job) must not pick it up.
androidComponents {
    beforeVariants(selector().all()) { variant ->
        variant.enable = variant.buildType == "benchmark"
    }
}

dependencies {
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.benchmark.macro.junit4)
}
