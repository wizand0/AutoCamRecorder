package ru.wizand.autocamrecorder.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import ru.wizand.autocamrecorder.presentation.screens.dashboard.DashboardScreen
import ru.wizand.autocamrecorder.presentation.screens.permissions.PermissionsScreen
import ru.wizand.autocamrecorder.presentation.screens.recordings.RecordingsScreen
import ru.wizand.autocamrecorder.presentation.screens.schedule.ScheduleScreen
import ru.wizand.autocamrecorder.presentation.screens.settings.EcoScreen
import ru.wizand.autocamrecorder.presentation.screens.settings.SettingsScreen

@Composable
fun AutoCamNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Destinations.DASHBOARD) {
        composable(Destinations.DASHBOARD) {
            DashboardScreen(
                onOpenSchedule = { navController.navigate(Destinations.SCHEDULE) },
                onOpenRecordings = { navController.navigate(Destinations.RECORDINGS) },
                onOpenSettings = { navController.navigate(Destinations.SETTINGS) },
                onOpenPermissions = { navController.navigate(Destinations.PERMISSIONS) },
                onOpenEco = { navController.navigate(Destinations.ECO) },
            )
        }
        composable(Destinations.SCHEDULE) {
            ScheduleScreen(onBack = { navController.popBackStack() })
        }
        composable(Destinations.RECORDINGS) {
            RecordingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Destinations.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
        composable(Destinations.PERMISSIONS) {
            PermissionsScreen(onBack = { navController.popBackStack() })
        }
        composable(Destinations.ECO) {
            EcoScreen(onExit = { navController.popBackStack() })
        }
    }
}
