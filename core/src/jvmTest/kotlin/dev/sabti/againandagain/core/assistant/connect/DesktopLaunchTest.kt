package dev.sabti.againandagain.core.assistant.connect

import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopLaunchTest {
    @Test
    fun theLaunchUsesThisJavaAndClasspathAndPassesAnAbsoluteDataFolder() {
        val launch = currentDesktopLaunch(
            mainClass = "dev.sabti.Main",
            environment = { if (it == "AGAIN_AND_AGAIN_DATA_DIR") "build/demo" else null },
            javaHome = "/opt/jdk",
            classPath = "a.jar:b.jar",
            osName = "Linux",
        )

        assertEquals(Path("/opt/jdk", "bin", "java").toString(), launch.command)
        assertEquals(listOf("-cp", "a.jar:b.jar", "dev.sabti.Main", "--mcp"), launch.args)
        assertEquals(mapOf("AGAIN_AND_AGAIN_DATA_DIR" to Path("build/demo").toAbsolutePath().toString()), launch.env)
    }

    @Test
    fun packagedAppUsesItsInstalledLauncherForStdio() {
        val launcher = "/Applications/own it.app/Contents/MacOS/again-and-again"
        val launch = currentDesktopLaunch("Main", { null }, packagedLauncher = launcher)

        assertEquals(launcher, launch.command)
        assertEquals(listOf("--mcp"), launch.args)
    }

    @Test
    fun windowsUsesJavaExeAndNoFolderMeansNoEnvironment() {
        val launch =
            currentDesktopLaunch("Main", { null }, javaHome = "C:\\jdk", classPath = "a.jar", osName = "Windows 11")

        assertEquals(Path("C:\\jdk", "bin", "java.exe").toString(), launch.command)
        assertEquals(emptyMap(), launch.env)
    }
}
