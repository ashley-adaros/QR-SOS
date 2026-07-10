package com.sosmoto.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sosmoto.app.data.EmergencyProfileRepository
import com.sosmoto.app.ui.screens.AuthScreen
import com.sosmoto.app.ui.screens.HomeScreen

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    val repository = remember { EmergencyProfileRepository() }

    // Firebase Auth ya deja la sesión guardada en el dispositivo; el bug era
    // que esta pantalla siempre arrancaba en "auth" sin revisarlo primero.
    val uidPersistido = remember { repository.currentUserId }
    val startDestination = if (uidPersistido != null) "home/$uidPersistido" else "auth"

    NavHost(navController = navController, startDestination = startDestination) {
        composable("auth") {
            AuthScreen(
                repository = repository,
                onAuthenticated = { uid ->
                    navController.navigate("home/$uid") { popUpTo("auth") { inclusive = true } }
                }
            )
        }
        composable(
            route = "home/{uid}",
            arguments = listOf(navArgument("uid") { type = NavType.StringType })
        ) { backStackEntry ->
            val uid = backStackEntry.arguments?.getString("uid").orEmpty()
            HomeScreen(
                uid = uid,
                repository = repository,
                onSignOut = {
                    navController.navigate("auth") { popUpTo(0) }
                }
            )
        }
    }
}
