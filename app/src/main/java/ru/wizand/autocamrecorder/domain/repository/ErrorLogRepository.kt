package ru.wizand.autocamrecorder.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.wizand.autocamrecorder.domain.model.ErrorEntry

interface ErrorLogRepository {
    fun observeRecent(limit: Int = 200): Flow<List<ErrorEntry>>
    suspend fun log(source: String, code: String, message: String, severity: String = "ERROR", sessionId: String? = null)
}
