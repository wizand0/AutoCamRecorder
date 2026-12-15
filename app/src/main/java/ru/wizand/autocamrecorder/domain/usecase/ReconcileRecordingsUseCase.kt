package ru.wizand.autocamrecorder.domain.usecase

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.wizand.autocamrecorder.data.storage.MediaProbe
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import timber.log.Timber

data class ReconcileReport(
    val interruptedSessions: Int,
    val recoveredFiles: Int,
    val failedFiles: Int,
    val orphanFiles: Int,
)

@Singleton
class ReconcileRecordingsUseCase @Inject constructor(
    private val repository: RecordingRepository,
    private val storage: RecordingStorage,
    private val mediaProbe: MediaProbe,
) {
    suspend operator fun invoke(): ReconcileReport = withContext(Dispatchers.IO) {
        var interrupted = 0
        var recovered = 0
        var failed = 0
        var orphans = 0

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

        orphans = importOrphans()

        ReconcileReport(interrupted, recovered, failed, orphans).also {
            Timber.i("Reconcile done: %s", it)
        }
    }

    private suspend fun importOrphans(): Int {
        val known = repository.getAllFileNames()
        val existing = runCatching { storage.listExistingSegments() }.getOrDefault(emptyList())
        val missing = existing.filter { it.name !in known }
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
