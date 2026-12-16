package ru.wizand.autocamrecorder.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ru.wizand.autocamrecorder.R
import ru.wizand.autocamrecorder.presentation.components.AdaptiveNavigation
import ru.wizand.autocamrecorder.presentation.components.AppIcons
import ru.wizand.autocamrecorder.presentation.components.NavItem
import ru.wizand.autocamrecorder.presentation.screens.dashboard.DashboardScreen
import ru.wizand.autocamrecorder.presentation.screens.errors.ErrorLogScreen
import ru.wizand.autocamrecorder.presentation.screens.permissions.PermissionsScreen
import ru.wizand.autocamrecorder.presentation.screens.player.PlayerScreen
import ru.wizand.autocamrecorder.presentation.screens.recordings.RecordingsScreen
import ru.wizand.autocamrecorder.presentation.screens.recordings.SessionDetailScreen
import ru.wizand.autocamrecorder.presentation.screens.schedule.ScheduleEditScreen
import ru.wizand.autocamrecorder.presentation.screens.schedule.ScheduleScreen
import ru.wizand.autocamrecorder.presentation.screens.settings.EcoScreen
import ru.wizand.autocamrecorder.presentation.screens.settings.SettingsScreen

private val TOP_LEVEL = listOf(
    Destinations.DASHBOARD,
    Destinations.RECORDINGS,
    Destinations.SCHEDULE,
    Destinations.SETTINGS,
)

@Composable
fun AutoCamNavHost(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val items = listOf(
        NavItem(Destinations.DASHBOARD, stringResource(R.string.nav_home), AppIcons.Home),
        NavItem(Destinations.RECORDINGS, stringResource(R.string.nav_recordings), AppIcons.VideoLibrary),
        NavItem(Destinations.SCHEDULE, stringResource(R.string.nav_schedule), AppIcons.Calendar),
        NavItem(Destinations.SETTINGS, stringResource(R.string.nav_settings), AppIcons.Settings),
    )

    val navigateTop: (String) -> Unit = remember(navController) {
        { route ->
            navController.navigate(route) {
                popUpTo(Destinations.DASHBOARD) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    AdaptiveNavigation(
        items = items,
        selectedRoute = currentRoute,
        onSelect = navigateTop,
        visible = currentRoute in TOP_LEVEL,
    ) {
        NavHost(navController = navController, startDestination = Destinations.DASHBOARD) {
            composable(Destinations.DASHBOARD) {
                DashboardScreen(
                    onOpenSchedule = { navigateTop(Destinations.SCHEDULE) },
                    onOpenRecordings = { navigateTop(Destinations.RECORDINGS) },
                    onOpenSettings = { navigateTop(Destinations.SETTINGS) },
                    onOpenPermissions = { navController.navigate(Destinations.PERMISSIONS) },
                    onOpenEco = { navController.navigate(Destinations.ECO) },
                )
            }
            composable(Destinations.SCHEDULE) {
                ScheduleScreen(
                    onAdd = { navController.navigate(Destinations.scheduleEdit()) },
                    onEdit = { navController.navigate(Destinations.scheduleEdit(it)) },
                )
            }
            composable(
                route = Destinations.SCHEDULE_EDIT,
                arguments = listOf(
                    navArgument("scheduleId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) {
                ScheduleEditScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                )
            }
            composable(Destinations.RECORDINGS) {
                RecordingsScreen(
                    onOpenSession = { navController.navigate(Destinations.sessionDetail(it)) },
                )
            }
            composable(
                route = Destinations.SESSION_DETAIL,
                arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
            ) {
                SessionDetailScreen(
                    onBack = { navController.popBackStack() },
                    onPlaySession = { navController.navigate(Destinations.player(it)) },
                    onPlayFile = { sessionId, fileId -> navController.navigate(Destinations.player(sessionId, fileId)) },
                )
            }
            composable(
                route = Destinations.PLAYER,
                arguments = listOf(
                    navArgument("sessionId") { type = NavType.StringType },
                    navArgument("fileId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) {
                PlayerScreen(onBack = { navController.popBackStack() })
            }
            composable(Destinations.ERROR_LOG) {
                ErrorLogScreen(onBack = { navController.popBackStack() })
            }
            composable(Destinations.SETTINGS) {
                SettingsScreen(
                    onOpenErrorLog = { navController.navigate(Destinations.ERROR_LOG) },
                    onOpenPermissions = { navController.navigate(Destinations.PERMISSIONS) },
                )
            }
            composable(Destinations.PERMISSIONS) {
                PermissionsScreen(onBack = { navController.popBackStack() })
            }
            composable(Destinations.ECO) {
                EcoScreen(onExit = { navController.popBackStack() })
            }
        }
    }
}
