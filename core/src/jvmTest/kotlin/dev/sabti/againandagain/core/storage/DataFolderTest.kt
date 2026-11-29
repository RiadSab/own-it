package dev.sabti.againandagain.core.storage

import kotlin.io.path.Path
import kotlin.test.Test
import kotlin.test.assertEquals

class DataFolderTest {
    @Test
    fun windowsUsesTheRoamingAppDataFolder() {
        val folder = dataFolder(env("APPDATA" to "C:\\Users\\ana\\AppData\\Roaming"), "Windows 11", "C:\\Users\\ana")

        assertEquals(Path("C:\\Users\\ana\\AppData\\Roaming", "again-and-again"), folder)
    }

    @Test
    fun windowsWithoutAppDataFallsBackToTheHomeFolder() {
        assertEquals(
            Path("C:\\Users\\ana", "AppData", "Roaming", "again-and-again"),
            dataFolder(env(), "Windows 11", "C:\\Users\\ana"),
        )
    }

    @Test
    fun macOsUsesApplicationSupport() {
        assertEquals(
            Path("/Users/ana", "Library", "Application Support", "again-and-again"),
            dataFolder(env(), "Mac OS X", "/Users/ana"),
        )
    }

    @Test
    fun linuxUsesXdgDataHome() {
        assertEquals(
            Path("/data/ana", "again-and-again"),
            dataFolder(env("XDG_DATA_HOME" to "/data/ana"), "Linux", "/home/ana"),
        )
    }

    @Test
    fun linuxWithoutXdgDataHomeUsesLocalShare() {
        assertEquals(Path("/home/ana", ".local", "share", "again-and-again"), dataFolder(env(), "Linux", "/home/ana"))
    }

    @Test
    fun blankVariablesAreIgnored() {
        assertEquals(
            Path("/home/ana", ".local", "share", "again-and-again"),
            dataFolder(env("XDG_DATA_HOME" to " ", DATA_FOLDER_VARIABLE to ""), "Linux", "/home/ana"),
        )
    }

    @Test
    fun overrideVariableWinsOnEverySystem() {
        val environment = env(DATA_FOLDER_VARIABLE to "/tmp/demo", "APPDATA" to "C:\\AppData", "XDG_DATA_HOME" to "/x")

        listOf("Windows 11", "Mac OS X", "Linux").forEach { os ->
            assertEquals(Path("/tmp/demo"), dataFolder(environment, os, "/home/ana"))
        }
    }

    private fun env(vararg values: Pair<String, String>): (String) -> String? = mapOf(*values)::get
}
