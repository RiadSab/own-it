package dev.sabti.againandagain.ui.wheel

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sabti.againandagain.core.AppInfo
import dev.sabti.againandagain.ui.chapter.ChapterDialog
import dev.sabti.againandagain.ui.chapter.ChapterSuggestionCard
import dev.sabti.againandagain.ui.theme.StatusPill
import dev.sabti.againandagain.ui.theme.StatusTone
import kotlin.math.abs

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
    // The wheel turns by hand (drag, scroll) or by keyboard (D-075), so the screen keeps the keyboard focus.
    val focus = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    // A button that had the focus can disappear, such as Show answer once tapped; the focus then comes back. The
    // request runs as an effect, which stops when the screen leaves, so it never targets a screen being removed.
    LaunchedEffect(hasFocus) { if (!hasFocus) focus.requestFocus() }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .onFocusChanged { hasFocus = it.hasFocus }
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { event ->
                val target = wheelIndexAfterKey(event.key, uiState.selectedIndex, uiState.positionCount)
                if (event.type != KeyEventType.KeyDown || target == null) return@onKeyEvent false
                onUiEvent(WheelUiEvent.Select(target, animated = abs(target - uiState.selectedIndex) == 1))
                true
            },
    ) {
        // Below 600 dp, as on a phone held upright, the wheel goes on top and the review panel below it (D-045).
        val isNarrow = maxWidth < NARROW_WIDTH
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
                    modifier = wheelModifier.wheelAccessibility(uiState, onUiEvent),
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
                        // On a phone the whole area under the wheel scrolls, so a long card or the chapter suggestion
                        // never squeezes the question; the wheel above it stays in place (D-086, D-098).
                        Column(
                            modifier = Modifier.widthIn(max = 560.dp)
                                .then(if (isNarrow) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val suggestion: @Composable () -> Unit = {
                                uiState.chapterSuggestion?.let { suggestion ->
                                    ChapterSuggestionCard(
                                        suggestion,
                                        onUiEvent = { onUiEvent(WheelUiEvent.Chapter(it)) },
                                        isCompact = isNarrow,
                                    )
                                }
                            }
                            // On a phone the card under review comes first and keeps the room it needs; the
                            // suggestion is one row under it (D-098).
                            if (!isNarrow) suggestion()
                            ReviewPanel(
                                selectedCard = uiState.selectedCard,
                                hasSavedCards = uiState.cardCount > 0,
                                nextReviewLabel = uiState.nextReviewLabel,
                                onUiEvent = onUiEvent,
                                onAddCard = onAddCard,
                                scrollsInside = !isNarrow,
                            )
                            if (isNarrow) suggestion()
                        }
                    }
                }
            }
            if (isNarrow) {
                // The wheel takes a fixed share of the phone, so its cards never move while the panel grows (D-086).
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val wheelHeight = (maxHeight * PHONE_WHEEL_SHARE).coerceAtLeast(MIN_PHONE_WHEEL)
                    Column(modifier = Modifier.fillMaxSize()) {
                        wheel(Modifier.height(wheelHeight).fillMaxWidth())
                        panel(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    wheel(Modifier.weight(0.45f).fillMaxHeight())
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
        uiState.chapterDraft?.let { draft ->
            ChapterDialog(draft, onUiEvent = { onUiEvent(WheelUiEvent.Chapter(it)) })
        }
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

/** Screen readers turn the wheel through actions, since it has no visible controls. */
private fun Modifier.wheelAccessibility(uiState: WheelUiState, onUiEvent: (WheelUiEvent) -> Unit): Modifier =
    semantics {
        val index = uiState.selectedIndex
        val count = uiState.positionCount
        stateDescription = if (uiState.selectedCard == null) {
            "All caught up"
        } else {
            "${index + 1 - uiState.savedCardOffset} of ${uiState.cardCount}"
        }
        fun turnTo(label: String, target: Int) = CustomAccessibilityAction(label) {
            onUiEvent(WheelUiEvent.Select(target, animated = abs(target - index) == 1))
            true
        }
        customActions = buildList {
            if (index > 0) add(turnTo("Previous card", index - 1))
            if (index < count - 1) add(turnTo("Next card", index + 1))
            if (index > 1) add(turnTo("First position", 0))
            if (index < count - 2) add(turnTo("Last card", count - 1))
        }
    }

/** The name with its last word, "it", in the accent color. */
@Composable
private fun wordmark(): AnnotatedString {
    val accent = MaterialTheme.colorScheme.tertiary
    val lastWord = AppInfo.NAME.substringAfterLast(' ')
    return buildAnnotatedString {
        append(AppInfo.NAME.removeSuffix(lastWord))
        withStyle(SpanStyle(color = accent)) { append(lastWord) }
    }
}

private fun dueText(uiState: WheelUiState): String = when {
    uiState.isLoading -> ""
    uiState.dueCount == 0 -> "Nothing due"
    uiState.dueCount == 1 -> "1 card to revise"
    else -> "${uiState.dueCount} cards to revise"
}

private val NARROW_WIDTH = 600.dp

// On a phone the wheel takes this share of the height below the header, and never less than MIN_PHONE_WHEEL
// (D-072, D-086); the review panel gets the rest and scrolls inside its card when a card is longer.
private const val PHONE_WHEEL_SHARE = 0.45f
private val MIN_PHONE_WHEEL = 156.dp
