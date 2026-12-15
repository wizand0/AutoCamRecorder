package ru.wizand.autocamrecorder.presentation.screens.player

import androidx.lifecycle.SavedStateHandle
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import ru.wizand.autocamrecorder.domain.model.FileStatus
import ru.wizand.autocamrecorder.domain.model.RecordingFile
import ru.wizand.autocamrecorder.domain.repository.RecordingRepository

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val files = MutableStateFlow<List<RecordingFile>>(emptyList())
    private val repository = mockk<RecordingRepository>()

    private fun file(id: String, index: Int, status: FileStatus) =
        RecordingFile(id = id, sessionId = "s1", uri = "file:///$id.mp4", fileName = "$id.mp4", segmentIndex = index, status = status)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        every { repository.observeFiles("s1") } returns files
        files.value = listOf(
            file("b", 2, FileStatus.OK),
            file("a", 1, FileStatus.OK),
            file("c", 3, FileStatus.FAILED),
        )
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `session mode plays all OK files sorted by index`() = runTest(dispatcher) {
        val vm = PlayerViewModel(repository, SavedStateHandle(mapOf("sessionId" to "s1", "fileId" to null)))
        backgroundScope.launch { vm.files.collect {} }
        assertEquals(listOf("a", "b"), vm.files.value.map { it.id })
    }

    @Test
    fun `single file mode plays only that file`() = runTest(dispatcher) {
        val vm = PlayerViewModel(repository, SavedStateHandle(mapOf("sessionId" to "s1", "fileId" to "b")))
        backgroundScope.launch { vm.files.collect {} }
        assertEquals(listOf("b"), vm.files.value.map { it.id })
    }
}
