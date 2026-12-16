package ru.wizand.autocamrecorder.presentation.screens.recordings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.domain.usecase.DeleteRecordingFileUseCase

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
    private val deleteRecordingFile: DeleteRecordingFileUseCase,
    private val operator: ru.wizand.autocamrecorder.data.storage.RecordingFileOperator,
    private val thumbnailLoader: ru.wizand.autocamrecorder.data.storage.ThumbnailLoader,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val sessionId: String = checkNotNull(savedStateHandle["sessionId"])

    val session: StateFlow<RecordingSession?> = repository.observeSession(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val files: StateFlow<List<RecordingFile>> = repository.observeFiles(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _messages = MutableSharedFlow<FileOperationMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<FileOperationMessage> = _messages.asSharedFlow()

    suspend fun thumbnail(uri: String) = thumbnailLoader.load(uri)

    fun shareIntent(file: RecordingFile) = operator.shareIntent(file)
    fun openIntent(file: RecordingFile) = operator.openIntent(file)

    fun deleteFile(file: RecordingFile, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = deleteRecordingFile(file)
            result.onFailure {
                timber.log.Timber.w(it, "Delete failed for %s", file.fileName)
                _messages.tryEmit(FileOperationMessage.DELETE_FAILED)
            }
            onResult(result.isSuccess)
        }
    }

    fun renameFile(file: RecordingFile, newName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = operator.rename(file, newName)
            result.onSuccess { repository.updateFile(it) }
            result.onFailure {
                timber.log.Timber.w(it, "Rename failed for %s", file.fileName)
                _messages.tryEmit(FileOperationMessage.RENAME_FAILED)
            }
            onResult(result.isSuccess)
        }
    }
}

enum class FileOperationMessage { DELETE_FAILED, RENAME_FAILED }