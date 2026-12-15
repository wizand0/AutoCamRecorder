package ru.wizand.autocamrecorder.domain.model

enum class ScheduleType { ONCE, DAILY, WEEKDAYS }

data class RecordingSchedule(
    val id: String,
    val name: String = "",
    val type: ScheduleType = ScheduleType.ONCE,
    val startAt: Long? = null,
    val startMinuteOfDay: Int = 0,
    val durationMinutes: Int = 60,
    val daysMask: Int = 0,
    val enabled: Boolean = true,
    val quality: VideoQuality = VideoQuality.HD_720,
    val lens: CameraLens = CameraLens.BACK,
    val segmentMinutes: Int = 10,
    val audioEnabled: Boolean = true,
    val lastRunAt: Long? = null,
    val nextRunAt: Long? = null,
) {
    val isUnlimitedDuration: Boolean get() = durationMinutes <= 0
}

object DaysOfWeek {
    const val MONDAY = 1 shl 0
    const val TUESDAY = 1 shl 1
    const val WEDNESDAY = 1 shl 2
    const val THURSDAY = 1 shl 3
    const val FRIDAY = 1 shl 4
    const val SATURDAY = 1 shl 5
    const val SUNDAY = 1 shl 6
    const val ALL = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY or SATURDAY or SUNDAY

    fun bitFor(dayOfWeekValue: Int): Int = 1 shl (dayOfWeekValue - 1)
    fun contains(mask: Int, dayOfWeekValue: Int): Boolean = mask and bitFor(dayOfWeekValue) != 0
}
