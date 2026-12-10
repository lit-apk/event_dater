package top.lighilit.event_dater.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import top.lighilit.event_dater.auth.Auth
import top.lighilit.event_dater.data.DataRepository
import top.lighilit.event_dater.ui.screens.EventDetailScreen
import top.lighilit.event_dater.ui.screens.EventListScreen
import top.lighilit.event_dater.ui.screens.LoginScreen
import top.lighilit.event_dater.ui.screens.SettingsScreen

object Routes {
    const val LOGIN = "login"
    const val EVENT_LIST = "event_list"
    const val EVENT_DETAIL = "event_detail/{eventId}/{mode}"
    const val SETTINGS = "settings"
    fun eventDetail(eventId: Long, mode: String) = "event_detail/$eventId/$mode"
}

@Composable
fun AppNavigation(
    repository: DataRepository,
    auth: Auth,
    navController: NavHostController = rememberNavController()
) {
    val loggedIn by auth.isLoggedIn.collectAsState()
    val startDest = if (loggedIn) Routes.EVENT_LIST else Routes.LOGIN

    NavHost(navController = navController, startDestination = startDest) {
        composable(Routes.LOGIN) {
            LoginScreen(
                auth = auth,
                onLoginSuccess = {
                    navController.navigate(Routes.EVENT_LIST) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.EVENT_LIST) {
            EventListScreen(
                repository = repository,
                onEventClick = { eventId, mode ->
                    navController.navigate(Routes.eventDetail(eventId, mode))
                },
                onSettingsClick = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }
        composable(Routes.EVENT_DETAIL) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getString("eventId")?.toLongOrNull() ?: return@composable
            val mode = backStackEntry.arguments?.getString("mode") ?: "record"
            EventDetailScreen(
                eventId = eventId,
                initialMode = mode,
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                repository = repository,
                showLogout = !auth.isFake,
                onBack = { navController.popBackStack() },
                onLogout = {
                    auth.logout()
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.EVENT_LIST) { inclusive = true }
                    }
                }
            )
        }
    }
}
