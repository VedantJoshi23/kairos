// Root build. Plugins are declared here (not applied) so every module resolves the
// same versions from gradle/libs.versions.toml. Resolving the Android plugins needs
// no Android SDK; only Android build tasks do (KC-169).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kover) apply false
}

// Android Lint on every Android module (STD-CICD rule 1; STD-ACCESSIBILITY Enforcement; DIV-001).
// CI runs lintDebug. The accessibility checks are errors; there is no lint baseline, so every
// finding of error severity is fixed in code.
val accessibilityChecks = setOf(
    "ContentDescription",
    "ClickableViewAccessibility",
    "KeyboardInaccessibleWidget",
    "LabelFor",
    "GetContentDescriptionOverride",
)

fun com.android.build.api.dsl.Lint.kairosLint() {
    error += accessibilityChecks
    abortOnError = true
    checkReleaseBuilds = false
    textReport = true
}

subprojects {
    plugins.withId("com.android.application") {
        extensions.configure<com.android.build.api.dsl.ApplicationExtension> { lint { kairosLint() } }
    }
    plugins.withId("com.android.library") {
        extensions.configure<com.android.build.api.dsl.LibraryExtension> { lint { kairosLint() } }
    }
}
