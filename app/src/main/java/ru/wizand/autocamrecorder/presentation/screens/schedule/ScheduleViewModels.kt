package ru.wizand.autocamrecorder.presentation.screens.schedule

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule
import ru.wizand.autocamrecorder.service.schedule.ScheduleManager

@HiltViewModel
class ScheduleListViewModel @Inject constructor(
    private val scheduleManager: ScheduleManager,
) : ViewModel() {
    val schedules: StateFlow<List<RecordingSchedule>> = scheduleManager.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { scheduleManager.setEnabled(id, enabled) }
    }

    fun delete(id: String) {
        viewModelScope.launch { scheduleManager.delete(id) }
    }
}

@HiltViewModel
class ScheduleEditViewModel @Inject constructor(
    private val scheduleManager: ScheduleManager,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val scheduleId: String? = savedStateHandle.get<String>("scheduleId")?.takeIf { it.isNotBlank() }

    private val _draft = MutableStateFlow(RecordingSchedule(id = ""))
    val draft: StateFlow<RecordingSchedule> = _draft.asStateFlow()

    val isNew: Boolean get() = scheduleId == null

    init {
        if (scheduleId != null) {
            viewModelScope.launch {
                scheduleManager.getById(scheduleId)?.let { _draft.value = it }
            }
        }
    }

    fun update(transform: (RecordingSchedule) -> RecordingSchedule) {
        _draft.value = transform(_draft.value)
    }

    fun save(onSaved: () -> Unit) {
        viewModelScope.launch {
            val current = _draft.value
            if (isNew) scheduleManager.create(current) else scheduleManager.update(current)
            onSaved()
        }
    }
}
