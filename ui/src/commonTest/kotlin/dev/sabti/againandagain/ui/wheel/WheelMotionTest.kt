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
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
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

        runOnIdle { assertTrue(browser.state.browseIndex > 0) }
        onNodeWithTag("question").assertTextEquals("Question ${browser.state.browseIndex}")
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
            afterDrag = browser.state.browseIndex
            assertTrue(afterDrag > 0, "mouse dragging moves the selection")
        }

        onNodeWithTag("wheel").performMouseInput {
            moveTo(center)
            scroll(2f)
        }

        runOnIdle {
            assertTrue(browser.state.browseIndex > afterDrag, "mouse wheel scrolling moves towards older cards")
        }
        onNodeWithTag("question").assertTextEquals("Question ${browser.state.browseIndex}")
        assertSelectionAtPointer()
    }

    @Test
    fun aWheelChipSelectsItsCardAndTheSliderReachesTheOldest() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }

        onNodeWithTag("slot-3").performClick()
        onNodeWithTag("question").assertTextEquals("Question 3")
        onNodeWithContentDescription("Saved cards, newest to oldest")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(39f) }

        onNodeWithTag("question").assertTextEquals("Question 39")
        runOnIdle { assertEquals(39, browser.state.browseIndex) }
        assertSelectionAtPointer()
    }

    @Test
    fun theNativeSliderCanNavigateToTheEndsWithAKeyboard() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        val slider = onNodeWithContentDescription("Saved cards, newest to oldest")
        slider.performSemanticsAction(SemanticsActions.RequestFocus) { it() }

        slider.performKeyInput { pressKey(Key.MoveEnd) }
        onNodeWithTag("question").assertTextEquals("Question 39")
        slider.performKeyInput { pressKey(Key.MoveHome) }
        onNodeWithTag("question").assertTextEquals("Question 0")
    }

    @Test
    fun reducedMotionStillAllowsDraggingAndSelectingTheOldestCard() = runComposeUiTest(
        effectContext = object : MotionDurationScale {
            override val scaleFactor: Float = 0f
        },
    ) {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        onNodeWithTag("wheel").performTouchInput { swipeUp(durationMillis = 300) }
        runOnIdle { assertTrue(browser.state.browseIndex > 0) }
        onNodeWithContentDescription("Saved cards, newest to oldest")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(39f) }

        onNodeWithTag("question").assertTextEquals("Question 39")
        assertSelectionAtPointer()
    }

    @Test
    fun returningToBrowseKeepsTheManuallyScrolledCardInsteadOfAnOldNavigationTarget() = runComposeUiTest {
        val browser = TestBrowser()
        setContent { browser.Screen() }
        onNodeWithTag("slot-3").performClick()
        onNodeWithTag("wheel").performTouchInput { swipeUp(durationMillis = 600) }
        var selected = 0
        runOnIdle {
            selected = browser.state.browseIndex
            assertTrue(selected > 3)
        }

        onNodeWithText("Review").performClick()
        onNodeWithText("Browse").performClick()

        onNodeWithTag("question").assertTextEquals("Question $selected")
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

        @androidx.compose.runtime.Composable
        fun Screen(modifier: Modifier = Modifier) {
            Box(modifier = modifier.size(width = 1000.dp, height = 680.dp)) {
                WheelScreen(
                    uiState = state,
                    onUiEvent = { event ->
                        when (event) {
                            is WheelUiEvent.BrowseScrolled -> state = stateAt(event.index, state.browseScrollRequest)

                            is WheelUiEvent.ChangeMode -> state = state.copy(mode = event.mode)

                            is WheelUiEvent.BrowseTo -> {
                                val request = BrowseScrollRequest(
                                    event.index,
                                    state.browseScrollRequest.sequence + 1,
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

private fun stateAt(index: Int, request: BrowseScrollRequest = BrowseScrollRequest()): WheelUiState = WheelUiState(
    isLoading = false,
    mode = WheelMode.BROWSE,
    cardCount = 40,
    browseIndex = index,
    browseScrollRequest = request,
    slots = ((index - 7).coerceAtLeast(0)..(index + 7).coerceAtMost(39)).map {
        WheelSlot(
            "card-$it",
            "card-$it",
            "Topic $it",
            "learned",
            it - index,
            if (it ==
                index
            ) {
                SlotKind.CURRENT
            } else {
                SlotKind.SAVED
            },
        )
    },
    browsedCard = BrowsedCard(
        ReviewCard("card-$index", "Topic $index", "Question $index", "Answer $index"),
        "2026-12-01",
        "learned",
    ),
)
