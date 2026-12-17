package ru.wizand.autocamrecorder.domain.usecase

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.wizand.autocamrecorder.domain.repository.FreeSpace

@OptIn(ExperimentalCoroutinesApi::class)
class SpaceWatcherTest {

    private val watcher = SpaceWatcher()

    @Test
    fun `threshold converts megabytes to bytes`() {
        assertEquals(500L * 1024 * 1024, watcher.thresholdBytes(500))
        assertEquals(100L * 1024 * 1024, watcher.thresholdBytes(100))
    }

    @Test
    fun `stops when free space is below threshold`() {
        assertTrue(watcher.shouldStop(0, 500))
        assertTrue(watcher.shouldStop(500L * 1024 * 1024 - 1, 500))
    }

    @Test
    fun `continues at or above threshold`() {
        assertFalse(watcher.shouldStop(500L * 1024 * 1024, 500))
        assertFalse(watcher.shouldStop(10L * 1024 * 1024 * 1024, 500))
    }

    @Test
    fun `unknown free space never triggers stop`() {
        assertFalse(watcher.shouldStop(-1, 500))
        assertFalse(watcher.shouldStop(Long.MIN_VALUE, 100))
    }

    @Test
    fun `watch checks every 5 seconds and triggers once below threshold`() = runTest {
        var remaining = 600L * 1024 * 1024
        var checks = 0
        var triggered = 0
        val job = launch {
            watcher.watch(
                minFreeSpaceMb = 500,
                freeSpace = {
                    checks++
                    FreeSpace(remaining, approximate = false)
                },
                onLowSpace = { triggered++ },
            )
        }
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(1, checks)
        assertEquals(0, triggered)
        remaining = 400L * 1024 * 1024
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(2, checks)
        assertEquals(1, triggered)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `watch does not check before interval elapses`() = runTest {
        var checks = 0
        val job = launch {
            watcher.watch(
                minFreeSpaceMb = 500,
                freeSpace = {
                    checks++
                    FreeSpace(Long.MAX_VALUE, approximate = false)
                },
                onLowSpace = {},
            )
        }
        advanceTimeBy(4_999)
        runCurrent()
        assertEquals(0, checks)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, checks)
        job.cancel()
    }

    @Test
    fun `watch keeps going when measurement is unavailable`() = runTest {
        var checks = 0
        var triggered = 0
        val job = launch {
            watcher.watch(
                minFreeSpaceMb = 500,
                freeSpace = {
                    checks++
                    FreeSpace(-1, approximate = true)
                },
                onLowSpace = { triggered++ },
            )
        }
        advanceTimeBy(15_000)
        runCurrent()
        assertEquals(3, checks)
        assertEquals(0, triggered)
        assertFalse(job.isCompleted)
        job.cancel()
    }

    @Test
    fun `watch respects custom interval`() = runTest {
        var checks = 0
        val job = launch {
            watcher.watch(
                minFreeSpaceMb = 500,
                intervalMs = 1_000,
                freeSpace = {
                    checks++
                    FreeSpace(Long.MAX_VALUE, approximate = false)
                },
                onLowSpace = {},
            )
        }
        advanceTimeBy(3_000)
        runCurrent()
        assertEquals(3, checks)
        job.cancel()
    }

    @Test
    fun `low space callback receives the measurement`() = runTest {
        var received: FreeSpace? = null
        val job = launch {
            watcher.watch(
                minFreeSpaceMb = 500,
                freeSpace = { FreeSpace(123, approximate = true) },
                onLowSpace = { received = it },
            )
        }
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(FreeSpace(123, approximate = true), received)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `full volume triggers stop`() = runTest {
        var triggered = 0
        val job = launch {
            watcher.watch(
                minFreeSpaceMb = 500,
                freeSpace = { FreeSpace(0, approximate = false) },
                onLowSpace = { triggered++ },
            )
        }
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(1, triggered)
        assertTrue(job.isCompleted)
    }

    @Test
    fun `cancellation stops watching`() = runTest {
        var checks = 0
        val job = launch {
            watcher.watch(
                minFreeSpaceMb = 500,
                freeSpace = {
                    checks++
                    FreeSpace(Long.MAX_VALUE, approximate = false)
                },
                onLowSpace = {},
            )
        }
        advanceTimeBy(5_000)
        runCurrent()
        job.cancel()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(1, checks)
    }
}