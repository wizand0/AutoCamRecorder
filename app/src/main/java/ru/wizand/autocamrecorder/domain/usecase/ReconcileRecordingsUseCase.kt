package ru.wizand.autocamrecorder.domain.usecase

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.wizand.autocamrecorder.data.storage.MediaProbe
import ru.wizand.autocamrecorder.data.storage.RecordingFileOperator
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import timber.log.Timber

data class ReconcileReport(
    val interruptedSessions: Int,
    val recoveredFiles: Int,
    val failedFiles: Int,
    val orphanFiles: Int,
    val missingFiles: Int = 0,
    val removedEmptySessions: Int = 0,
)

@Singleton
class ReconcileRecordingsUseCase @Inject constructor(
    private val repository: RecordingRepository,
    private val storage: RecordingStorage,
    private val mediaProbe: MediaProbe,
    private val fileOperator: RecordingFileOperator,
    private val controller: RecordingController,
) {
    suspend operator fun invoke(): ReconcileReport = withContext(Dispatchers.IO) {
        if (controller.state.value is RecordingState.Recording) {
            Timber.i("Reconcile skipped: recording is active")
            return@withContext ReconcileReport(0, 0, 0, 0)
        }

        var interrupted = 0
        var recovered = 0
        var failed = 0
        var missing = 0
        var removedEmpty = 0

        val now = System.currentTimeMillis()
        repository.getRunningSessions().forEach { session ->
            runCatching {
                repository.updateSession(
                    session.copy(endTime = now, status = SessionStatus.INTERRUPTED),
                )
                interrupted++
            }.onFailure { Timber.e(it, "Reconcile: failed to interrupt session ${session.id}") }
        }

        repository.getWritingFiles().forEach { file ->
            val probe = runCatching { mediaProbe.probe(file.uri, file.fileSize) }.getOrNull()
            val valid = probe?.valid == true
            runCatching {
                repository.updateFile(
                    file.copy(
                        status = if (valid) FileStatus.OK else FileStatus.FAILED,
                        fileSize = probe?.bytes ?: file.fileSize,
                        durationMs = probe?.durationMs ?: 0L,
                        width = probe?.width ?: 0,
                        height = probe?.height ?: 0,
                    ),
                )
                if (valid) recovered++ else failed++
            }.onFailure { Timber.e(it, "Reconcile: failed to update file ${file.id}") }
        }

        repository.getAllSessions().forEach { session ->
            repository.getFiles(session.id).forEach { file ->
                if (file.status == FileStatus.OK && !fileOperator.exists(file)) {
                    runCatching { repository.updateFile(file.copy(status = FileStatus.MISSING)) }
                        .onSuccess { missing++ }
                        .onFailure { Timber.e(it, "Reconcile: failed to mark file ${file.id} missing") }
                }
            }
        }

        val orphans = importOrphans()

        repository.getAllSessions().forEach { session ->
            if (session.status != SessionStatus.RUNNING && repository.getFiles(session.id).isEmpty()) {
                runCatching { repository.deleteSession(session.id) }
                    .onSuccess { removedEmpty++ }
                    .onFailure { Timber.e(it, "Reconcile: failed to remove empty session ${session.id}") }
            }
        }

        runCatching { storage.cleanupPendingSegments(repository.getAllFileUris()) }
            .onFailure { Timber.w(it, "Reconcile: pending segment cleanup failed") }

        ReconcileReport(interrupted, recovered, failed, orphans, missing, removedEmpty).also {
            Timber.i("Reconcile done: %s", it)
        }
    }

    private suspend fun importOrphans(): Int {
        val knownNames = repository.getAllFileNames()
        val knownUris = repository.getAllFileUris()
        val existing = runCatching { storage.listExistingSegments() }.getOrDefault(emptyList())
        val missing = existing.filter { it.name !in knownNames && it.uri.toString() !in knownUris }
        if (missing.isEmpty()) return 0

        val sessionId = "recovered-${System.currentTimeMillis()}"
        runCatching {
            repository.createSession(
                RecordingSession(
                    id = sessionId,
                    startTime = System.currentTimeMillis(),
                    endTime = System.currentTimeMillis(),
                    status = SessionStatus.COMPLETED,
                    errorMessage = "Recovered orphan files",
                    segmentCount = missing.size,
                ),
            )
        }.onFailure { return 0 }

        var count = 0
        missing.forEachIndexed { index, segment ->
            val probe = runCatching { mediaProbe.probe(segment.uri.toString(), segment.size) }.getOrNull()
            runCatching {
                repository.addFile(
                    RecordingFile(
                        id = "$sessionId-$index",
                        sessionId = sessionId,
                        uri = segment.uri.toString(),
                        fileName = segment.name,
                        fileSize = probe?.bytes ?: segment.size,
                        durationMs = probe?.durationMs ?: 0L,
                        width = probe?.width ?: 0,
                        height = probe?.height ?: 0,
                        createdAt = System.currentTimeMillis(),
                        segmentIndex = index + 1,
                        status = if (probe?.valid == true) FileStatus.OK else FileStatus.FAILED,
                    ),
                )
                count++
            }
        }
        return count
    }
}