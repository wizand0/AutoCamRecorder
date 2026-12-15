package ru.wizand.autocamrecorder.data.storage

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import ru.wizand.autocamrecorder.domain.repository.ExistingSegment
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SegmentTarget
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository
import ru.wizand.autocamrecorder.util.FileNaming
import timber.log.Timber

@Singleton
class DefaultRecordingStorage @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
) : RecordingStorage {

    private val localDirectory: File
        get() = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "AutoCam")

    private suspend fun selectedTreeUri(): Uri? =
        settingsRepository.settings.first().storageTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }

    override suspend fun ensureReady(): Result<Unit> = runCatching {
        val treeUri = selectedTreeUri()
        if (treeUri != null) {
            check(hasTreeAccess(treeUri)) { "No access to selected folder" }
        } else {
            val dir = localDirectory
            check(dir.mkdirs() || dir.isDirectory) { "Cannot create recording directory" }
            check(dir.canWrite()) { "Recording directory is not writable" }
        }
    }

    override suspend fun newSegment(sessionTimestamp: String, segmentIndex: Int): Result<SegmentTarget> {
        val name = FileNaming.segmentName(sessionTimestamp, segmentIndex)
        val treeUri = selectedTreeUri()
        if (treeUri != null) {
            val saf = runCatching { createSafSegment(treeUri, name) }
            if (saf.isSuccess) return saf
            Timber.w(saf.exceptionOrNull(), "SAF segment creation failed, falling back to local")
        }
        return runCatching {
            val dir = localDirectory
            dir.mkdirs()
            val file = File(dir, name)
            SegmentTarget(Uri.fromFile(file), name, SegmentTarget.Output.Local(file))
        }
    }

    private fun createSafSegment(treeUri: Uri, name: String): SegmentTarget {
        val resolver = context.contentResolver
        val docUri = DocumentsContract.createDocument(resolver, treeUri, "video/mp4", name)
            ?: error("createDocument returned null")
        val pfd = resolver.openFileDescriptor(docUri, "rw") ?: error("Cannot open file descriptor")
        return SegmentTarget(docUri, name, SegmentTarget.Output.Descriptor(pfd))
    }

    override fun freeSpaceBytes(): Long {
        val dir = localDirectory
        val path = if (dir.exists()) dir.path else (context.getExternalFilesDir(null)?.path ?: context.filesDir.path)
        return runCatching { StatFs(path).availableBytes }.getOrDefault(0L)
    }

    override suspend fun hasAccess(): Boolean {
        val treeUri = selectedTreeUri() ?: return localDirectory.canWrite()
        return hasTreeAccess(treeUri)
    }

    private fun hasTreeAccess(treeUri: Uri): Boolean {
        val persisted = context.contentResolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isWritePermission
        }
        if (!persisted) return false
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                null,
                null,
                null,
            )?.use { it.moveToFirst() } ?: false
        }.getOrDefault(false)
    }

    override suspend fun selectedFolderDisplay(): String? {
        val treeUri = selectedTreeUri() ?: return null
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: treeUri.lastPathSegment
    }

    override suspend fun listExistingSegments(): List<ExistingSegment> {
        val treeUri = selectedTreeUri()
        return if (treeUri != null) listSafSegments(treeUri) else listLocalSegments()
    }

    private fun listLocalSegments(): List<ExistingSegment> {
        val dir = localDirectory
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.startsWith("AutoCam_") && f.name.endsWith(".mp4") }
            ?.map { ExistingSegment(Uri.fromFile(it), it.name, it.length()) }
            ?: emptyList()
    }

    private fun listSafSegments(treeUri: Uri): List<ExistingSegment> = runCatching {
        val resolver = context.contentResolver
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_SIZE,
        )
        val result = mutableListOf<ExistingSegment>()
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)
                if (name.startsWith("AutoCam_") && name.endsWith(".mp4")) {
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idIdx))
                    result.add(ExistingSegment(childUri, name, cursor.getLong(sizeIdx)))
                }
            }
        }
        result
    }.getOrDefault(emptyList())
}
