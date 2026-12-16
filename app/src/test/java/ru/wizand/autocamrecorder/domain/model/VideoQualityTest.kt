package ru.wizand.autocamrecorder.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoQualityTest {

    @Test
    fun `requested quality is kept when supported`() {
        val supported = setOf(VideoQuality.HD_720, VideoQuality.FHD_1080, VideoQuality.UHD_2160)
        assertEquals(VideoQuality.FHD_1080, VideoQuality.nearestSupported(VideoQuality.FHD_1080, supported))
    }

    @Test
    fun `falls back to closest lower supported quality`() {
        val supported = setOf(VideoQuality.SD_480, VideoQuality.HD_720, VideoQuality.FHD_1080)
        assertEquals(VideoQuality.FHD_1080, VideoQuality.nearestSupported(VideoQuality.UHD_2160, supported))
        assertEquals(VideoQuality.FHD_1080, VideoQuality.nearestSupported(VideoQuality.QHD_1440, supported))
        assertEquals(VideoQuality.HD_720, VideoQuality.nearestSupported(VideoQuality.QHD_1440, setOf(VideoQuality.SD_480, VideoQuality.HD_720)))
    }

    @Test
    fun `falls back to lowest available when everything is above requested`() {
        val supported = setOf(VideoQuality.FHD_1080, VideoQuality.UHD_2160)
        assertEquals(VideoQuality.FHD_1080, VideoQuality.nearestSupported(VideoQuality.SD_480, supported))
    }

    @Test
    fun `qhd sits between fhd and uhd`() {
        val supported = setOf(VideoQuality.HD_720, VideoQuality.QHD_1440, VideoQuality.UHD_2160)
        assertEquals(VideoQuality.QHD_1440, VideoQuality.nearestSupported(VideoQuality.UHD_2160, setOf(VideoQuality.HD_720, VideoQuality.QHD_1440)))
        assertEquals(VideoQuality.QHD_1440, VideoQuality.nearestSupported(VideoQuality.QHD_1440, supported))
    }

    @Test
    fun `empty support yields null`() {
        assertNull(VideoQuality.nearestSupported(VideoQuality.HD_720, emptySet()))
    }
}