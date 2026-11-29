import org.jlleitschuh.gradle.ktlint.KtlintExtension

plugins {
    // Declared once here so that every module uses the same plugin versions
    // and the plugins are loaded only once.
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.kotlinJvm) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.sqldelight) apply false
}

// Read here because the version catalog accessor belongs to the root project only.
val ktlintVersion = libs.versions.ktlint.get()

// Every module, including the root build scripts, is checked against the Kotlin coding conventions.
allprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")

    val buildDirectory = layout.buildDirectory.get().asFile

    configure<KtlintExtension> {
        version = ktlintVersion
        // Generated code, such as the SQLDelight queries, lives in the build directory and is not checked.
        filter {
            exclude { element -> element.file.startsWith(buildDirectory) }
        }
    }
}
