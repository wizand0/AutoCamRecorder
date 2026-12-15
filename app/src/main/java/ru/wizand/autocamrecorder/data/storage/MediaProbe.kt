package ru.wizand.autocamrecorder.data.storage

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class ProbeResult(
    val valid: Boolean,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bytes: Long,
    val reason: String?,
)

@Singleton
class MediaProbe @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    fun probe(uriString: String, knownSize: Long = 0L): ProbeResult {
        val uri = Uri.parse(uriString)
        val size = if (knownSize > 0) knownSize else sizeOf(uri)
        if (size in 1 until MIN_FILE_BYTES) {
            return ProbeResult(false, 0, 0, 0, size, "File is empty or too small")
        }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val reason = evaluate(duration, width, height)
            ProbeResult(reason == null, duration, width, height, size, reason)
        } catch (e: Exception) {
            ProbeResult(false, 0, 0, 0, size, "Cannot read file: ${e.message}")
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun sizeOf(uri: Uri): Long {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).length() } ?: 0L
        }
        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        }.getOrDefault(0L)
    }

    companion object {
        private const val MIN_FILE_BYTES = 1_024L

        internal fun evaluate(durationMs: Long, width: Int, height: Int): String? = when {
            durationMs <= 0 -> "No video duration"
            width <= 0 || height <= 0 -> "No video track"
            else -> null
        }
    }
}
