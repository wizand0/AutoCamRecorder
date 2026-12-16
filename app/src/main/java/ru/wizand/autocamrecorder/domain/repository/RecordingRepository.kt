package ru.wizand.autocamrecorder.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession

interface RecordingRepository {
    fun observeSessions(): Flow<List<RecordingSession>>
    fun observeSession(sessionId: String): Flow<RecordingSession?>
    fun observeFiles(sessionId: String): Flow<List<RecordingFile>>

    suspend fun createSession(session: RecordingSession)
    suspend fun updateSession(session: RecordingSession)
    suspend fun getSession(sessionId: String): RecordingSession?
    suspend fun getRunningSessions(): List<RecordingSession>
    suspend fun getAllSessions(): List<RecordingSession>

    suspend fun addFile(file: RecordingFile)
    suspend fun updateFile(file: RecordingFile)
    suspend fun getFiles(sessionId: String): List<RecordingFile>
    suspend fun getWritingFiles(): List<RecordingFile>
    suspend fun getAllFileNames(): Set<String>
    suspend fun getAllFileUris(): Set<String>

    suspend fun deleteSession(sessionId: String)
    suspend fun deleteFile(fileId: String)
}
