package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WheelMotionTest {
    @Test
    fun aTouchDragSelectsTheCardUnderThePointer() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }

        onNodeWithTag("wheel").performTouchInput { swipeUp(durationMillis = 600) }

        runOnIdle { assertTrue(browser.state.selectedIndex > 0) }
        onNodeWithTag("question").assertTextEquals("Question ${browser.state.selectedIndex}")
        assertSelectionAtPointer()
    }

    @Test
    fun mouseDraggingAndWheelScrollingBothTurnTheWheel() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        onNodeWithTag("wheel").performMouseInput {
            moveTo(Offset(width * 0.7f, height * 0.75f))
            press()
            moveTo(Offset(width * 0.7f, height * 0.5f), delayMillis = 250)
            moveTo(Offset(width * 0.7f, height * 0.25f), delayMillis = 250)
            release()
        }
        var afterDrag = 0
        runOnIdle {
            afterDrag = browser.state.selectedIndex
            assertTrue(afterDrag > 0, "mouse dragging moves the selection")
        }

        onNodeWithTag("wheel").performMouseInput {
            moveTo(center)
            scroll(2f)
        }

        runOnIdle {
            assertTrue(browser.state.selectedIndex > afterDrag, "mouse wheel scrolling moves to later wheel positions")
        }
        onNodeWithTag("question").assertTextEquals("Question ${browser.state.selectedIndex}")
        assertSelectionAtPointer()
    }

    @Test
    fun aWheelChipSelectsItsCardAndEndReachesTheLast() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }

        onNodeWithTag("slot-3").performClick()
        onNodeWithTag("question").assertTextEquals("Question 3")
        onNodeWithTag("wheel").performKeyInput { pressKey(Key.MoveEnd) }

        onNodeWithTag("question").assertTextEquals("Question 39")
        runOnIdle { assertEquals(39, browser.state.selectedIndex) }
        assertSelectionAtPointer()
    }

    @Test
    fun theKeyboardTurnsTheWheelWithoutAnyControlBar() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        onNodeWithText("Next").assertDoesNotExist()
        onNodeWithText("Previous").assertDoesNotExist()
        val wheel = onNodeWithTag("wheel")

        wheel.performKeyInput { pressKey(Key.DirectionDown) }
        onNodeWithTag("question").assertTextEquals("Question 1")
        wheel.performKeyInput { pressKey(Key.PageDown) }
        onNodeWithTag("question").assertTextEquals("Question 7")
        wheel.performKeyInput { pressKey(Key.DirectionUp) }
        onNodeWithTag("question").assertTextEquals("Question 6")
        wheel.performKeyInput { pressKey(Key.MoveEnd) }
        onNodeWithTag("question").assertTextEquals("Question 39")
        wheel.performKeyInput { pressKey(Key.MoveHome) }
        onNodeWithTag("question").assertTextEquals("Question 0")
        assertSelectionAtPointer()
    }

    @Test
    fun holdingAnArrowKeyMovesOneCardPerRepeatAndTheWheelKeepsUp() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        mainClock.autoAdvance = false
        val wheel = onNodeWithTag("wheel")

        // A held key repeats about every 40 ms; each repeat must move exactly one card, never back.
        repeat(12) {
            wheel.performKeyInput { pressKey(Key.DirectionDown) }
            mainClock.advanceTimeBy(40)
        }

        runOnIdle { assertEquals(12, browser.state.selectedIndex) }
        assertTrue(
            browser.scrolledBack.isEmpty(),
            "the wheel reported positions behind the keys: ${browser.scrolledBack}",
        )
        // Released, the wheel catches up with the selection within a short settle.
        mainClock.advanceTimeBy(600)
        mainClock.autoAdvance = true
        onNodeWithTag("question").assertTextEquals("Question 12")
        assertSelectionAtPointer()
    }

    @Test
    fun screenReadersTurnTheWheelThroughItsActions() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        val wheel = onNodeWithTag("wheel")

        wheel.performCustomAccessibilityActionWithLabel("Next card")
        onNodeWithTag("question").assertTextEquals("Question 1")
        wheel.performCustomAccessibilityActionWithLabel("Last card")
        onNodeWithTag("question").assertTextEquals("Question 39")
        wheel.performCustomAccessibilityActionWithLabel("Previous card")
        onNodeWithTag("question").assertTextEquals("Question 38")
        wheel.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "39 of 40"))
    }

    @Test
    fun reducedMotionStillAllowsDraggingAndSelectingTheLastCard() = runComposeUiTest(
        effectContext = object : MotionDurationScale {
            override val scaleFactor: Float = 0f
        },
    ) {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        onNodeWithTag("wheel").performTouchInput { swipeUp(durationMillis = 300) }
        runOnIdle { assertTrue(browser.state.selectedIndex > 0) }
        onNodeWithTag("wheel").performKeyInput { pressKey(Key.MoveEnd) }

        onNodeWithTag("question").assertTextEquals("Question 39")
        assertSelectionAtPointer()
    }

    private fun ComposeUiTest.assertSelectionAtPointer() {
        val wheel = onNodeWithTag("wheel").getBoundsInRoot()
        val selected = onNodeWithTag("slot-0").getBoundsInRoot()
        val wheelCenter = (wheel.top.value + wheel.bottom.value) / 2f
        val selectedCenter = (selected.top.value + selected.bottom.value) / 2f
        assertTrue(abs(wheelCenter - selectedCenter) < 1f, "the selected card snaps to the pointer")
    }

    @Test
    fun aFractionalDragConsumesOnlyTheAvailableDistanceAtBothEnds() {
        val motion = WheelMotionState(initialIndex = 1, itemCount = 3)
        motion.spacingPx = 40f

        assertEquals(-20f, motion.scrollableState.dispatchRawDelta(-20f))
        assertEquals(1.5f, motion.position)
        assertEquals(-20f, motion.scrollableState.dispatchRawDelta(-400f))
        assertEquals(2f, motion.position)
        assertEquals(80f, motion.scrollableState.dispatchRawDelta(400f))
        assertEquals(0f, motion.position)
        motion.updateCount(0)
        assertEquals(0f, motion.scrollableState.dispatchRawDelta(-400f))
        assertEquals(0f, motion.position)
    }

    private class TestBrowser {
        var state by mutableStateOf(stateAt(0))
        val scrolledBack = mutableListOf<Int>()

        @androidx.compose.runtime.Composable
        fun Screen(modifier: Modifier = Modifier) {
            Box(modifier = modifier.size(width = 1000.dp, height = 680.dp)) {
                WheelScreen(
                    uiState = state,
                    onUiEvent = { event ->
                        when (event) {
                            is WheelUiEvent.Scrolled -> {
                                if (event.index < state.selectedIndex) scrolledBack += event.index
                                state = stateAt(event.index, state.scrollRequest)
                            }

                            is WheelUiEvent.Select -> {
                                val request = WheelScrollRequest(
                                    event.index,
                                    state.scrollRequest.sequence + 1,
                                    animated = event.animated,
                                )
                                state = stateAt(event.index, request)
                            }

                            else -> Unit
                        }
                    },
                    onAddCard = {},
                    onAllCards = {},
                    onSettings = {},
                )
            }
        }
    }
}

private fun stateAt(index: Int, request: WheelScrollRequest = WheelScrollRequest()): WheelUiState = WheelUiState(
    isLoading = false,
    cardCount = 40,
    dueCount = 40,
    selectedIndex = index,
    scrollRequest = request,
    slots = ((index - 7).coerceAtLeast(0)..(index + 7).coerceAtMost(39)).map {
        WheelSlot(
            "card-$it",
            "card-$it",
            "Topic $it",
            "due now",
            it - index,
            if (it ==
                index
            ) {
                SlotKind.CURRENT
            } else {
                SlotKind.DUE
            },
        )
    },
    selectedCard = SelectedCard(
        ReviewCard("card-$index", "Topic $index", "Question $index", "Answer $index"),
        "2026-12-01",
        "due now",
        canReview = true,
    ),
)
