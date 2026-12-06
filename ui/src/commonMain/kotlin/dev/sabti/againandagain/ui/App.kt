package dev.sabti.againandagain.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.assistant.connect.AssistantConnections
import dev.sabti.againandagain.ui.assistant.AssistantAppsScreen
import dev.sabti.againandagain.ui.assistant.AssistantAppsViewModel
import dev.sabti.againandagain.ui.cards.AllCardsScreen
import dev.sabti.againandagain.ui.cards.AllCardsViewModel
import dev.sabti.againandagain.ui.editor.AddCardDialog
import dev.sabti.againandagain.ui.editor.CardDraft
import dev.sabti.againandagain.ui.editor.CardEditorScreen
import dev.sabti.againandagain.ui.editor.CardEditorViewModel
import dev.sabti.againandagain.ui.pairing.DesktopPairing
import dev.sabti.againandagain.ui.pairing.DesktopPairingScreen
import dev.sabti.againandagain.ui.pairing.DesktopPairingViewModel
import dev.sabti.againandagain.ui.pairing.PhonePairingScreen
import dev.sabti.againandagain.ui.pairing.PhonePairingViewModel
import dev.sabti.againandagain.ui.pairing.QrScanner
import dev.sabti.againandagain.ui.settings.AppearanceViewModel
import dev.sabti.againandagain.ui.settings.SettingsScreen
import dev.sabti.againandagain.ui.settings.SettingsViewModel
import dev.sabti.againandagain.ui.sync.PhoneSyncBar
import dev.sabti.againandagain.ui.theme.AppTheme
import dev.sabti.againandagain.ui.theme.isDark
import dev.sabti.againandagain.ui.wheel.WheelScreen
import dev.sabti.againandagain.ui.wheel.WheelUiEvent
import dev.sabti.againandagain.ui.wheel.WheelViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Root of the shared UI, used by the Android, iOS and desktop apps.
 *
 * @param sharedDrafts drafts that other apps shared; each one opens the card editor filled in (D-046).
 * @param reminders the platform's daily reminder, or `null` where there is none (D-047).
 * @param assistantApps connects assistant apps on this computer, or `null` where the platform cannot (D-084).
 * @param onThemeApplied tells the platform which appearance is shown and whether it is dark, at start and after
 *   each change, so that the system bars and keyboard match (D-089).
 */
@Composable
fun App(
    dependencies: AppDependencies,
    modifier: Modifier = Modifier,
    sharedDrafts: Flow<CardDraft> = emptyFlow(),
    reminders: Reminders? = null,
    desktopPairing: DesktopPairing? = null,
    qrScanner: QrScanner? = null,
    assistantApps: AssistantConnections? = null,
    onThemeApplied: (appearance: Appearance, isDark: Boolean) -> Unit = { _, _ -> },
) {
    var destination by remember { mutableStateOf<Destination>(Destination.Wheel) }
    var visits by remember { mutableIntStateOf(0) }
    val goHome = { destination = Destination.Wheel }
    val wheelViewModel = viewModel {
        WheelViewModel(dependencies.wheel, dependencies.utcOffset, dependencies.refreshSignals)
    }

    val appearanceViewModel = viewModel { AppearanceViewModel(dependencies.wheel) }
    val appearance by appearanceViewModel.appearance.collectAsStateWithLifecycle()
    val isDark = appearance.isDark()
    // The platform matches what it draws itself, such as the status bar and the keyboard, to the app's colors.
    LaunchedEffect(appearance, isDark) { onThemeApplied(appearance, isDark) }

    LaunchedEffect(sharedDrafts) {
        sharedDrafts.collect { draft -> destination = Destination.AddCard(visit = ++visits, draft = draft) }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(dependencies.phoneSync, lifecycle) {
        dependencies.phoneSync?.let { sync ->
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { sync.runWhileOpen() }
        }
    }

    // The system Back button, or Esc on the desktop, leads back like the screens' own Back buttons.
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = destination != Destination.Wheel && destination !is Destination.AddCard,
        onBackCompleted = { destination = destination.previous() },
    )

    AppTheme(darkTheme = isDark) {
        // The surface paints behind the system bars too, so that they follow the theme; the content stays clear of them.
        Surface(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.safeDrawingPadding()) {
                dependencies.phoneSync?.let { sync ->
                    PhoneSyncBar(sync, dependencies.utcOffset(), onPair = { destination = Destination.Pairing })
                }
                Box(Modifier.weight(1f)) {
                    when (val current = destination) {
                        Destination.Wheel, is Destination.AddCard -> WheelScreen(
                            viewModel = wheelViewModel,
                            onAddCard = { destination = Destination.AddCard(visit = ++visits) },
                            onAllCards = { destination = Destination.AllCards },
                            onSettings = { destination = Destination.Settings },
                        )

                        is Destination.EditCard -> CardEditorScreen(
                            viewModel = viewModel(key = "edit-${current.cardId}-${current.visit}") {
                                CardEditorViewModel(dependencies.wheel, cardId = current.cardId)
                            },
                            onClose = { destination = Destination.AllCards },
                        )

                        Destination.AllCards -> AllCardsScreen(
                            viewModel = viewModel(key = "all-cards-$visits") {
                                AllCardsViewModel(
                                    dependencies.wheel,
                                    dependencies.utcOffset,
                                    dependencies.refreshSignals,
                                )
                            },
                            onOpenCard = { id ->
                                destination = Destination.EditCard(cardId = id, visit = ++visits)
                            },
                            onBack = goHome,
                        )

                        Destination.Settings -> SettingsScreen(
                            viewModel = viewModel { SettingsViewModel(dependencies.wheel, reminders) },
                            onBack = goHome,
                            onPair = if (desktopPairing != null || dependencies.phoneSync != null) {
                                { destination = Destination.Pairing }
                            } else {
                                null
                            },
                            pairingLabel = if (dependencies.phoneSync != null) "Pair a computer" else "Pair a phone",
                            onAssistantApps = assistantApps?.let { { destination = Destination.AssistantApps } },
                            appearance = appearance,
                            onSelectAppearance = appearanceViewModel::select,
                        )

                        Destination.AssistantApps -> assistantApps?.let { connections ->
                            AssistantAppsScreen(
                                viewModel = viewModel { AssistantAppsViewModel(connections) },
                                onBack = { destination = Destination.Settings },
                            )
                        }

                        Destination.Pairing -> when {
                            desktopPairing != null -> DesktopPairingScreen(
                                viewModel = viewModel { DesktopPairingViewModel(desktopPairing) },
                                onBack = { destination = Destination.Settings },
                            )

                            dependencies.phoneSync != null -> PhonePairingScreen(
                                viewModel = viewModel { PhonePairingViewModel(dependencies.phoneSync) },
                                scanner = qrScanner,
                                onBack = { destination = Destination.Settings },
                            )
                        }
                    }
                }
            }
            (destination as? Destination.AddCard)?.let { adding ->
                AddCardDialog(
                    viewModel = viewModel(key = "add-${adding.visit}") {
                        CardEditorViewModel(dependencies.wheel, cardId = null, draft = adding.draft)
                    },
                    onSaved = { id ->
                        wheelViewModel.onUiEvent(WheelUiEvent.Refresh(selectCardId = id))
                        goHome()
                    },
                    onDismiss = goHome,
                )
            }
        }
    }
}
