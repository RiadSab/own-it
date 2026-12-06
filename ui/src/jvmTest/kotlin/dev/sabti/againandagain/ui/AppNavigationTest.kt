package dev.sabti.againandagain.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.ui.editor.CardDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

@OptIn(ExperimentalTestApi::class)
class AppNavigationTest {
    @Test
    fun sharedContentOpensTheEditorFilledIn() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies =
                AppDependencies(testWheel.wheel, refreshSignals = emptyFlow(), utcOffset = { Duration.ZERO })
            val shares = Channel<CardDraft>(Channel.BUFFERED)
            setContent { App(dependencies, sharedDrafts = shares.receiveAsFlow()) }

            shares.trySend(CardDraft(topic = "Spring docs", sourceUrl = "https://docs.spring.io/tx.html"))

            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("New card").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Spring docs").assertIsDisplayed()
            onNodeWithTag("add-card-dialog").assertIsDisplayed()
            onNodeWithTag("source").performScrollTo()
            onNodeWithText("https://docs.spring.io/tx.html").assertIsDisplayed()
        }
    }

    @Test
    fun theAppStartsLightAndAnotherAppearanceAppliesAndIsKept() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies =
                AppDependencies(testWheel.wheel, refreshSignals = emptyFlow(), utcOffset = { Duration.ZERO })
            val applied = mutableListOf<Pair<Appearance, Boolean>>()
            setContent { App(dependencies, onThemeApplied = { appearance, isDark -> applied += appearance to isDark }) }

            waitUntil(timeoutMillis = 5_000) { applied.isNotEmpty() }
            assertEquals(Appearance.LIGHT to false, applied.last())

            onNodeWithText("Settings").performClick()
            onNodeWithTag("appearance-light").assertIsSelected()
            onNodeWithText("Dark").performClick()

            waitUntil(timeoutMillis = 5_000) { applied.last() == (Appearance.DARK to true) }
            onNodeWithTag("appearance-dark").assertIsSelected()
            waitUntil(timeoutMillis = 5_000) { runBlocking { testWheel.wheel.appearance() } == Appearance.DARK }
        }
    }

    @Test
    fun screensOpenFromTheWheelAndLeadBackToIt() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies =
                AppDependencies(testWheel.wheel, refreshSignals = emptyFlow(), utcOffset = { Duration.ZERO })
            setContent { App(dependencies) }

            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Your wheel starts here.").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Settings").performClick()
            onNodeWithText("A new card joins the wheel").assertIsDisplayed()
            onNodeWithText("Back").performClick()
            onNodeWithText("Your wheel starts here.").assertIsDisplayed()

            onNodeWithText("Add card").performClick()
            onNodeWithText("New card").assertIsDisplayed()
            onNodeWithText("Cancel").performClick()
            onNodeWithText("Your wheel starts here.").assertIsDisplayed()
        }
    }

    @Test
    fun addingInAPopupValidatesThenSavesAndSelectsTheNewCard() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies = AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO })
            setContent { App(dependencies) }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Your wheel starts here.").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Add card").performClick()
            onNodeWithTag("add-card-dialog").assertIsDisplayed()
            onNodeWithTag("wheel").assertExists()
            onNodeWithText("Save").performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Give the card a topic.").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("topic").performScrollTo().performTextInput("SQL")
            onNodeWithTag("question").performScrollTo().performTextInput("What is an index?")
            onNodeWithTag("answer").performScrollTo().performTextInput("A lookup structure.")
            onNodeWithText("Save").performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithTag("add-card-dialog").fetchSemanticsNodes().isEmpty() &&
                    onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("question").assertTextEquals("What is an index?")
            onNodeWithTag("slot-0").assertIsDisplayed()
            assertEquals(1, runBlocking { testWheel.wheel.cards().size })
        }
    }

    @Test
    fun cancellingThePopupDoesNotSaveAndReopeningStartsAnEmptyCard() = runComposeUiTest {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val dependencies = AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO })
            setContent { App(dependencies) }
            onNodeWithText("Add card").performClick()
            onNodeWithTag("topic").performTextInput("Discard this")
            onNodeWithText("Cancel").performClick()
            onNodeWithTag("add-card-dialog").assertDoesNotExist()
            onNodeWithTag("wheel").assertIsDisplayed()
            assertEquals(0, runBlocking { testWheel.wheel.cards().size })
            onNodeWithText("Add card").performClick()
            onNodeWithText("Discard this").assertDoesNotExist()
        }
    }
}
