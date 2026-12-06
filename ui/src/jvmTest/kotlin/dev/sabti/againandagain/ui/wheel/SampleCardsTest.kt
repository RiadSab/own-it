package dev.sabti.againandagain.ui.wheel

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.dp
import dev.sabti.againandagain.core.card.SAMPLE_CARDS
import dev.sabti.againandagain.ui.App
import dev.sabti.againandagain.ui.AppDependencies
import dev.sabti.againandagain.ui.TestWheel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

// The first minute of someone trying the app (D-093): sample cards, a review, and Undo.
@OptIn(ExperimentalTestApi::class)
class SampleCardsTest {
    @Test
    fun sampleCardsGiveAReviewToTryAndUndoOnDesktop() = checkFirstMinute(Size(1000f, 680f))

    @Test
    fun sampleCardsGiveAReviewToTryAndUndoOnPhone() = checkFirstMinute(Size(320f, 680f))

    // The two Kotlin Multiplatform sample cards bring a chapter suggestion at once; on a small phone it must not
    // squeeze the question out of the panel (D-098).
    @Test
    fun onASmallPhoneTheSuggestionLeavesTheWholeQuestionAndTheGradesVisible() =
        runSkikoComposeUiTest(size = Size(360f, 740f)) {
            TestWheel(Dispatchers.IO).use { testWheel ->
                setContent { App(AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO })) }
                waitUntil(timeoutMillis = 5_000) {
                    onAllNodesWithTag("sample-cards").fetchSemanticsNodes().isNotEmpty()
                }
                onNodeWithTag("sample-cards").performClick()
                waitUntil(timeoutMillis = 5_000) {
                    onAllNodesWithTag("chapter-suggestion").fetchSemanticsNodes().isNotEmpty()
                }
                mainClock.advanceTimeBy(1_000)

                val screen = onRoot().getBoundsInRoot()
                val wheel = onNodeWithTag("wheel").getBoundsInRoot()
                val question = onNodeWithTag("question").getBoundsInRoot()
                assertTrue(question.top >= wheel.bottom, "The question starts under the wheel")
                assertTrue(question.bottom <= screen.bottom, "The whole question is on screen")
                assertTrue(question.bottom - question.top > 60.dp, "The question keeps its lines")

                onNodeWithText("Show answer").performClick()
                mainClock.advanceTimeBy(1_000)
                assertTrue(onNodeWithText("Remembered").getBoundsInRoot().bottom <= screen.bottom)
                onNodeWithText("Remembered").assertIsDisplayed()
            }
        }

    private fun checkFirstMinute(size: Size) = runSkikoComposeUiTest(size = size) {
        TestWheel(Dispatchers.IO).use { testWheel ->
            setContent { App(AppDependencies(testWheel.wheel, emptyFlow(), { Duration.ZERO })) }
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("sample-cards").fetchSemanticsNodes().isNotEmpty() }

            onNodeWithTag("sample-cards").assertIsDisplayed().performClick()

            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("question").assertTextEquals(SAMPLE_CARDS.first().card.question)
            assertEquals(3, runBlocking { testWheel.wheel.cards().size })
            onNodeWithText("Show answer").performClick()
            onNodeWithText("Remembered").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Undo").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Undo").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithTag("question").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("question").assertTextEquals(SAMPLE_CARDS.first().card.question)
            assertEquals(0, runBlocking { testWheel.wheel.due().single().reviews.size })
        }
    }
}
