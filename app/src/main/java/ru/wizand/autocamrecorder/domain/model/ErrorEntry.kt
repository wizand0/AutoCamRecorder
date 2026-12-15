package ru.wizand.autocamrecorder.domain.model

data class ErrorEntry(
    val id: Long,
    val timestamp: Long,
    val severity: String,
    val source: String,
    val code: String,
    val message: String,
    val sessionId: String?,
)
