package dev.sabti.againandagain.ui.editor

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AddCardDialogTest {
    @Test
    fun shortPhoneWindowKeepsSaveAndCancelVisibleWhileFieldsScroll() = runSkikoComposeUiTest(size = Size(320f, 360f)) {
        val events = mutableListOf<CardEditorUiEvent>()
        var dismissed = false
        setContent { AddCardDialog(CardEditorUiState(), { events += it }, { dismissed = true }) }
        onNodeWithText("Save").assertIsDisplayed()
        onNodeWithText("Cancel").assertIsDisplayed()
        onNodeWithTag("source").performScrollTo().assertIsDisplayed()
        onNodeWithText("Save").performClick()
        assertEquals(listOf<CardEditorUiEvent>(CardEditorUiEvent.Save), events)
        onNodeWithText("Cancel").performClick()
        runOnIdle { assertEquals(true, dismissed) }
    }

    @Test
    fun escapeDismissesThePopup() = runSkikoComposeUiTest {
        var dismissed = false
        setContent { AddCardDialog(CardEditorUiState(), {}, { dismissed = true }) }
        onNodeWithTag("topic").performClick().performKeyInput { pressKey(Key.Escape) }
        runOnIdle { assertEquals(true, dismissed) }
    }
}
