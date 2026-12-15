package ru.wizand.autocamrecorder.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FileNamingTest {

    @Test
    fun `segment name has date time and zero-padded index`() {
        assertEquals(
            "AutoCam_2026-12-15_09-00_seg001.mp4",
            FileNaming.segmentName("2026-12-15_09-00", 1),
        )
    }

    @Test
    fun `segment index pads to three digits`() {
        assertEquals(
            "AutoCam_2026-12-15_09-00_seg042.mp4",
            FileNaming.segmentName("2026-12-15_09-00", 42),
        )
    }
}

class FormattersTest {

    @Test
    fun `duration formats minutes and seconds`() {
        assertEquals("02:05", Formatters.duration(125_000))
    }

    @Test
    fun `duration formats hours when long`() {
        assertEquals("1:02:05", Formatters.duration(3_725_000))
    }

    @Test
    fun `duration clamps negatives`() {
        assertEquals("00:00", Formatters.duration(-5))
    }

    @Test
    fun `bytes formats megabytes`() {
        assertEquals("5.0 MB", Formatters.bytes(5 * 1024 * 1024))
    }

    @Test
    fun `bytes formats gigabytes`() {
        assertEquals("2.00 GB", Formatters.bytes(2L * 1024 * 1024 * 1024))
    }
}
