package ru.wizand.autocamrecorder.util

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class ScreenStateBus @Inject constructor() {
    private val _ecoActive = MutableStateFlow(false)
    val ecoActive: StateFlow<Boolean> = _ecoActive.asStateFlow()

    fun setEcoActive(active: Boolean) {
        _ecoActive.value = active
    }
}
