package ru.wizand.autocamrecorder.presentation.screens.settings

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import ru.wizand.autocamrecorder.domain.model.CameraLens
import ru.wizand.autocamrecorder.domain.model.RecordingSettings
import ru.wizand.autocamrecorder.domain.model.VideoQuality
import ru.wizand.autocamrecorder.domain.repository.RecordingManager
import ru.wizand.autocamrecorder.domain.repository.RecordingStorage
import ru.wizand.autocamrecorder.domain.repository.SettingsRepository

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()
    private val settings = MutableStateFlow(RecordingSettings())
    private val repository = mockk<SettingsRepository>(relaxed = true)
    private val storage = mockk<RecordingStorage>(relaxed = true)
    private val manager = mockk<RecordingManager>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        settings.value = RecordingSettings()
        every { repository.settings } returns settings
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `quality change persists to repository`() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(repository, storage, manager)
        viewModel.setQuality(VideoQuality.FHD_1080)

        coVerify {
            repository.update(match { it.quality == VideoQuality.FHD_1080 })
        }
    }

    @Test
    fun `min free space is clamped`() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(repository, storage, manager)
        viewModel.setMinFreeSpace(50_000)

        coVerify { repository.update(match { it.minFreeSpaceMb == 10_000 }) }
    }

    @Test
    fun `camera lens change persists to repository`() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(repository, storage, manager)
        viewModel.setLens(CameraLens.FRONT)

        coVerify { repository.update(match { it.lens == CameraLens.FRONT }) }
    }

    @Test
    fun `lens switch downgrades quality to closest supported`() = runTest(dispatcher) {
        settings.value = RecordingSettings(quality = VideoQuality.UHD_2160)
        coEvery { manager.supportedQualities(CameraLens.FRONT) } returns setOf(VideoQuality.SD_480, VideoQuality.HD_720)
        val viewModel = SettingsViewModel(repository, storage, manager)
        val subscription = viewModel.settings.launchIn(backgroundScope)

        viewModel.setLens(CameraLens.FRONT)

        coVerify {
            repository.update(match { it.lens == CameraLens.FRONT && it.quality == VideoQuality.HD_720 })
        }
        subscription.cancel()
    }

    @Test
    fun `lens switch keeps quality when capabilities are unknown`() = runTest(dispatcher) {
        coEvery { manager.supportedQualities(CameraLens.FRONT) } returns emptySet()
        val viewModel = SettingsViewModel(repository, storage, manager)

        viewModel.setLens(CameraLens.FRONT)

        coVerify {
            repository.update(match { it.lens == CameraLens.FRONT && it.quality == VideoQuality.HD_720 })
        }
    }
}