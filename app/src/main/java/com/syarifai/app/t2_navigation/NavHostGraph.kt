package com.syarifai.app.t2_navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute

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
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Syarif Ai Chat (session=${route.sessionId ?: "new"}, temp=${route.temporary})")
            }
        }

        composable<AppRoute.Settings> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "Syarif Ai Admin Settings")
            }
        }
    }
}