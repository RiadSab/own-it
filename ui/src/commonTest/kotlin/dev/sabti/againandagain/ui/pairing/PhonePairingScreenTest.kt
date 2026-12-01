package dev.sabti.againandagain.ui.pairing

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PhonePairingScreenTest {
    @Test
    fun typedPairingAndCameraAreBothReachable() = runComposeUiTest {
        val events = mutableListOf<PhonePairingUiEvent>()
        setContent {
            MaterialTheme {
                PhonePairingScreen(PhonePairingUiState(address = "10.0.2.2:53217", code = "ABCD2345"), events::add, {})
            }
        }
        onNodeWithText("Scan QR code").performClick()
        onNodeWithText("Pair").performClick()
        assertEquals(listOf<PhonePairingUiEvent>(PhonePairingUiEvent.Scan, PhonePairingUiEvent.Pair), events)
    }

    @Test
    fun busyStatePreventsAnotherPairingAndTheResultIsVisible() = runComposeUiTest {
        setContent {
            MaterialTheme {
                PhonePairingScreen(PhonePairingUiState(isBusy = true, message = "Computer not reachable."), {}, {})
            }
        }
        onNodeWithText("Scan QR code").assertIsNotEnabled()
        onNodeWithText("Pairing…").assertIsNotEnabled()
        onNodeWithText("Computer not reachable.").assertIsDisplayed()
    }
}
