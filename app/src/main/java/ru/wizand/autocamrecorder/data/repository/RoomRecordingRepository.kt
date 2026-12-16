package ru.wizand.autocamrecorder.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.wizand.autocamrecorder.data.database.dao.FileDao
import ru.wizand.autocamrecorder.data.database.dao.SessionDao
import ru.wizand.autocamrecorder.data.database.entity.RecordingFileEntity
import ru.wizand.autocamrecorder.data.database.entity.RecordingSessionEntity
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository

@Singleton
class RoomRecordingRepository @Inject constructor(
    private val sessionDao: SessionDao,
    private val fileDao: FileDao,
) : RecordingRepository {

    override fun observeSessions(): Flow<List<RecordingSession>> =
        sessionDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeSession(sessionId: String): Flow<RecordingSession?> =
        sessionDao.observeById(sessionId).map { it?.toDomain() }

    override fun observeFiles(sessionId: String): Flow<List<RecordingFile>> =
        fileDao.observeBySession(sessionId).map { list -> list.map { it.toDomain() } }

    override suspend fun createSession(session: RecordingSession) =
        sessionDao.insert(session.toEntity())

    override suspend fun updateSession(session: RecordingSession) =
        sessionDao.update(session.toEntity())

    override suspend fun getSession(sessionId: String): RecordingSession? =
        sessionDao.getById(sessionId)?.toDomain()

    override suspend fun getRunningSessions(): List<RecordingSession> =
        sessionDao.getRunning().map { it.toDomain() }

    override suspend fun getAllSessions(): List<RecordingSession> =
        sessionDao.getAll().map { it.toDomain() }

    override suspend fun addFile(file: RecordingFile) = fileDao.insert(file.toEntity())

    override suspend fun updateFile(file: RecordingFile) = fileDao.update(file.toEntity())

    override suspend fun getFiles(sessionId: String): List<RecordingFile> =
        fileDao.getBySession(sessionId).map { it.toDomain() }

    override suspend fun getWritingFiles(): List<RecordingFile> =
        fileDao.getWriting().map { it.toDomain() }

    override suspend fun getAllFileNames(): Set<String> = fileDao.getAllFileNames().toSet()

    override suspend fun getAllFileUris(): Set<String> = fileDao.getAllFileUris().toSet()

    override suspend fun deleteSession(sessionId: String) = sessionDao.deleteById(sessionId)

    override suspend fun deleteFile(fileId: String) {
        val file = fileDao.getById(fileId) ?: return
        fileDao.deleteById(fileId)
        val remaining = fileDao.getBySession(file.sessionId)
        val session = sessionDao.getById(file.sessionId) ?: return
        if (remaining.isEmpty()) {
            if (session.status != SessionStatus.RUNNING.name) {
                sessionDao.deleteById(file.sessionId)
            }
            return
        }
        if (session.status != SessionStatus.RUNNING.name) {
            val ok = remaining.filter { it.status == FileStatus.OK.name }
            sessionDao.update(
                session.copy(
                    segmentCount = ok.size,
                    totalBytes = ok.sumOf { it.fileSize },
                ),
            )
        }
    }

    private fun RecordingSessionEntity.toDomain() = RecordingSession(
        id = id,
        startTime = startTime,
        endTime = endTime,
        status = runCatching { SessionStatus.valueOf(status) }.getOrDefault(SessionStatus.INTERRUPTED),
        quality = runCatching { VideoQuality.valueOf(quality) }.getOrDefault(VideoQuality.HD_720),
        lens = runCatching { CameraLens.valueOf(lens) }.getOrDefault(CameraLens.BACK),
        segmentMinutes = segmentMinutes,
        maxDurationMinutes = maxDurationMinutes,
        audioEnabled = audioEnabled,
        errorMessage = errorMessage,
        scheduleId = scheduleId,
        totalBytes = totalBytes,
        segmentCount = segmentCount,
    )

    private fun RecordingSession.toEntity() = RecordingSessionEntity(
        id = id,
        startTime = startTime,
        endTime = endTime,
        status = status.name,
        quality = quality.name,
        lens = lens.name,
        segmentMinutes = segmentMinutes,
        maxDurationMinutes = maxDurationMinutes,
        audioEnabled = audioEnabled,
        errorMessage = errorMessage,
        scheduleId = scheduleId,
        totalBytes = totalBytes,
        segmentCount = segmentCount,
    )

    private fun RecordingFileEntity.toDomain() = RecordingFile(
        id = id,
        sessionId = sessionId,
        uri = uri,
        fileName = fileName,
        fileSize = fileSize,
        durationMs = durationMs,
        width = width,
        height = height,
        createdAt = createdAt,
        segmentIndex = segmentIndex,
        status = runCatching { FileStatus.valueOf(status) }.getOrDefault(FileStatus.FAILED),
    )

    private fun RecordingFile.toEntity() = RecordingFileEntity(
        id = id,
        sessionId = sessionId,
        uri = uri,
        fileName = fileName,
        fileSize = fileSize,
        durationMs = durationMs,
        width = width,
        height = height,
        createdAt = createdAt,
        segmentIndex = segmentIndex,
        status = status.name,
    )
}
