package ru.wizand.autocamrecorder.domain.usecase

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.wizand.autocamrecorder.domain.model.DaysOfWeek
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule
import ru.wizand.autocamrecorder.domain.model.ScheduleType

class ScheduleCalculatorTest {

    private val calculator = ScheduleCalculator()
    private val zone = ZoneId.of("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    @Test
    fun `once in future returns startAt`() {
        val now = millis(2026, 12, 15, 9, 0)
        val start = millis(2026, 12, 15, 10, 0)
        val schedule = RecordingSchedule(id = "1", name = "s", type = ScheduleType.ONCE, startAt = start)
        assertEquals(start, calculator.nextRunAt(schedule, now, zone))
    }

    @Test
    fun `once in past returns null`() {
        val now = millis(2026, 12, 15, 11, 0)
        val start = millis(2026, 12, 15, 10, 0)
        val schedule = RecordingSchedule(id = "1", name = "s", type = ScheduleType.ONCE, startAt = start)
        assertNull(calculator.nextRunAt(schedule, now, zone))
    }

    @Test
    fun `daily later today returns today`() {
        val now = millis(2026, 12, 15, 9, 0)
        val schedule = RecordingSchedule(id = "1", name = "s", type = ScheduleType.DAILY, startMinuteOfDay = 10 * 60)
        assertEquals(millis(2026, 12, 15, 10, 0), calculator.nextRunAt(schedule, now, zone))
    }

    @Test
    fun `daily earlier today rolls to tomorrow`() {
        val now = millis(2026, 12, 15, 11, 0)
        val schedule = RecordingSchedule(id = "1", name = "s", type = ScheduleType.DAILY, startMinuteOfDay = 10 * 60)
        assertEquals(millis(2026, 12, 16, 10, 0), calculator.nextRunAt(schedule, now, zone))
    }

    @Test
    fun `weekdays picks next selected day`() {
        // 2026-12-15 is Tuesday
        val now = millis(2026, 12, 15, 11, 0)
        val schedule = RecordingSchedule(
            id = "1", name = "s", type = ScheduleType.WEEKDAYS,
            startMinuteOfDay = 10 * 60, daysMask = DaysOfWeek.FRIDAY,
        )
        assertEquals(millis(2026, 12, 18, 10, 0), calculator.nextRunAt(schedule, now, zone))
    }

    @Test
    fun `weekdays empty mask returns null`() {
        val now = millis(2026, 12, 15, 9, 0)
        val schedule = RecordingSchedule(id = "1", name = "s", type = ScheduleType.WEEKDAYS, daysMask = 0)
        assertNull(calculator.nextRunAt(schedule, now, zone))
    }

    @Test
    fun `disabled schedule returns null`() {
        val now = millis(2026, 12, 15, 9, 0)
        val schedule = RecordingSchedule(id = "1", name = "s", type = ScheduleType.DAILY, enabled = false)
        assertNull(calculator.nextRunAt(schedule, now, zone))
    }

    @Test
    fun `daily result is after now`() {
        val now = millis(2026, 12, 15, 10, 0)
        val schedule = RecordingSchedule(id = "1", name = "s", type = ScheduleType.DAILY, startMinuteOfDay = 10 * 60)
        val next = calculator.nextRunAt(schedule, now, zone)!!
        assertTrue(next > now)
    }
}
