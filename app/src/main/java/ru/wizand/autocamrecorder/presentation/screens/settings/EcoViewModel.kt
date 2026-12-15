package ru.wizand.autocamrecorder.presentation.screens.settings

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import ru.wizand.autocamrecorder.util.ScreenStateBus

@HiltViewModel
class EcoViewModel @Inject constructor(
    private val screenStateBus: ScreenStateBus,
) : ViewModel() {
    fun setEcoActive(active: Boolean) = screenStateBus.setEcoActive(active)
}
