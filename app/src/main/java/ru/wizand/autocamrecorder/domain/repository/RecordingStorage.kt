package ru.wizand.autocamrecorder.domain.repository

import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

interface RecordingStorage {
    suspend fun ensureReady(): Result<Unit>
    suspend fun newSegment(sessionTimestamp: String, segmentIndex: Int): Result<SegmentTarget>
    fun freeSpaceBytes(): Long
    suspend fun hasAccess(): Boolean
    suspend fun selectedFolderDisplay(): String?
    suspend fun listExistingSegments(): List<ExistingSegment>
}

data class SegmentTarget(
    val uri: Uri,
    val name: String,
    val output: Output,
) {
    sealed interface Output {
        data class Local(val file: File) : Output
        data class Descriptor(val pfd: ParcelFileDescriptor) : Output
    }
}

data class ExistingSegment(
    val uri: Uri,
    val name: String,
    val size: Long,
)
