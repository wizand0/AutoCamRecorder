package ru.wizand.autocamrecorder.util

import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton

interface ElapsedClock {
    fun now(): Long
}

@Singleton
class SystemElapsedClock @Inject constructor() : ElapsedClock {
    override fun now(): Long = SystemClock.elapsedRealtime()
}
