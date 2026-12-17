package ru.wizand.autocamrecorder.domain.usecase

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import ru.wizand.autocamrecorder.domain.repository.FreeSpace

@Singleton
class SpaceWatcher @Inject constructor() {

    fun thresholdBytes(minFreeSpaceMb: Int): Long = minFreeSpaceMb.toLong() * 1024 * 1024

    /** Unknown free space (negative bytes) never triggers a stop; a full volume (0) does. */
    fun shouldStop(freeBytes: Long, minFreeSpaceMb: Int): Boolean =
        freeBytes in 0 until thresholdBytes(minFreeSpaceMb)

    /**
     * Checks free space every [intervalMs] and invokes [onLowSpace] once when it drops
     * below the threshold, then returns. Cancellation of the calling coroutine stops watching.
     */
    suspend fun watch(
        minFreeSpaceMb: Int,
        intervalMs: Long = CHECK_INTERVAL_MS,
        freeSpace: suspend () -> FreeSpace,
        onLowSpace: suspend (FreeSpace) -> Unit,
    ) {
        while (true) {
            delay(intervalMs)
            val space = freeSpace()
            if (shouldStop(space.bytes, minFreeSpaceMb)) {
                onLowSpace(space)
                return
            }
        }
    }

    companion object {
        const val CHECK_INTERVAL_MS = 5_000L
    }
}