package dev.sabti.againandagain.core.assistant.connect

import dev.sabti.againandagain.core.storage.DATA_FOLDER_VARIABLE
import kotlin.io.path.Path

/**
 * Returns how assistant apps start the wheel from the running desktop app: the installed launcher or the development Java runtime and classpath,
 * with [mainClass] and [MCP_SERVER_FLAG] (D-084). This works the same whether the app runs from Gradle or from an
 * installed package, and a wheel kept in another folder is passed on through [DATA_FOLDER_VARIABLE].
 */
fun currentDesktopLaunch(
    mainClass: String,
    environment: (String) -> String? = System::getenv,
    javaHome: String = System.getProperty("java.home"),
    classPath: String = System.getProperty("java.class.path"),
    osName: String = System.getProperty("os.name").orEmpty(),
    packagedLauncher: String? = System.getProperty("jpackage.app-path"),
): ServerLaunch {
    val java = Path(javaHome, "bin", if (osName.lowercase().startsWith("windows")) "java.exe" else "java")
    val args = if (packagedLauncher == null) {
        listOf("-cp", classPath, mainClass, MCP_SERVER_FLAG)
    } else {
        listOf(MCP_SERVER_FLAG)
    }
    return ServerLaunch(
        command = packagedLauncher ?: java.toString(),
        args = args,
        env = environment(DATA_FOLDER_VARIABLE)?.takeIf { it.isNotBlank() }
            // Assistant apps start the server from their own folder, so a relative folder would point elsewhere.
            ?.let { mapOf(DATA_FOLDER_VARIABLE to Path(it).toAbsolutePath().normalize().toString()) }
            .orEmpty(),
    )
}
