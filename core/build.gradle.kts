import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.sqldelight)
    alias(libs.plugins.kotlinSerialization)
}

abstract class GenerateRelayConfig : DefaultTask() {
    @get:Input
    abstract val origin: Property<String>

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun generate() {
        val url = origin.get().trim().trimEnd('/')
        require(url.isEmpty() || url.matches(Regex("wss://[A-Za-z0-9.-]+"))) {
            "OWN_IT_RELAY_URL must be a wss:// hostname on port 443, with no path."
        }
        val value = if (url.isEmpty()) "null" else "\"$url\""
        output.file("RelayConfig.kt").get().asFile.apply {
            parentFile.mkdirs()
            writeText("package dev.sabti.againandagain.core.sync\n\nval configuredRelayOrigin: String? = $value\n")
        }
    }
}

val generateRelayConfig = tasks.register<GenerateRelayConfig>("generateRelayConfig") {
    origin.set(providers.environmentVariable("OWN_IT_RELAY_URL").orElse(""))
    output.set(layout.buildDirectory.dir("generated/relayConfig"))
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
        commonMain {
            kotlin.srcDir(generateRelayConfig)
        }
        commonMain.dependencies {
            implementation(libs.ktor.client.websockets)
            implementation(libs.ktor.network)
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
