package dev.sabti.againandagain.ui.pairing

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class DesktopPairingScreenTest {
    @Test
    fun showsQrAddressAndTypedFallbackAndRenewsTheCode() = runComposeUiTest {
        val events = mutableListOf<DesktopPairingUiEvent>()
        setContent {
            MaterialTheme {
                DesktopPairingScreen(
                    DesktopPairingUiState(
                        isStarting = false,
                        addresses = listOf("http://192.168.1.2:53217"),
                        code = "ABCD2345",
                        qrCode = QrCode(List(3) { List(3) { true } }),
                    ),
                    events::add,
                    onBack = {},
                )
            }
        }
        onNodeWithContentDescription("Pairing QR code").assertIsDisplayed()
        onNodeWithText("http://192.168.1.2:53217").assertIsDisplayed()
        onNodeWithText("ABCD2345").assertIsDisplayed()
        onNodeWithText("New code").performClick()
        assertEquals(listOf<DesktopPairingUiEvent>(DesktopPairingUiEvent.RenewCode), events)
    }

    @Test
    fun serverFailureIsVisible() = runComposeUiTest {
        setContent {
            MaterialTheme {
                DesktopPairingScreen(DesktopPairingUiState(isStarting = false, problem = "Port is busy."), {}, {})
            }
        }
        onNodeWithText("Port is busy.").assertIsDisplayed()
    }
}
