package ru.wizand.autocamrecorder.service.schedule

import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.wizand.autocamrecorder.domain.model.RecordingSchedule
import ru.wizand.autocamrecorder.domain.repository.ScheduleRepository
import ru.wizand.autocamrecorder.domain.usecase.ScheduleCalculator
import timber.log.Timber

@Singleton
class ScheduleManager @Inject constructor(
    private val repository: ScheduleRepository,
    private val calculator: ScheduleCalculator,
    private val alarmScheduler: AlarmScheduler,
) {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun observeAll(): Flow<List<RecordingSchedule>> = repository.observeAll()

    suspend fun getById(id: String): RecordingSchedule? = repository.getById(id)

    fun observeNextEvent(): Flow<RecordingSchedule?> = repository.observeAll().map { list ->
        list.filter { it.enabled && it.nextRunAt != null }.minByOrNull { it.nextRunAt!! }
    }

    suspend fun create(schedule: RecordingSchedule): String {
        val id = if (schedule.id.isBlank()) UUID.randomUUID().toString() else schedule.id
        val next = calculator.nextRunAt(schedule.copy(id = id), System.currentTimeMillis(), zone)
        val saved = schedule.copy(id = id, nextRunAt = next)
        repository.upsert(saved)
        applyAlarm(saved)
        return id
    }

    suspend fun update(schedule: RecordingSchedule) {
        alarmScheduler.cancel(schedule.id)
        val next = calculator.nextRunAt(schedule, System.currentTimeMillis(), zone)
        val saved = schedule.copy(nextRunAt = next)
        repository.upsert(saved)
        applyAlarm(saved)
    }

    suspend fun delete(id: String) {
        alarmScheduler.cancel(id)
        repository.delete(id)
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        val existing = repository.getById(id) ?: return
        update(existing.copy(enabled = enabled))
    }

    suspend fun rescheduleAll() {
        repository.getEnabled().forEach { schedule ->
            val next = calculator.nextRunAt(schedule, System.currentTimeMillis(), zone)
            val saved = schedule.copy(nextRunAt = next)
            repository.upsert(saved)
            applyAlarm(saved)
        }
    }

    suspend fun onTriggered(id: String): RecordingSchedule? {
        val schedule = repository.getById(id) ?: return null
        val now = System.currentTimeMillis()
        val next = calculator.nextRunAt(schedule, now, zone)
        val saved = schedule.copy(lastRunAt = now, nextRunAt = next)
        repository.upsert(saved)
        applyAlarm(saved)
        Timber.i("Schedule %s triggered, next=%s", id, next)
        return schedule
    }

    private fun applyAlarm(schedule: RecordingSchedule) {
        val next = schedule.nextRunAt
        if (schedule.enabled && next != null) {
            alarmScheduler.schedule(schedule.id, next)
        } else {
            alarmScheduler.cancel(schedule.id)
        }
    }
}
