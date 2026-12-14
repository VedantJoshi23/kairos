plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "io.github.vedantjoshi23.kairos"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.vedantjoshi23.kairos"
        minSdk = 26
        // TD14: raise to Play's current requirement before the first public release.
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-slice1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // A fixed debug key, so every CI build installs over the last one. Debug keys are not secret;
    // the release key is never in the repository.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":core:kernel"))
    implementation(project(":core:eventbus"))
    implementation(project(":core:config"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:trip:api"))
    implementation(project(":feature:trip:domain"))
    implementation(project(":feature:trip:platform"))
    implementation(project(":feature:trip:ui"))
    implementation(project(":feature:location:api"))
    implementation(project(":feature:location:platform"))
    implementation(project(":feature:location:ui"))
    implementation(project(":feature:map:api"))
    implementation(project(":feature:map:ui"))
    implementation(project(":feature:map:platform"))
    implementation(project(":feature:map:domain"))
    implementation(project(":feature:routing:api"))
    implementation(project(":feature:routing:domain"))
    implementation(project(":feature:routing:platform"))
    implementation(project(":feature:places:api"))
    implementation(project(":feature:places:domain"))
    implementation(project(":feature:places:platform"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    // The errand order and path wiring (slice E5), on the JVM.
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.core)
    androidTestImplementation(project(":feature:trip:data"))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.junit)
    // The errand alarm screen over the keyguard (FEAT-ERRAND-TRIP §3; slice E4).
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    // createComposeRule's host activity for the trip widget semantics test (layout rework); debug builds only.
    debugImplementation(platform(libs.compose.bom))
    debugImplementation(libs.compose.ui.test.manifest)
}
