package ru.wizand.autocamrecorder.service.recording

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface RecordingServiceIntentFactory {
    fun create(action: String): Intent
}

@Singleton
class AndroidRecordingServiceIntentFactory @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : RecordingServiceIntentFactory {
    override fun create(action: String): Intent =
        Intent(context, RecordingService::class.java).setAction(action)
}
