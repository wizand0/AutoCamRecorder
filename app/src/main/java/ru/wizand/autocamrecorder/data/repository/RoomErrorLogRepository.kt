package ru.wizand.autocamrecorder.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.wizand.autocamrecorder.data.database.dao.ErrorLogDao
import ru.wizand.autocamrecorder.data.database.entity.ErrorLogEntity
import ru.wizand.autocamrecorder.domain.model.ErrorEntry
import ru.wizand.autocamrecorder.domain.repository.ErrorLogRepository

@Singleton
class RoomErrorLogRepository @Inject constructor(
    private val dao: ErrorLogDao,
) : ErrorLogRepository {

    override fun observeRecent(limit: Int): Flow<List<ErrorEntry>> =
        dao.observeRecent(limit).map { list ->
            list.map { ErrorEntry(it.id, it.timestamp, it.severity, it.source, it.code, it.message, it.sessionId) }
        }

    override suspend fun log(source: String, code: String, message: String, severity: String, sessionId: String?) {
        dao.insert(
            ErrorLogEntity(
                timestamp = System.currentTimeMillis(),
                severity = severity,
                source = source,
                code = code,
                message = message,
                sessionId = sessionId,
            ),
        )
    }
}
