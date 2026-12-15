package ru.wizand.autocamrecorder.presentation.navigation

object Destinations {
    const val DASHBOARD = "dashboard"
    const val SCHEDULE = "schedule"
    const val RECORDINGS = "recordings"
    const val SETTINGS = "settings"
    const val PERMISSIONS = "permissions"
    const val ECO = "eco"
    const val SESSION_DETAIL = "session/{sessionId}"
    const val SCHEDULE_EDIT = "schedule/edit?scheduleId={scheduleId}"
    const val PLAYER = "player/{sessionId}?fileId={fileId}"
    const val ERROR_LOG = "errors"

    fun sessionDetail(sessionId: String): String = "session/$sessionId"
    fun scheduleEdit(scheduleId: String? = null): String =
        if (scheduleId == null) "schedule/edit?scheduleId=" else "schedule/edit?scheduleId=$scheduleId"
    fun player(sessionId: String, fileId: String? = null): String =
        if (fileId == null) "player/$sessionId?fileId=" else "player/$sessionId?fileId=$fileId"
}
