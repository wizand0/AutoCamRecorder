package ru.wizand.autocamrecorder.data.repository

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.wizand.autocamrecorder.data.database.dao.FileDao
import ru.wizand.autocamrecorder.data.database.dao.SessionDao
import ru.wizand.autocamrecorder.data.database.entity.RecordingFileEntity
import ru.wizand.autocamrecorder.data.database.entity.RecordingSessionEntity

@OptIn(ExperimentalCoroutinesApi::class)
class RoomRecordingRepositoryTest {

    private val sessions = mutableMapOf<String, RecordingSessionEntity>()
    private val files = mutableMapOf<String, RecordingFileEntity>()
    private val sessionDao = mockk<SessionDao>()
    private val fileDao = mockk<FileDao>()
    private val repository = RoomRecordingRepository(sessionDao, fileDao)

    @Before
    fun setUp() {
        sessions.clear()
        files.clear()
        coEvery { sessionDao.getById(any()) } answers { sessions[firstArg()] }
        coEvery { sessionDao.update(any()) } answers {
            val entity = firstArg<RecordingSessionEntity>()
            sessions[entity.id] = entity
            Unit
        }
        coEvery { sessionDao.deleteById(any()) } answers {
            sessions.remove(firstArg<String>())
            Unit
        }
        coEvery { fileDao.getById(any()) } answers { files[firstArg()] }
        coEvery { fileDao.deleteById(any()) } answers {
            files.remove(firstArg<String>())
            Unit
        }
        coEvery { fileDao.getBySession(any()) } answers {
            files.values.filter { it.sessionId == firstArg<String>() }.sortedBy { it.segmentIndex }
        }
    }

    private fun addSession(id: String, status: String = "COMPLETED") {
        sessions[id] = RecordingSessionEntity(
            id = id,
            startTime = 0L,
            endTime = 1L,
            status = status,
            quality = "HD_720",
            lens = "BACK",
            segmentMinutes = 10,
            maxDurationMinutes = 60,
            audioEnabled = true,
            errorMessage = null,
            scheduleId = null,
            totalBytes = 0L,
            segmentCount = 0,
        )
    }

    private fun addFile(id: String, sessionId: String, index: Int) {
        files[id] = RecordingFileEntity(
            id = id,
            sessionId = sessionId,
            uri = "file:///storage/$id.mp4",
            fileName = "$id.mp4",
            fileSize = 1000L,
            durationMs = 60_000L,
            width = 1280,
            height = 720,
            createdAt = 0L,
            segmentIndex = index,
            status = "OK",
        )
    }

    @Test
    fun `delete one of several files keeps the session`() = runTest {
        addSession("s1")
        addFile("f1", "s1", 1)
        addFile("f2", "s1", 2)
        addFile("f3", "s1", 3)

        repository.deleteFile("f2")

        assertFalse(files.containsKey("f2"))
        assertEquals(2, files.size)
        assertTrue(sessions.containsKey("s1"))
    }

    @Test
    fun `delete last file removes the session`() = runTest {
        addSession("s1")
        addFile("f1", "s1", 1)

        repository.deleteFile("f1")

        assertFalse(files.containsKey("f1"))
        assertFalse(sessions.containsKey("s1"))
    }

    @Test
    fun `delete several files sequentially removes session after the last one`() = runTest {
        addSession("s1")
        addFile("f1", "s1", 1)
        addFile("f2", "s1", 2)

        repository.deleteFile("f1")
        assertTrue(sessions.containsKey("s1"))

        repository.deleteFile("f2")
        assertFalse(sessions.containsKey("s1"))
        assertTrue(files.isEmpty())
    }

    @Test
    fun `delete last file of running session keeps the session`() = runTest {
        addSession("s-live", status = "RUNNING")
        addFile("f1", "s-live", 1)

        repository.deleteFile("f1")

        assertFalse(files.containsKey("f1"))
        assertTrue(sessions.containsKey("s-live"))
    }

    @Test
    fun `delete unknown file changes nothing`() = runTest {
        addSession("s1")
        addFile("f1", "s1", 1)

        repository.deleteFile("missing")

        assertEquals(1, files.size)
        assertTrue(sessions.containsKey("s1"))
    }

    @Test
    fun `delete file recalculates session aggregates`() = runTest {
        addSession("s1")
        addFile("f1", "s1", 1)
        addFile("f2", "s1", 2)
        sessions["s1"] = sessions["s1"]!!.copy(segmentCount = 2, totalBytes = 2000L)

        repository.deleteFile("f1")

        val session = sessions["s1"]!!
        assertEquals(1, session.segmentCount)
        assertEquals(1000L, session.totalBytes)
    }

    @Test
    fun `sessions with files survive restart reconciliation query`() = runTest {
        addSession("s1")
        addSession("s-empty")
        addFile("f1", "s1", 1)
        coEvery { sessionDao.getAll() } answers { sessions.values.toList() }

        val all = repository.getAllSessions()

        assertEquals(2, all.size)
        assertTrue(repository.getFiles("s1").isNotEmpty())
        assertTrue(repository.getFiles("s-empty").isEmpty())
    }
}