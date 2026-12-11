plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.vedantjoshi23.kairos.feature.map.platform"
    compileSdk = 35
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    sourceSets {
        getByName("main") {
            // Bundled skins (STD-SKINS rule 7): styles are never fetched whole.
            assets.srcDirs("src/main/assets", "../../../../skins")
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":feature:map:domain"))
    implementation(project(":feature:map:api"))
    implementation(libs.maplibre.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    // The errand path layer on a real map (slice E5).
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit)
    // In a library the test APK holds the library, so the test activity comes in here.
    androidTestImplementation(libs.compose.ui.test.manifest)
}
