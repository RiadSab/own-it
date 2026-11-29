package dev.sabti.againandagain.core.storage

import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class DataFolderTest {
    @Test
    fun windowsUsesTheRoamingAppDataFolder() {
        val folder =
            dataFolder(
                env("APPDATA" to "C:\\Users\\ana\\AppData\\Roaming"),
                osName = "Windows 11",
                home = "C:\\Users\\ana",
            )

        assertEquals(Path("C:\\Users\\ana\\AppData\\Roaming", "again-and-again"), folder)
    }

    @Test
    fun windowsWithoutAppDataFallsBackToTheHomeFolder() {
        assertEquals(
            Path("C:\\Users\\ana", "AppData", "Roaming", "again-and-again"),
            dataFolder(env(), osName = "Windows 11", home = "C:\\Users\\ana"),
        )
    }

    @Test
    fun macOsUsesApplicationSupport() {
        assertEquals(
            Path("/Users/ana", "Library", "Application Support", "again-and-again"),
            dataFolder(env(), osName = "Mac OS X", home = "/Users/ana"),
        )
    }

    @Test
    fun linuxUsesXdgDataHome() {
        assertEquals(
            Path("/data/ana", "again-and-again"),
            dataFolder(env("XDG_DATA_HOME" to "/data/ana"), osName = "Linux", home = "/home/ana"),
        )
    }

    @Test
    fun linuxWithoutXdgDataHomeUsesLocalShare() {
        assertEquals(
            Path("/home/ana", ".local", "share", "again-and-again"),
            dataFolder(env(), osName = "Linux", home = "/home/ana"),
        )
    }

    @Test
    fun blankVariablesAreIgnored() {
        assertEquals(
            Path("/home/ana", ".local", "share", "again-and-again"),
            dataFolder(env("XDG_DATA_HOME" to " ", DATA_FOLDER_VARIABLE to ""), osName = "Linux", home = "/home/ana"),
        )
    }

    @Test
    fun overrideVariableWinsOnEverySystem() {
        val environment = env(DATA_FOLDER_VARIABLE to "/tmp/demo", "APPDATA" to "C:\\AppData", "XDG_DATA_HOME" to "/x")

        listOf("Windows 11", "Mac OS X", "Linux").forEach { os ->
            assertEquals(Path("/tmp/demo"), dataFolder(environment, osName = os, home = "/home/ana"))
        }
    }

    private fun env(vararg values: Pair<String, String>): (String) -> String? = mapOf(*values)::get
}
