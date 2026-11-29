plugins {
    alias(libs.plugins.kotlinJvm)
    application
}

dependencies {
    implementation(projects.core)
    implementation(libs.mcp.kotlin.server)
    implementation(libs.kotlinx.coroutines.core)
    // The SDK logs through SLF4J; the simple binding writes to standard error, which keeps standard output for MCP.
    runtimeOnly(libs.slf4j.simple)

    testImplementation(libs.kotlin.test)
}

application {
    mainClass = "dev.sabti.againandagain.mcp.MainKt"
}
