package dev.sabti.againandagain.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sabti.againandagain.core.appearance.Appearance
import dev.sabti.againandagain.core.wheel.RevisionWheel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Holds the appearance for the whole app, so that a choice in the settings recolors every screen at once (D-089).
 * It starts with [Appearance.DEFAULT] until the stored choice is read.
 */
class AppearanceViewModel(private val wheel: RevisionWheel) : ViewModel() {
    private val _appearance = MutableStateFlow(Appearance.DEFAULT)
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    init {
        viewModelScope.launch { _appearance.value = wheel.appearance() }
    }

    /** Applies [appearance] right away and keeps it for the next launches. */
    fun select(appearance: Appearance) {
        _appearance.value = appearance
        viewModelScope.launch { wheel.setAppearance(appearance) }
    }
}
