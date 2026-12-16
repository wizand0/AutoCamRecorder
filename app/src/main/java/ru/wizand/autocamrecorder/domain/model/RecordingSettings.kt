package ru.wizand.autocamrecorder.domain.model

enum class VideoQuality(val heightPx: Int) {
    SD_480(480),
    HD_720(720),
    FHD_1080(1080),
    QHD_1440(1440),
    UHD_2160(2160);

    companion object {
        /**
         * Closest supported quality: the highest one not above [requested], or the lowest
         * available one if everything supported is above it. `null` when nothing is supported.
         */
        fun nearestSupported(requested: VideoQuality, supported: Set<VideoQuality>): VideoQuality? {
            if (supported.isEmpty()) return null
            if (requested in supported) return requested
            return supported.filter { it.heightPx <= requested.heightPx }.maxByOrNull { it.heightPx }
                ?: supported.minByOrNull { it.heightPx }
        }
    }
}

enum class CameraLens {
    BACK,
    FRONT,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class RecordingSettings(
    val quality: VideoQuality = VideoQuality.HD_720,
    val lens: CameraLens = CameraLens.BACK,
    val maxDurationMinutes: Int = 60,
    val segmentMinutes: Int = 10,
    val audioEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val minFreeSpaceMb: Int = 500,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val storageTreeUri: String? = null,
) {
    val isUnlimitedDuration: Boolean get() = maxDurationMinutes <= 0
}
