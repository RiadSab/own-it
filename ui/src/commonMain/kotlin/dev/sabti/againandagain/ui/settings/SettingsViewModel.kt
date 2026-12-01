package dev.sabti.againandagain.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.reminder.ReminderSettings
import dev.sabti.againandagain.core.wheel.JoinDelayResult
import dev.sabti.againandagain.core.wheel.ReminderSettingsResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import dev.sabti.againandagain.ui.Reminders
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Duration

/**
 * Drives the settings screen: the join delay that every process shares (D-038) and, where the platform has
 * [reminders], the daily reminder (D-047).
 */
class SettingsViewModel(private val wheel: RevisionWheel, private val reminders: Reminders? = null) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    // Each event reads the state the previous one left, so two quick taps cannot undo each other.
    private val events = Mutex()

    init {
        viewModelScope.launch {
            val delay = wheel.joinDelay()
            val reminder = if (reminders != null) wheel.reminderSettings() else null
            _uiState.update { it.copy(joinDelay = delay, reminder = reminder) }
        }
    }

    /** Handles what the user does on the screen, one event after the other in the order they came. */
    fun onUiEvent(event: SettingsUiEvent) {
        viewModelScope.launch {
            events.withLock { handle(event) }
        }
    }

    private suspend fun handle(event: SettingsUiEvent) {
        when (event) {
            is SettingsUiEvent.SelectJoinDelay -> selectJoinDelay(event.delay)
            is SettingsUiEvent.SetReminderEnabled -> setReminderEnabled(event.isEnabled)
            is SettingsUiEvent.SelectReminderTime -> selectReminderTime(event.minuteOfDay)
        }
    }

    private suspend fun selectJoinDelay(delay: Duration) {
        when (wheel.setJoinDelay(delay)) {
            is JoinDelayResult.Saved -> _uiState.update { it.copy(joinDelay = delay) }
            JoinDelayResult.OutOfRange -> Unit
        }
    }

    private suspend fun setReminderEnabled(isEnabled: Boolean) {
        val reminders = reminders ?: return
        val current = _uiState.value.reminder ?: return
        // The permission is asked when the user turns reminders on, so the reason for it is clear (D-047).
        if (isEnabled && !reminders.requestPermission()) {
            _uiState.update { it.copy(isNotificationPermissionDenied = true) }
            return
        }
        save(current.copy(isEnabled = isEnabled))
        _uiState.update { it.copy(isNotificationPermissionDenied = false) }
    }

    private suspend fun selectReminderTime(minuteOfDay: Int) {
        val current = _uiState.value.reminder ?: return
        save(current.copy(minuteOfDay = minuteOfDay))
    }

    private suspend fun save(reminder: ReminderSettings) {
        when (wheel.setReminderSettings(reminder)) {
            is ReminderSettingsResult.Saved -> {
                reminders?.schedule(reminder)
                _uiState.update { it.copy(reminder = reminder) }
            }

            ReminderSettingsResult.InvalidTime -> Unit
        }
    }
}
