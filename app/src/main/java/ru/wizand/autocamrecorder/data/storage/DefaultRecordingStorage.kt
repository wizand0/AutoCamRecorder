package ru.wizand.autocamrecorder.data.storage

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import ru.wizand.autocamrecorder.domain.repository.ExistingSegment
import ru.wizand.autocamrecorder.domain.repository.FreeSpace
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SegmentResult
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

    private val publicDirectory: File
        get() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), PUBLIC_DIR_NAME)

    private suspend fun selectedTreeUri(): Uri? =
        settingsRepository.settings.first().storageTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }

    override suspend fun ensureReady(): Result<Unit> = runCatching {
        val treeUri = selectedTreeUri()
        if (treeUri != null) {
            check(hasTreeAccess(treeUri)) { "No access to selected folder" }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            check(Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
                "External storage is not mounted"
            }
        } else {
            check(hasLegacyStoragePermission()) { "Storage permission is not granted" }
            val dir = publicDirectory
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
            Timber.w(saf.exceptionOrNull(), "SAF segment creation failed, falling back to default storage")
        }
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                SegmentTarget(Uri.EMPTY, name, SegmentTarget.Output.MediaStore(name, RELATIVE_PATH))
            } else {
                val dir = localDirectory
                dir.mkdirs()
                val file = File(dir, name)
                SegmentTarget(Uri.fromFile(file), name, SegmentTarget.Output.Local(file))
            }
        }
    }

    private fun createSafSegment(treeUri: Uri, name: String): SegmentTarget {
        val resolver = context.contentResolver
        val hiddenName = ".$name"
        val docUri = DocumentsContract.createDocument(resolver, treeUri, "video/mp4", hiddenName)
            ?: error("createDocument returned null")
        val pfd = resolver.openFileDescriptor(docUri, "rw") ?: error("Cannot open file descriptor")
        return SegmentTarget(docUri, name, SegmentTarget.Output.Descriptor(pfd))
    }

    override suspend fun finalizeSegment(target: SegmentTarget, result: SegmentResult): Result<SegmentResult> =
        runCatching {
            if (!result.success) {
                discardSegment(target)
                return@runCatching result
            }
            when (val output = target.output) {
                is SegmentTarget.Output.MediaStore -> result
                is SegmentTarget.Output.Descriptor -> {
                    val newUri = DocumentsContract.renameDocument(context.contentResolver, target.uri, target.name)
                        ?: error("Rename failed")
                    scanSafDocument(newUri)
                    result.copy(uri = newUri.toString(), fileName = target.name)
                }
                is SegmentTarget.Output.Local -> {
                    val dir = publicDirectory
                    dir.mkdirs()
                    val published = uniqueFile(dir, target.name)
                    moveFile(output.file, published)
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(published.absolutePath),
                        arrayOf("video/mp4"),
                        null,
                    )
                    result.copy(uri = Uri.fromFile(published).toString(), fileName = published.name)
                }
            }
        }

    override suspend fun discardSegment(target: SegmentTarget) {
        runCatching {
            when (val output = target.output) {
                is SegmentTarget.Output.MediaStore -> Unit
                is SegmentTarget.Output.Descriptor ->
                    DocumentsContract.deleteDocument(context.contentResolver, target.uri)
                is SegmentTarget.Output.Local -> output.file.delete()
            }
        }.onFailure { Timber.w(it, "Failed to discard segment %s", target.name) }
    }

    override suspend fun cleanupPendingSegments(knownUris: Set<String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { cleanupMediaStorePending() }
                .onFailure { Timber.w(it, "MediaStore pending cleanup failed") }
        }
        val treeUri = selectedTreeUri()
        if (treeUri != null) {
            runCatching { cleanupSafPending(treeUri, knownUris) }
                .onFailure { Timber.w(it, "SAF pending cleanup failed") }
        }
        runCatching {
            localDirectory.listFiles { f -> f.isFile && f.name.startsWith("AutoCam_") && f.name.endsWith(".mp4") }
                ?.forEach { f ->
                    if (Uri.fromFile(f).toString() !in knownUris && f.length() < MIN_VALID_FILE_BYTES) {
                        f.delete()
                    }
                }
        }.onFailure { Timber.w(it, "Legacy temp cleanup failed") }
    }

    private fun cleanupMediaStorePending() {
        val resolver = context.contentResolver
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val selection = "${MediaStore.Video.Media.OWNER_PACKAGE_NAME} = ? AND ${MediaStore.Video.Media.IS_PENDING} = 1"
        resolver.query(
            collection,
            arrayOf(MediaStore.Video.Media._ID),
            selection,
            arrayOf(context.packageName),
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(idIdx))
                runCatching { resolver.delete(uri, null, null) }
                    .onFailure { Timber.w(it, "Cannot delete pending MediaStore item %s", uri) }
            }
        }
    }

    private fun cleanupSafPending(treeUri: Uri, knownUris: Set<String>) {
        val resolver = context.contentResolver
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        resolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)
                if (name.startsWith(".AutoCam_")) {
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(idIdx))
                    if (childUri.toString() !in knownUris) {
                        runCatching { DocumentsContract.deleteDocument(resolver, childUri) }
                    }
                }
            }
        }
    }

    override suspend fun freeSpace(): FreeSpace {
        val treeUri = selectedTreeUri()
        if (treeUri != null) {
            val volumePath = resolveSafVolumePath(treeUri)
            if (volumePath != null) {
                return FreeSpace(statFsAvailable(volumePath), approximate = false)
            }
            return FreeSpace(statFsAvailable(defaultVolumePath()), approximate = true)
        }
        return FreeSpace(statFsAvailable(defaultVolumePath()), approximate = false)
    }

    private fun resolveSafVolumePath(treeUri: Uri): String? {
        if (treeUri.authority != EXTERNAL_STORAGE_AUTHORITY) return null
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        return resolveVolumePath(
            docId = docId,
            externalDirPaths = context.getExternalFilesDirs(null).filterNotNull().map { it.path },
            primaryPath = Environment.getExternalStorageDirectory().path,
        )
    }

    private fun defaultVolumePath(): String {
        val dir = localDirectory
        return if (dir.exists()) dir.path else (context.getExternalFilesDir(null)?.path ?: context.filesDir.path)
    }

    private fun statFsAvailable(path: String): Long =
        runCatching { StatFs(path).availableBytes }.getOrDefault(-1L)

    override suspend fun hasAccess(): Boolean {
        val treeUri = selectedTreeUri()
        if (treeUri != null) return hasTreeAccess(treeUri)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED
        }
        return hasLegacyStoragePermission() && publicDirectory.canWrite()
    }

    private fun hasLegacyStoragePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED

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
        if (treeUri != null) return listSafSegments(treeUri)
        val result = mutableListOf<ExistingSegment>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            result += listMediaStoreSegments()
        } else {
            result += listFileSegments(publicDirectory)
        }
        result += listFileSegments(localDirectory)
        return result.distinctBy { it.uri }
    }

    private fun listFileSegments(dir: File): List<ExistingSegment> {
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.startsWith("AutoCam_") && f.name.endsWith(".mp4") }
            ?.map { ExistingSegment(Uri.fromFile(it), it.name, it.length()) }
            ?: emptyList()
    }

    private fun listMediaStoreSegments(): List<ExistingSegment> = runCatching {
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val result = mutableListOf<ExistingSegment>()
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.SIZE),
            "${MediaStore.Video.Media.RELATIVE_PATH} = ?",
            arrayOf(RELATIVE_PATH),
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameIdx)
                if (name.startsWith("AutoCam_") && name.endsWith(".mp4")) {
                    val uri = ContentUris.withAppendedId(collection, cursor.getLong(idIdx))
                    result.add(ExistingSegment(uri, name, cursor.getLong(sizeIdx)))
                }
            }
        }
        result
    }.getOrDefault(emptyList())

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

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.removeSuffix(".mp4")
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index).mp4")
            index++
        }
        return candidate
    }

    private fun moveFile(source: File, target: File) {
        if (source.renameTo(target)) return
        source.copyTo(target)
        check(source.delete()) { "Cannot remove temp file after copy" }
    }

    private fun scanSafDocument(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return
        val path = runCatching {
            val docId = DocumentsContract.getDocumentId(uri)
            if (uri.authority == "com.android.externalstorage.documents" && docId.startsWith("primary:")) {
                File(Environment.getExternalStorageDirectory(), docId.removePrefix("primary:")).absolutePath
            } else {
                null
            }
        }.getOrNull() ?: return
        MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("video/mp4"), null)
    }

    companion object {
        const val PUBLIC_DIR_NAME = "AutoCamRecorder"
        val RELATIVE_PATH = "${Environment.DIRECTORY_MOVIES}/$PUBLIC_DIR_NAME/"
        private const val MIN_VALID_FILE_BYTES = 1_024L
        private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

        /**
         * Maps an external-storage document id ("primary:…" or "<volumeId>:…") to a path on
         * the same volume, so StatFs measures the right filesystem. Null when unresolvable.
         */
        internal fun resolveVolumePath(docId: String, externalDirPaths: List<String>, primaryPath: String): String? {
            val volumeId = docId.substringBefore(':', missingDelimiterValue = "")
            if (volumeId.isEmpty()) return null
            if (volumeId.equals("primary", ignoreCase = true)) return primaryPath
            return externalDirPaths.firstOrNull { path ->
                path.split('/', '\\').any { it.equals(volumeId, ignoreCase = true) }
            }
        }
    }
}