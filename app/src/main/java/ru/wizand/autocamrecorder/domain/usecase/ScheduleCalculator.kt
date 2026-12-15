package ru.wizand.autocamrecorder.domain.usecase

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import ru.wizand.autocamrecorder.domain.model.DaysOfWeek
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule
import ru.wizand.autocamrecorder.domain.model.ScheduleType

@Singleton
class ScheduleCalculator @Inject constructor() {

    fun nextRunAt(schedule: RecordingSchedule, nowMillis: Long, zone: ZoneId): Long? {
        if (!schedule.enabled) return null
        return when (schedule.type) {
            ScheduleType.ONCE -> schedule.startAt?.takeIf { it > nowMillis }
            ScheduleType.DAILY -> nextDaily(schedule.startMinuteOfDay, nowMillis, zone)
            ScheduleType.WEEKDAYS -> nextWeekdays(schedule.startMinuteOfDay, schedule.daysMask, nowMillis, zone)
        }
    }

    private fun nextDaily(minuteOfDay: Int, nowMillis: Long, zone: ZoneId): Long {
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        var candidate = now.toLocalDate().atTime(LocalTime.ofSecondOfDay(minuteOfDay * 60L)).atZone(zone)
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(1)
        }
        return candidate.toInstant().toEpochMilli()
    }

    private fun nextWeekdays(minuteOfDay: Int, mask: Int, nowMillis: Long, zone: ZoneId): Long? {
        if (mask == 0) return null
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (!DaysOfWeek.contains(mask, date.dayOfWeek.value)) continue
            val candidate = date.atTime(LocalTime.ofSecondOfDay(minuteOfDay * 60L)).atZone(zone)
            if (candidate.isAfter(now)) return candidate.toInstant().toEpochMilli()
        }
        return null
    }
}
