package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.AppInfo
import dev.sabti.againandagain.ui.theme.StatusPill
import dev.sabti.againandagain.ui.theme.StatusTone

/** The home screen: the half-wheel on the left and the review panel on the right. */
@Composable
fun WheelScreen(
    viewModel: WheelViewModel,
    onAddCard: () -> Unit,
    onAllCards: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Coming back from another screen, the cards may have changed.
    LaunchedEffect(Unit) { viewModel.onUiEvent(WheelUiEvent.Refresh()) }
    WheelScreen(
        uiState = uiState,
        onUiEvent = viewModel::onUiEvent,
        onAddCard = onAddCard,
        onAllCards = onAllCards,
        onSettings = onSettings,
        modifier = modifier,
    )
}

/** The wheel screen for a given [uiState], used by previews and tests. */
@Composable
fun WheelScreen(
    uiState: WheelUiState,
    onUiEvent: (WheelUiEvent) -> Unit,
    onAddCard: () -> Unit,
    onAllCards: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Below 600 dp, as on a phone held upright, the wheel goes on top and the review panel below it (D-045).
        val isNarrow = maxWidth < NARROW_WIDTH
        val phoneWheelHeight = minOf(maxHeight * 0.22f, 156.dp)
        Column(modifier = Modifier.fillMaxSize()) {
            Header(
                uiState = uiState,
                isNarrow = isNarrow,
                onAddCard = onAddCard,
                onAllCards = onAllCards,
                onSettings = onSettings,
            )
            val motion = rememberWheelMotionState(uiState, onUiEvent)
            val wheel: @Composable (Modifier) -> Unit = { wheelModifier ->
                HalfWheel(
                    slots = uiState.slots,
                    modifier = wheelModifier,
                    motion = motion,
                    selectedIndex = uiState.selectedIndex,
                    onSelectSlot = { onUiEvent(WheelUiEvent.Select(uiState.selectedIndex + it.position)) },
                )
            }
            val panel: @Composable (Modifier) -> Unit = { panelModifier ->
                Box(
                    modifier = panelModifier,
                    contentAlignment = if (isNarrow) Alignment.TopCenter else Alignment.Center,
                ) {
                    if (!uiState.isLoading) {
                        ReviewPanel(
                            selectedCard = uiState.selectedCard,
                            hasSavedCards = uiState.cardCount > 0,
                            nextReviewLabel = uiState.nextReviewLabel,
                            onUiEvent = onUiEvent,
                            onAddCard = onAddCard,
                        )
                    }
                }
            }
            if (isNarrow) {
                Column(modifier = Modifier.fillMaxSize()) {
                    wheel(Modifier.height(phoneWheelHeight).fillMaxWidth())
                    WheelControls(uiState, onUiEvent)
                    panel(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
                }
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.weight(0.45f)) {
                        wheel(Modifier.weight(1f).fillMaxWidth())
                        Box(Modifier.height(48.dp)) { WheelControls(uiState, onUiEvent) }
                    }
                    panel(Modifier.weight(0.55f).fillMaxSize().padding(24.dp))
                }
            }
        }
        val feedback = remember { SnackbarHostState() }
        LaunchedEffect(uiState.notice) {
            val notice = uiState.notice ?: return@LaunchedEffect
            val result = feedback.showSnackbar(
                message = notice.message,
                actionLabel = if (notice.canUndo) "Undo" else null,
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            onUiEvent(
                if (result == SnackbarResult.ActionPerformed) {
                    WheelUiEvent.Undo(notice.id)
                } else {
                    WheelUiEvent.DismissNotice(notice.id)
                },
            )
        }
        val feedbackPlacement = if (isNarrow) {
            Modifier.align(Alignment.BottomCenter)
        } else {
            Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.55f)
        }
        SnackbarHost(feedback, modifier = feedbackPlacement.padding(12.dp))
    }
}

@Composable
private fun Header(
    uiState: WheelUiState,
    isNarrow: Boolean,
    onAddCard: () -> Unit,
    onAllCards: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title: @Composable () -> Unit = {
        Text(text = wordmark(), style = MaterialTheme.typography.titleLarge)
    }
    val due: @Composable (Modifier) -> Unit = { dueModifier ->
        if (!uiState.isLoading) {
            StatusPill(
                text = dueText(uiState),
                tone = if (uiState.dueCount > 0) StatusTone.DUE else StatusTone.NEUTRAL,
                modifier = dueModifier,
            )
        }
    }
    val actions: @Composable () -> Unit = {
        FilledTonalButton(onClick = onAddCard) { Text("Add card") }
        TextButton(onClick = onAllCards) { Text("All cards") }
        TextButton(onClick = onSettings) { Text("Settings") }
    }
    if (isNarrow) {
        Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                title()
                due(Modifier)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) { actions() }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            title()
            due(Modifier.padding(start = 8.dp))
            Spacer(Modifier.weight(1f))
            actions()
        }
    }
}

/** The name with each "&" in the accent color. */
@Composable
private fun wordmark(): AnnotatedString {
    val accent = MaterialTheme.colorScheme.tertiary
    return buildAnnotatedString {
        AppInfo.NAME.split("&").forEachIndexed { index, part ->
            if (index > 0) withStyle(SpanStyle(color = accent)) { append("&") }
            append(part)
        }
    }
}

private fun dueText(uiState: WheelUiState): String = when {
    uiState.isLoading -> ""
    uiState.dueCount == 0 -> "Nothing due"
    uiState.dueCount == 1 -> "1 card to revise"
    else -> "${uiState.dueCount} cards to revise"
}

private val NARROW_WIDTH = 600.dp
