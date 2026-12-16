package ru.wizand.autocamrecorder.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.wizand.autocamrecorder.data.storage.RecordingFileOperator
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteRecordingFileUseCaseTest {

    private val repository = mockk<RecordingRepository>(relaxed = true)
    private val operator = mockk<RecordingFileOperator>()
    private val useCase = DeleteRecordingFileUseCase(repository, operator)

    private fun file(status: FileStatus = FileStatus.OK) = RecordingFile(
        id = "f1",
        sessionId = "s1",
        uri = "content://media/external/video/media/1",
        fileName = "AutoCam_x_seg001.mp4",
        status = status,
    )

    @Test
    fun `successful physical delete removes db record`() = runTest {
        val target = file()
        every { operator.delete(target) } returns Result.success(Unit)

        val result = useCase(target)

        assertTrue(result.isSuccess)
        coVerify(exactly = 1) { repository.deleteFile("f1") }
    }

    @Test
    fun `failed physical delete keeps db record`() = runTest {
        val target = file()
        every { operator.delete(target) } returns Result.failure(java.io.IOException("Delete failed"))

        val result = useCase(target)

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { repository.deleteFile(any()) }
    }

    @Test
    fun `writing file cannot be deleted`() = runTest {
        val target = file(FileStatus.WRITING)

        val result = useCase(target)

        assertTrue(result.isFailure)
        coVerify(exactly = 0) { operator.delete(any()) }
        coVerify(exactly = 0) { repository.deleteFile(any()) }
    }
}