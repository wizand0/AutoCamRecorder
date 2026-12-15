package ru.wizand.autocamrecorder.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaProbeTest {

    @Test
    fun `valid video has no reason`() {
        assertNull(MediaProbe.evaluate(durationMs = 60_000, width = 1920, height = 1080))
    }

    @Test
    fun `zero duration is invalid`() {
        assertEquals("No video duration", MediaProbe.evaluate(0, 1920, 1080))
    }

    @Test
    fun `missing dimensions means no video track`() {
        assertEquals("No video track", MediaProbe.evaluate(60_000, 0, 0))
    }

    @Test
    fun `negative duration is invalid`() {
        assertEquals("No video duration", MediaProbe.evaluate(-1, 1280, 720))
    }
}
