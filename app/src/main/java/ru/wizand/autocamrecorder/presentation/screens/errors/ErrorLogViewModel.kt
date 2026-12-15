package ru.wizand.autocamrecorder.presentation.screens.errors

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import ru.wizand.autocamrecorder.domain.model.ErrorEntry
import ru.wizand.autocamrecorder.domain.repository.ErrorLogRepository

@HiltViewModel
class ErrorLogViewModel @Inject constructor(
    repository: ErrorLogRepository,
) : ViewModel() {
    val entries: StateFlow<List<ErrorEntry>> = repository.observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
