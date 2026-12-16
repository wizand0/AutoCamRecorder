package ru.wizand.autocamrecorder.data.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile

@Singleton
class RecordingFileOperator @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val authority = "${context.packageName}.fileprovider"

    fun shareIntent(file: RecordingFile): Intent {
        val uri = shareableUri(file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun openIntent(file: RecordingFile): Intent {
        val uri = shareableUri(file)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun shareableUri(file: RecordingFile): Uri {
        val uri = Uri.parse(file.uri)
        return if (uri.scheme == "file") {
            FileProvider.getUriForFile(context, authority, File(uri.path!!))
        } else {
            uri
        }
    }

    fun rename(file: RecordingFile, newName: String): Result<RecordingFile> = runCatching {
        val safeName = if (newName.endsWith(".mp4")) newName else "$newName.mp4"
        val uri = Uri.parse(file.uri)
        val newUri = when {
            uri.scheme == "file" -> {
                val old = File(uri.path!!)
                val target = File(old.parentFile, safeName)
                check(old.renameTo(target)) { "Rename failed" }
                Uri.fromFile(target)
            }
            uri.isMediaStore() -> {
                val values = ContentValues().apply { put(MediaStore.Video.Media.DISPLAY_NAME, safeName) }
                check(context.contentResolver.update(uri, values, null, null) > 0) { "Rename failed" }
                uri
            }
            else -> DocumentsContract.renameDocument(context.contentResolver, uri, safeName)
                ?: error("Rename failed")
        }
        file.copy(fileName = safeName, uri = newUri.toString())
    }

    fun delete(file: RecordingFile): Result<Unit> = runCatching {
        check(file.status != FileStatus.WRITING) { "Cannot delete a file that is being recorded" }
        val uri = Uri.parse(file.uri)
        when {
            uri.scheme == "file" -> {
                val f = File(uri.path!!)
                if (f.exists()) check(f.delete()) { "Delete failed" }
            }
            uri.isMediaStore() -> {
                check(context.contentResolver.delete(uri, null, null) > 0) { "Delete failed" }
            }
            else -> check(DocumentsContract.deleteDocument(context.contentResolver, uri)) { "Delete failed" }
        }
    }

    fun exists(file: RecordingFile): Boolean = runCatching {
        val uri = Uri.parse(file.uri)
        if (uri.scheme == "file") {
            File(uri.path!!).exists()
        } else {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID),
                null,
                null,
                null,
            )?.use { it.moveToFirst() } ?: false
        }
    }.getOrDefault(false)

    private fun Uri.isMediaStore(): Boolean = authority == "media"
}