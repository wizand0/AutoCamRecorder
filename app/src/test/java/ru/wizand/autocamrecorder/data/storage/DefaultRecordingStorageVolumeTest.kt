package ru.wizand.autocamrecorder.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DefaultRecordingStorageVolumeTest {

    private val primary = "/storage/emulated/0"
    private val dirs = listOf(
        "/storage/emulated/0/Android/data/ru.wizand.autocamrecorder/files",
        "/storage/1234-ABCD/Android/data/ru.wizand.autocamrecorder/files",
    )

    @Test
    fun `primary doc id resolves to primary volume`() {
        assertEquals(primary, DefaultRecordingStorage.resolveVolumePath("primary:Movies/AutoCam", dirs, primary))
    }

    @Test
    fun `sd volume id resolves to matching external dir`() {
        assertEquals(dirs[1], DefaultRecordingStorage.resolveVolumePath("1234-ABCD:Movies", dirs, primary))
    }

    @Test
    fun `volume id match is case insensitive`() {
        assertEquals(dirs[1], DefaultRecordingStorage.resolveVolumePath("1234-abcd:Movies", dirs, primary))
    }

    @Test
    fun `unmounted volume is not resolved`() {
        assertNull(DefaultRecordingStorage.resolveVolumePath("9999-FFFF:Movies", dirs, primary))
    }

    @Test
    fun `doc id without volume separator is not resolved`() {
        assertNull(DefaultRecordingStorage.resolveVolumePath("rawdocument", dirs, primary))
        assertNull(DefaultRecordingStorage.resolveVolumePath("", dirs, primary))
        assertNull(DefaultRecordingStorage.resolveVolumePath(":Movies", dirs, primary))
    }

    @Test
    fun `volume id must match a whole path segment`() {
        val tricky = listOf("/storage/x1234-ABCDx/Android/data/pkg/files")
        assertNull(DefaultRecordingStorage.resolveVolumePath("1234-ABCD:Movies", tricky, primary))
    }
}