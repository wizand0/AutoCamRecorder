package ru.wizand.autocamrecorder.presentation.navigation

object Destinations {
    const val DASHBOARD = "dashboard"
    const val SCHEDULE = "schedule"
    const val RECORDINGS = "recordings"
    const val SETTINGS = "settings"
    const val PERMISSIONS = "permissions"
    const val ECO = "eco"
    const val SESSION_DETAIL = "session/{sessionId}"

    fun sessionDetail(sessionId: String): String = "session/$sessionId"
}
