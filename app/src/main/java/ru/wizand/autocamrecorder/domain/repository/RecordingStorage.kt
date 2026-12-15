package ru.wizand.autocamrecorder.domain.repository

import android.net.Uri
import java.io.File

interface RecordingStorage {
    fun ensureReady(): Result<Unit>
    fun newSegmentFile(sessionTimestamp: String, segmentIndex: Int): Result<SegmentFile>
    fun freeSpaceBytes(): Long
}

data class SegmentFile(
    val file: File,
    val uri: Uri,
    val name: String,
)
