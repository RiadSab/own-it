package dev.sabti.againandagain.core.storage

import dev.sabti.againandagain.core.card.DAY_ONE
import dev.sabti.againandagain.core.card.sampleNewCard
import dev.sabti.againandagain.core.storage.db.WheelDatabase
import dev.sabti.againandagain.core.wheel.AddCardResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.core.wheel.TestClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

// A wheel saved under the legacy name is carried over to own-it on first use (D-095).
class LegacyWheelTest {
    private val home: Path = Files.createTempDirectory("legacy-wheel")

    @AfterTest
    fun deleteHome() {
        home.toFile().deleteRecursively()
    }

    @Test
    fun theLinuxWheelIsCopiedToTheNewFolderAndTheOldOneIsKept() {
        val legacy = home.resolve(".local/share/again-and-again/again-and-again.db")
        val id = saveCard(legacy)
        // An older MCP server may still have the old wheel open while the new app starts.
        createSqlDriver(legacy).use { stillOpen ->
            val file = desktopDatabaseFile({ null }, osName = "Linux", home = home.toString())

            assertEquals(home.resolve(".local/share/own-it/own-it.db"), file)
            assertEquals(listOf(id), cardIds(file))
            assertTrue(legacy.exists())
            WheelDatabase(stillOpen).cardQueries.selectAllCards().executeAsList()
        }
    }

    @Test
    fun aDemoFolderKeepsItsWheelUnderTheNewFileName() {
        val folder = home.resolve("demo wheel")
        val id = saveCard(folder.resolve("again-and-again.db"))

        val file = desktopDatabaseFile(
            { if (it == DATA_FOLDER_VARIABLE) folder.toString() else null },
            osName = "Linux",
            home = home.toString(),
        )

        assertEquals(folder.resolve("own-it.db"), file)
        assertEquals(listOf(id), cardIds(file))
    }

    @Test
    fun anExistingNewWheelIsNeverReplaced() {
        val legacy = home.resolve(".local/share/again-and-again/again-and-again.db")
        saveCard(legacy)
        val current = home.resolve(".local/share/own-it/own-it.db")
        val id = saveCard(current)

        assertEquals(current, desktopDatabaseFile({ null }, osName = "Linux", home = home.toString()))
        assertEquals(listOf(id), cardIds(current))
    }

    @Test
    fun anUnreadableOldWheelIsUsedWhereItIs() {
        val legacy = home.resolve("old/again-and-again.db")
        legacy.parent.createDirectories()
        legacy.writeText("not a database")
        val target = home.resolve("new/own-it.db")

        assertEquals(legacy, carriedOverDatabase(target, listOf(legacy)))
        assertFalse(target.exists())
    }

    @Test
    fun aPhoneDatabaseIsRenamedWithItsJournalOnlyOnce() {
        val folder = home.resolve("databases").createDirectories().toFile()
        val legacy = File(folder, "again-and-again.db").apply { writeText("wheel") }
        File(folder, "again-and-again.db-wal").writeText("log")
        val target = File(folder, "own-it.db")

        assertTrue(moveLegacyDatabaseFiles(legacy, target))
        assertEquals("wheel", target.readText())
        assertEquals("log", File(folder, "own-it.db-wal").readText())
        assertFalse(legacy.exists())

        legacy.writeText("older")
        assertFalse(moveLegacyDatabaseFiles(legacy, target))
        assertEquals("wheel", target.readText())
    }

    private fun saveCard(file: Path): String = createSqlDriver(file).use { driver ->
        val database = WheelDatabase(driver)
        val wheel = RevisionWheel(
            CardRepository(database, Dispatchers.IO),
            SettingRepository(database, Dispatchers.IO),
            TestClock(DAY_ONE),
        )
        runBlocking { assertIs<AddCardResult.Added>(wheel.add(sampleNewCard())).card.id }
    }

    private fun cardIds(file: Path): List<String> = createSqlDriver(file).use { driver ->
        WheelDatabase(driver).cardQueries.selectAllCards().executeAsList().map { it.id }
    }
}
