package ru.wizand.autocamrecorder.presentation.screens.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository

@HiltViewModel
class PlayerViewModel @Inject constructor(
    repository: RecordingRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val sessionId: String = checkNotNull(savedStateHandle["sessionId"])
    private val fileId: String? = savedStateHandle.get<String>("fileId")?.takeIf { it.isNotBlank() }

    val files: StateFlow<List<RecordingFile>> = repository.observeFiles(sessionId)
        .map { list ->
            val ok = list.filter { it.status == FileStatus.OK }.sortedBy { it.segmentIndex }
            if (fileId != null) ok.filter { it.id == fileId } else ok
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
