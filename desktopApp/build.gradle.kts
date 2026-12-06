import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.core)
    implementation(projects.ui)
    // Started with --mcp, the desktop app serves the wheel to assistant apps itself (D-084).
    implementation(projects.mcpServer)
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "dev.sabti.againandagain.desktop.MainKt"

        nativeDistributions {
            // Ship the runtime used by SQLite, HTTPS pairing, Compose and the MCP server.
            includeAllModules = true
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            // The name of the installed app, its launcher and its folder (D-095).
            packageName = "own-it"
            packageVersion = "1.0.2"
            description = "A revision wheel that assistant apps can feed and quiz from"
            // The wheel icon, drawn once and exported for each system (D-096).
            linux {
                iconFile.set(project.file("icons/own-it.png"))
                appCategory = "Education"
            }
            windows {
                iconFile.set(project.file("icons/own-it.ico"))
                menu = true
                shortcut = true
                upgradeUuid = "eca9727f-c160-4723-ac03-89ba7a55613a"
            }
            macOS {
                iconFile.set(project.file("icons/own-it.icns"))
            }
        }
    }
}
