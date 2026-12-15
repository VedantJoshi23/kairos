import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Release versioning (docs/release/RELEASE-CHECKLIST.md, "Versioning"): versionName is the
// semantic version; versionCode only ever increases. CI passes its run number as
// KAIROS_VERSION_CODE (or -Pkairos.versionCode=N); a local build is 1.
val requestedVersionCode: String? = providers.gradleProperty("kairos.versionCode").orNull ?: System.getenv("KAIROS_VERSION_CODE")
val kairosVersionCode: Int = requestedVersionCode?.trim()?.toIntOrNull()?.takeIf { it in 1..2_100_000_000 } ?: 1

// Release signing without secrets in the repository (STD-SECURITY rule 2; docs/release/SIGNING.md).
// The upload key comes from the environment: KAIROS_UPLOAD_KEYSTORE_FILE (a path) or
// KAIROS_UPLOAD_KEYSTORE_B64 (the keystore, base64), with KAIROS_UPLOAD_KEYSTORE_PASSWORD,
// KAIROS_UPLOAD_KEY_ALIAS and KAIROS_UPLOAD_KEY_PASSWORD. Absent, the release build is unsigned:
// it never falls back to the debug key, except when -Pkairos.testSign=true, which exists only so
// CI can install and run the minified build on the emulator and is never used for the AAB.
val keystorePath: String? = System.getenv("KAIROS_UPLOAD_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
val keystoreBase64: String? = System.getenv("KAIROS_UPLOAD_KEYSTORE_B64")?.takeIf { it.isNotBlank() }
val uploadKeystore: File? = when {
    keystorePath != null -> file(keystorePath).takeIf(File::isFile)
    keystoreBase64 != null -> layout.buildDirectory.file("signing/upload.jks").get().asFile.also {
        it.parentFile.mkdirs()
        it.writeBytes(Base64.getMimeDecoder().decode(keystoreBase64))
    }
    else -> null
}
val uploadKeystorePassword: String? = System.getenv("KAIROS_UPLOAD_KEYSTORE_PASSWORD")?.takeIf { it.isNotEmpty() }
val uploadKeyAlias: String? = System.getenv("KAIROS_UPLOAD_KEY_ALIAS")?.takeIf { it.isNotEmpty() }
val uploadKeyPassword: String? = System.getenv("KAIROS_UPLOAD_KEY_PASSWORD")?.takeIf { it.isNotEmpty() }
val hasUploadKey = uploadKeystore != null && uploadKeystorePassword != null && uploadKeyAlias != null && uploadKeyPassword != null
val testSignRelease = providers.gradleProperty("kairos.testSign").orNull == "true"

android {
    namespace = "io.github.vedantjoshi23.kairos"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.vedantjoshi23.kairos"
        minSdk = 26
        // TD14: Play's requirement from 2026-08-31 is API 36 (EVD-093); revisit at each Play deadline.
        targetSdk = 36
        versionCode = kairosVersionCode
        versionName = "1.0.0"
        // <profileable> lets Macrobenchmark time the minified build; it is on only for the
        // debug-signed test build (-Pkairos.testSign=true), never for a shipped release.
        manifestPlaceholders["profileableShell"] = "false"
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
        if (hasUploadKey) {
            create("release") {
                storeFile = uploadKeystore
                storePassword = uploadKeystorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
            }
        }
    }
    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = when {
                hasUploadKey -> signingConfigs.getByName("release")
                testSignRelease -> signingConfigs.getByName("debug")
                else -> null
            }
            if (testSignRelease && !hasUploadKey) manifestPlaceholders["profileableShell"] = "true"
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

logger.lifecycle(
    "Kairos release: versionName 1.0.0, versionCode $kairosVersionCode, signing: " + when {
        hasUploadKey -> "upload key from the environment"
        testSignRelease -> "DEBUG KEY (test run only, never for the AAB)"
        else -> "none (the release build is unsigned)"
    },
)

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
    androidTestImplementation(project(":feature:location:data"))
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
