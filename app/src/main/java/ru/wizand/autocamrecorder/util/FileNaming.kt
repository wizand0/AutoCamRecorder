package ru.wizand.autocamrecorder.util

object FileNaming {
    fun segmentName(sessionTimestamp: String, segmentIndex: Int): String =
        "AutoCam_${sessionTimestamp}_seg%03d.mp4".format(segmentIndex)
}
