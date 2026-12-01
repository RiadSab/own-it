package dev.sabti.againandagain.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.wheel.JoinDelayResult
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** Drives the settings screen: reads and changes the join delay that every process shares (D-038). */
class SettingsViewModel(private val wheel: RevisionWheel) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val delay = wheel.joinDelay()
            _uiState.update { it.copy(joinDelay = delay) }
        }
    }

    /** Stores [delay] as the join delay for cards created from now on. */
    fun selectJoinDelay(delay: Duration) {
        viewModelScope.launch {
            when (wheel.setJoinDelay(delay)) {
                is JoinDelayResult.Saved -> _uiState.update { it.copy(joinDelay = delay) }
                JoinDelayResult.OutOfRange -> Unit
            }
        }
    }
}
