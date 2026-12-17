package ru.wizand.autocamrecorder.domain.repository

import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

interface RecordingStorage {
    suspend fun ensureReady(): Result<Unit>
    suspend fun newSegment(sessionTimestamp: String, segmentIndex: Int): Result<SegmentTarget>

    /**
     * Publishes a finished segment so it becomes visible to the gallery and media players:
     * renames the hidden SAF document, moves the legacy temp file into public storage and
     * scans it. MediaStore segments are published by CameraX itself. Returns the result with
     * the final uri/name, or a failure if publishing failed.
     */
    suspend fun finalizeSegment(target: SegmentTarget, result: SegmentResult): Result<SegmentResult>

    /** Best-effort removal of an unfinished/failed segment artifact (temp file, pending document). */
    suspend fun discardSegment(target: SegmentTarget)

    /** Removes leftover pending artifacts (IS_PENDING rows, hidden SAF docs, legacy temp files). */
    suspend fun cleanupPendingSegments(knownUris: Set<String>)

    /** Free space of the volume actually used for recording; [FreeSpace.bytes] < 0 means unknown. */
    suspend fun freeSpace(): FreeSpace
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
        data class MediaStore(val displayName: String, val relativePath: String) : Output
    }
}

data class ExistingSegment(
    val uri: Uri,
    val name: String,
    val size: Long,
)

/** [bytes] < 0 — measurement unavailable; [approximate] — the volume could not be resolved exactly. */
data class FreeSpace(
    val bytes: Long,
    val approximate: Boolean,
)