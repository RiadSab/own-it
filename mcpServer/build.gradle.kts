plugins {
    alias(libs.plugins.kotlinJvm)
    application
}

dependencies {
    implementation(projects.core)
}

application {
    mainClass = "dev.sabti.againandagain.mcp.MainKt"
}
