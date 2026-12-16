package ru.wizand.autocamrecorder.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.VideoQuality

@Composable
fun qualityLabel(quality: VideoQuality): String = stringResource(
    when (quality) {
        VideoQuality.SD_480 -> R.string.quality_480
        VideoQuality.HD_720 -> R.string.quality_720
        VideoQuality.FHD_1080 -> R.string.quality_1080
        VideoQuality.QHD_1440 -> R.string.quality_1440
        VideoQuality.UHD_2160 -> R.string.quality_2160
    },
)

@Composable
fun qualityHint(quality: VideoQuality): String = stringResource(
    when (quality) {
        VideoQuality.SD_480 -> R.string.quality_hint_480
        VideoQuality.HD_720 -> R.string.quality_hint_720
        VideoQuality.FHD_1080 -> R.string.quality_hint_1080
        VideoQuality.QHD_1440 -> R.string.quality_hint_1440
        VideoQuality.UHD_2160 -> R.string.quality_hint_2160
    },
)

@Composable
fun cameraLabel(lens: CameraLens): String = stringResource(
    when (lens) {
        CameraLens.BACK -> R.string.camera_back
        CameraLens.FRONT -> R.string.camera_front
    },
)

/**
 * Quality options for a picker. Only qualities supported by the camera are offered; the
 * currently selected value is always included so a saved choice never silently disappears.
 * While capabilities are unknown (null) only the selected value is shown. When the actual
 * frame size is known it is appended to the hint (e.g. "2K • 2560×1440").
 */
@Composable
fun qualityOptions(
    supported: Set<VideoQuality>?,
    selected: VideoQuality,
    resolutions: Map<VideoQuality, Pair<Int, Int>>? = null,
): List<Option<VideoQuality>> {
    val list = VideoQuality.entries.filter { supported?.contains(it) == true || it == selected }
    return list.map { q ->
        val hint = qualityHint(q)
        val size = resolutions?.get(q)
        Option(
            value = q,
            label = qualityLabel(q),
            supporting = if (size != null) "$hint • ${size.first}×${size.second}" else hint,
        )
    }
}