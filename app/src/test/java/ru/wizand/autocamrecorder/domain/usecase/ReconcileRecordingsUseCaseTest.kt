package ru.wizand.autocamrecorder.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.wizand.autocamrecorder.data.storage.MediaProbe
import ru.wizand.autocamrecorder.data.storage.ProbeResult
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage

@OptIn(ExperimentalCoroutinesApi::class)
class ReconcileRecordingsUseCaseTest {

    private val repository = mockk<RecordingRepository>(relaxed = true)
    private val storage = mockk<RecordingStorage>(relaxed = true)
    private val probe = mockk<MediaProbe>()
    private val useCase = ReconcileRecordingsUseCase(repository, storage, probe)

    @Test
    fun `running session is marked interrupted`() = runTest {
        val running = RecordingSession(id = "s1", startTime = 0, status = SessionStatus.RUNNING)
        coEvery { repository.getRunningSessions() } returns listOf(running)
        coEvery { repository.getWritingFiles() } returns emptyList()
        coEvery { repository.getAllFileNames() } returns emptySet()
        coEvery { storage.listExistingSegments() } returns emptyList()

        val report = useCase()

        assertEquals(1, report.interruptedSessions)
        coVerify { repository.updateSession(match { it.id == "s1" && it.status == SessionStatus.INTERRUPTED }) }
    }

    @Test
    fun `writing file with valid probe becomes OK`() = runTest {
        val writing = RecordingFile(id = "f1", sessionId = "s1", uri = "file:///x.mp4", fileName = "x.mp4", status = FileStatus.WRITING)
        coEvery { repository.getRunningSessions() } returns emptyList()
        coEvery { repository.getWritingFiles() } returns listOf(writing)
        coEvery { repository.getAllFileNames() } returns setOf("x.mp4")
        coEvery { storage.listExistingSegments() } returns emptyList()
        every { probe.probe(any(), any()) } returns ProbeResult(true, 60_000, 1280, 720, 5_000, null)

        val report = useCase()

        assertEquals(1, report.recoveredFiles)
        coVerify { repository.updateFile(match { it.id == "f1" && it.status == FileStatus.OK && it.durationMs == 60_000L }) }
    }

    @Test
    fun `writing file with invalid probe becomes FAILED`() = runTest {
        val writing = RecordingFile(id = "f2", sessionId = "s1", uri = "file:///y.mp4", fileName = "y.mp4", status = FileStatus.WRITING)
        coEvery { repository.getRunningSessions() } returns emptyList()
        coEvery { repository.getWritingFiles() } returns listOf(writing)
        coEvery { repository.getAllFileNames() } returns setOf("y.mp4")
        coEvery { storage.listExistingSegments() } returns emptyList()
        every { probe.probe(any(), any()) } returns ProbeResult(false, 0, 0, 0, 0, "No video duration")

        val report = useCase()

        assertEquals(1, report.failedFiles)
        coVerify { repository.updateFile(match { it.id == "f2" && it.status == FileStatus.FAILED }) }
    }
}
