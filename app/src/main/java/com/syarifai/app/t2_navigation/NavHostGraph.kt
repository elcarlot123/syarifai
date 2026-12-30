package com.syarifai.app.t2_navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.syarifai.app.t3_feature.chat.ChatScreen
import com.syarifai.app.t3_feature.settings.SettingsScreen

@Composable
fun NavHostGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = AppRoute.Chat(),
        modifier = modifier
    ) {
        composable<AppRoute.Chat> { backStackEntry ->
            val route = backStackEntry.toRoute<AppRoute.Chat>()
            ChatScreen(
                sessionId = route.sessionId,
                isTemporary = route.temporary,
                onNavigateToSettings = {
                    navController.navigate(AppRoute.Settings) {
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<AppRoute.Settings> {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
