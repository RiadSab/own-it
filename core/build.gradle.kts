import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android {
        namespace = "dev.sabti.againandagain.core"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }

        withHostTest {}
    }

    jvm()
    iosArm64()
    iosSimulatorArm64()

    // The default hierarchy, plus a source set shared by the desktop and Android for the HTTPS client (D-085).
    applyDefaultHierarchyTemplate {
        common {
            group("jvmAndAndroid") {
                withJvm()
                withCompilations { it.platformType == KotlinPlatformType.androidJvm }
            }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.ktor.client.core)
            // Tool arguments and input schemas are JSON objects, as MCP sends and lists them.
            api(libs.kotlinx.serialization.json)
        }
        // The desktop and Android share the CIO client with a pinning trust manager; iOS uses Darwin (D-085).
        getByName("jvmAndAndroidMain").dependencies {
            implementation(libs.ktor.client.cio)
        }
        androidMain.dependencies {
            implementation(libs.sqldelight.android.driver)
        }
        jvmMain.dependencies {
            implementation(libs.sqldelight.sqlite.driver)
            implementation(libs.ktor.server.core)
            // Ktor's CIO server has no TLS, so the HTTPS sync server runs on Netty (D-085).
            implementation(libs.ktor.server.netty)
            implementation(libs.ktor.network.tls.certificates)
        }
        iosMain.dependencies {
            implementation(libs.sqldelight.native.driver)
            implementation(libs.ktor.client.darwin)
        }
        jvmTest.dependencies {
            implementation(libs.ktor.server.test.host)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        // Android host tests run on the JVM, so they use the same SQLite driver as the desktop.
        getByName("androidHostTest").dependencies {
            implementation(libs.sqldelight.sqlite.driver)
        }
    }
}

sqldelight {
    databases {
        register("WheelDatabase") {
            packageName.set("dev.sabti.againandagain.core.storage.db")
        }
    }
}
