package ru.wizand.autocamrecorder.domain.usecase

import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.wizand.autocamrecorder.data.storage.RecordingFileOperator
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository

/**
 * Deletes a recording physically first; the database row (and an empty parent session) is
 * removed only when the file is really gone. On failure the record stays in the database so
 * the user can retry and reconcile stays consistent with the file system.
 */
class DeleteRecordingFileUseCase @Inject constructor(
    private val repository: RecordingRepository,
    private val operator: RecordingFileOperator,
) {
    suspend operator fun invoke(file: RecordingFile): Result<Unit> = withContext(Dispatchers.IO) {
        if (file.status == FileStatus.WRITING) {
            return@withContext Result.failure(IllegalStateException("Cannot delete a file that is being recorded"))
        }
        operator.delete(file).onSuccess {
            repository.deleteFile(file.id)
        }
    }
}