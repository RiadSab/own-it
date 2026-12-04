package dev.sabti.againandagain.ui.wheel

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import dev.sabti.againandagain.core.card.CardSource
import dev.sabti.againandagain.core.card.Recall
import dev.sabti.againandagain.ui.App
import dev.sabti.againandagain.ui.AppDependencies
import dev.sabti.againandagain.ui.TestWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days

@OptIn(ExperimentalTestApi::class)
class WheelCompletionTest {
    @Test
    fun finishingTheOnlyCardLeavesItReachableByDraggingOnDesktop() = checkSingleCardCompletion(Size(1000f, 680f))

    @Test
    fun finishingTheOnlyCardLeavesItReachableByDraggingOnPhone() = checkSingleCardCompletion(Size(320f, 680f))

    @Test
    fun undoRestoresTheDueCardOnDesktop() = checkUndo(Size(1000f, 680f))

    @Test
    fun undoRestoresTheDueCardOnPhone() = checkUndo(Size(320f, 680f))

    @Test
    fun phoneReadingOpensInTheBrowserAndCanBeCompletedAndUndone() = runSkikoComposeUiTest(size = Size(320f, 680f)) {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val source = CardSource.Link("https://example.org/indexes")
            val id = runBlocking { testWheel.add("Database indexes", source = source) }
            val original = runBlocking { testWheel.wheel.find(id) }
            testWheel.advanceBy(1.days)
            val attempts = mutableListOf<String>()
            val browser = object : UriHandler {
                override fun openUri(uri: String) {
                    attempts.add(uri)
                    if (attempts.size == 1) throw IllegalArgumentException("Browser unavailable")
                }
            }
            setContent {
                CompositionLocalProvider(LocalUriHandler provides browser) {
                    App(AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO }))
                }
            }
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Mark revised").assertDoesNotExist()
            onNodeWithText("Open reading").performScrollTo().performClick()
            onNodeWithText(source.url).assertExists()
            onNodeWithText("Mark revised").assertDoesNotExist()
            onNodeWithText("Open reading").performScrollTo().performClick()
            assertEquals(listOf(source.url, source.url), attempts)
            onNodeWithText("Mark revised").assertIsDisplayed()
            assertEquals(original, runBlocking { testWheel.wheel.find(id) })
            onNodeWithText("Mark revised").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("caught-up").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Next review in 3 days").assertIsDisplayed()
            assertEquals(Recall.REVISED, runBlocking { testWheel.wheel.find(id)?.reviews?.single()?.recall })
            onNodeWithText("Undo").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty() }
            assertEquals(original?.schedule, runBlocking { testWheel.wheel.find(id)?.schedule })
            assertEquals(original?.reviews, runBlocking { testWheel.wheel.find(id)?.reviews })
            onNodeWithText("Mark revised").assertDoesNotExist()
        }
    }

    private fun checkUndo(size: Size) = runSkikoComposeUiTest(size = size) {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val id = runBlocking { testWheel.add("Database indexes") }
            testWheel.advanceBy(1.days)
            setContent { App(AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO })) }
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Remembered").assertIsDisplayed().assertIsNotEnabled()
            onNodeWithText("Forgot").assertIsNotEnabled()
            onNodeWithText("Show answer").assertIsDisplayed().performClick()
            onNodeWithText("Remembered").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Undo").assertIsDisplayed().performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("question").assertTextEquals("Question about Database indexes")
            assertEquals(0, runBlocking { testWheel.wheel.find(id)?.reviews?.size })
        }
    }

    private fun checkSingleCardCompletion(size: Size) = runSkikoComposeUiTest(size = size) {
        TestWheel(Dispatchers.IO).use { testWheel ->
            val id = runBlocking { testWheel.add("Database indexes") }
            testWheel.advanceBy(1.days)
            val dependencies = AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO })
            setContent { App(dependencies) }
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty() }
            val wheelBounds = onNodeWithTag("wheel").getBoundsInRoot()
            onNodeWithText("Show answer").assertIsDisplayed().performClick()
            onNodeWithTag("answer").performScrollTo().assertIsDisplayed()
            assertEquals(0, runBlocking { testWheel.wheel.find(id)?.reviews?.size })
            onNodeWithText("Remembered").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("caught-up").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("caught-up").assertIsDisplayed()
            onNodeWithText("Next review in 3 days").assertIsDisplayed()
            onNodeWithTag("question").assertDoesNotExist()
            onNodeWithTag("empty-slot-0").assertIsDisplayed()
            onNodeWithTag("slot-1").assertIsDisplayed()
            assertEquals(wheelBounds, onNodeWithTag("wheel").getBoundsInRoot())

            onNodeWithTag("wheel").performTouchInput { swipeUp(durationMillis = 600) }
            onNodeWithTag("question").assertTextEquals("Question about Database indexes")
            assertEquals(wheelBounds, onNodeWithTag("wheel").getBoundsInRoot())
            onNodeWithTag("slot-0").assertTextContains("next review in 3 days", substring = true)
            onNodeWithText("Show answer").performScrollTo().performClick()
            onNodeWithText("Remembered").assertDoesNotExist()
            onNodeWithText("Forgot").assertDoesNotExist()
            onNodeWithTag("wheel").performKeyInput { pressKey(Key.MoveHome) }
            onNodeWithTag("caught-up").assertIsDisplayed()
            onNodeWithTag("question").assertDoesNotExist()
            assertEquals(1, runBlocking { testWheel.wheel.find(id)?.reviews?.size })
            assertEquals(1, runBlocking { testWheel.wheel.cards().size })
        }
    }
}
