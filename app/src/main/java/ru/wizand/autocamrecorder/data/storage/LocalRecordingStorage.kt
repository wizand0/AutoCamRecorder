package ru.wizand.autocamrecorder.data.storage

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SegmentFile
import ru.wizand.autocamrecorder.util.FileNaming

@Singleton
class LocalRecordingStorage @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : RecordingStorage {

    private val directory: File
        get() = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "AutoCam")

    override fun ensureReady(): Result<Unit> = runCatching {
        val dir = directory
        check(dir.mkdirs() || dir.isDirectory) { "Cannot create recording directory" }
        check(dir.canWrite()) { "Recording directory is not writable" }
    }

    override fun newSegmentFile(sessionTimestamp: String, segmentIndex: Int): Result<SegmentFile> = runCatching {
        val name = FileNaming.segmentName(sessionTimestamp, segmentIndex)
        val file = File(directory, name)
        SegmentFile(file = file, uri = Uri.fromFile(file), name = name)
    }

    override fun freeSpaceBytes(): Long {
        val dir = directory
        val path = if (dir.exists()) dir.path else (context.getExternalFilesDir(null)?.path ?: context.filesDir.path)
        return runCatching { StatFs(path).availableBytes }.getOrDefault(0L)
    }
}
