package ru.wizand.autocamrecorder.presentation.screens.recordings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository

@HiltViewModel
class RecordingsViewModel @Inject constructor(
    repository: RecordingRepository,
) : ViewModel() {
    val sessions: StateFlow<List<RecordingSession>> = repository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    private val repository: RecordingRepository,
    private val operator: ru.wizand.autocamrecorder.data.storage.RecordingFileOperator,
    private val thumbnailLoader: ru.wizand.autocamrecorder.data.storage.ThumbnailLoader,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val sessionId: String = checkNotNull(savedStateHandle["sessionId"])

    val session: StateFlow<RecordingSession?> = repository.observeSession(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val files: StateFlow<List<RecordingFile>> = repository.observeFiles(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    suspend fun thumbnail(uri: String) = thumbnailLoader.load(uri)

    fun shareIntent(file: RecordingFile) = operator.shareIntent(file)
    fun openIntent(file: RecordingFile) = operator.openIntent(file)

    fun deleteFile(file: RecordingFile, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = operator.delete(file)
            if (result.isSuccess) repository.deleteFile(file.id)
            onResult(result.isSuccess)
        }
    }

    fun renameFile(file: RecordingFile, newName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = operator.rename(file, newName)
            result.onSuccess { repository.updateFile(it) }
            onResult(result.isSuccess)
        }
    }
}
