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
            windows {
                menu = true
                shortcut = true
                upgradeUuid = "eca9727f-c160-4723-ac03-89ba7a55613a"
            }
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "again-and-again"
            packageVersion = "1.0.0"
        }
    }
}
