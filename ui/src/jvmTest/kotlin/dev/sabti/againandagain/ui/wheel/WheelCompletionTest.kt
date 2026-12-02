package dev.sabti.againandagain.ui.wheel

import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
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
            onNodeWithText("To start").performClick()
            onNodeWithTag("caught-up").assertIsDisplayed()
            onNodeWithTag("question").assertDoesNotExist()
            assertEquals(1, runBlocking { testWheel.wheel.find(id)?.reviews?.size })
            assertEquals(1, runBlocking { testWheel.wheel.cards().size })
        }
    }
}
