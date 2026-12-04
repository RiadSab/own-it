package dev.sabti.againandagain.ui.wheel

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.unit.DpRect
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WheelSizeTest {
    @Test
    fun theWheelAndItsCardsGrowOnALargeWindow() {
        val small = selectedSlotAt(Size(1000f, 680f))
        val large = selectedSlotAt(Size(1850f, 1130f))

        assertTrue(large.bottom - large.top > (small.bottom - small.top) * 1.4f, "taller slots")
        assertTrue(large.right - large.left > (small.right - small.left) * 1.4f, "wider cards")
    }

    private fun selectedSlotAt(size: Size): DpRect {
        var bounds: DpRect? = null
        runSkikoComposeUiTest(size = size) {
            setContent {
                WheelScreen(
                    uiState = WheelUiState(
                        isLoading = false,
                        cardCount = 1,
                        dueCount = 1,
                        slots = listOf(WheelSlot("card-1", "card-1", "SQL", "due now", 0, SlotKind.CURRENT)),
                    ),
                    onUiEvent = {},
                    onAddCard = {},
                    onAllCards = {},
                    onSettings = {},
                )
            }
            bounds = onNodeWithTag("slot-0").getBoundsInRoot()
        }
        return checkNotNull(bounds)
    }
}
