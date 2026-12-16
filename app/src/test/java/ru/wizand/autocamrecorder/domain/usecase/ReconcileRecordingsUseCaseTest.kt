package ru.wizand.autocamrecorder.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.wizand.autocamrecorder.data.storage.MediaProbe
import ru.wizand.autocamrecorder.data.storage.ProbeResult
import ru.wizand.autocamrecorder.data.storage.RecordingFileOperator
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.model.RecordingSession
import ru.wizand.autocamrecorder.domain.model.RecordingState
import ru.wizand.autocamrecorder.domain.model.SessionStatus
import ru.wizand.autocamrecorder.domain.repository.RecordingController
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage

@OptIn(ExperimentalCoroutinesApi::class)
class ReconcileRecordingsUseCaseTest {

    private val repository = mockk<RecordingRepository>(relaxed = true)
    private val storage = mockk<RecordingStorage>(relaxed = true)
    private val probe = mockk<MediaProbe>()
    private val operator = mockk<RecordingFileOperator>(relaxed = true)
    private val controller = mockk<RecordingController>()
    private val useCase = ReconcileRecordingsUseCase(repository, storage, probe, operator, controller)

    init {
        every { controller.state } returns MutableStateFlow(RecordingState.Idle)
    }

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

    @Test
    fun `empty completed session is removed on startup`() = runTest {
        val empty = RecordingSession(id = "s-empty", startTime = 0, status = SessionStatus.COMPLETED)
        coEvery { repository.getRunningSessions() } returns emptyList()
        coEvery { repository.getWritingFiles() } returns emptyList()
        coEvery { repository.getAllSessions() } returns listOf(empty)
        coEvery { repository.getFiles("s-empty") } returns emptyList()
        coEvery { storage.listExistingSegments() } returns emptyList()

        val report = useCase()

        assertEquals(1, report.removedEmptySessions)
        coVerify { repository.deleteSession("s-empty") }
    }

    @Test
    fun `session with remaining files is kept`() = runTest {
        val session = RecordingSession(id = "s2", startTime = 0, status = SessionStatus.COMPLETED)
        val file = RecordingFile(id = "f1", sessionId = "s2", uri = "file:///x.mp4", fileName = "x.mp4", status = FileStatus.OK)
        coEvery { repository.getRunningSessions() } returns emptyList()
        coEvery { repository.getWritingFiles() } returns emptyList()
        coEvery { repository.getAllSessions() } returns listOf(session)
        coEvery { repository.getFiles("s2") } returns listOf(file)
        coEvery { repository.getAllFileNames() } returns setOf("x.mp4")
        coEvery { storage.listExistingSegments() } returns emptyList()
        every { operator.exists(file) } returns true

        val report = useCase()

        assertEquals(0, report.removedEmptySessions)
        coVerify(exactly = 0) { repository.deleteSession(any()) }
    }

    @Test
    fun `ok file without physical file becomes MISSING`() = runTest {
        val session = RecordingSession(id = "s3", startTime = 0, status = SessionStatus.COMPLETED)
        val file = RecordingFile(id = "f-gone", sessionId = "s3", uri = "content://media/external/video/media/7", fileName = "gone.mp4", status = FileStatus.OK)
        coEvery { repository.getRunningSessions() } returns emptyList()
        coEvery { repository.getWritingFiles() } returns emptyList()
        coEvery { repository.getAllSessions() } returns listOf(session)
        coEvery { repository.getFiles("s3") } returns listOf(file)
        coEvery { repository.getAllFileNames() } returns setOf("gone.mp4")
        coEvery { storage.listExistingSegments() } returns emptyList()
        every { operator.exists(file) } returns false

        val report = useCase()

        assertEquals(1, report.missingFiles)
        coVerify { repository.updateFile(match { it.id == "f-gone" && it.status == FileStatus.MISSING }) }
    }

    @Test
    fun `orphan already known by uri is not imported again`() = runTest {
        val knownUri = "content://media/external/video/media/42"
        val uri = mockk<android.net.Uri>()
        every { uri.toString() } returns knownUri
        coEvery { repository.getRunningSessions() } returns emptyList()
        coEvery { repository.getWritingFiles() } returns emptyList()
        coEvery { repository.getAllFileNames() } returns setOf("renamed.mp4")
        coEvery { repository.getAllFileUris() } returns setOf(knownUri)
        coEvery { storage.listExistingSegments() } returns listOf(
            ru.wizand.autocamrecorder.domain.repository.ExistingSegment(uri, "AutoCam_x_seg001.mp4", 1000),
        )

        val report = useCase()

        assertEquals(0, report.orphanFiles)
        coVerify(exactly = 0) { repository.createSession(any()) }
    }

    @Test
    fun `reconcile is skipped while recording is active`() = runTest {
        every { controller.state } returns MutableStateFlow(
            RecordingState.Recording(0L, 1, 0, 0, ru.wizand.autocamrecorder.domain.model.VideoQuality.HD_720, ru.wizand.autocamrecorder.domain.model.CameraLens.BACK),
        )

        val report = useCase()

        assertEquals(0, report.interruptedSessions)
        coVerify(exactly = 0) { repository.getRunningSessions() }
        coVerify(exactly = 0) { storage.cleanupPendingSegments(any()) }
    }

    @Test
    fun `pending cleanup receives known uris`() = runTest {
        coEvery { repository.getRunningSessions() } returns emptyList()
        coEvery { repository.getWritingFiles() } returns emptyList()
        coEvery { repository.getAllSessions() } returns emptyList()
        coEvery { repository.getAllFileUris() } returns setOf("file:///keep.mp4")
        coEvery { storage.listExistingSegments() } returns emptyList()

        useCase()

        coVerify { storage.cleanupPendingSegments(setOf("file:///keep.mp4")) }
    }
}