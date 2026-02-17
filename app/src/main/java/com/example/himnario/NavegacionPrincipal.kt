package com.example.himnario

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

@Composable
fun NavegacionPrincipal(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    NavHost(
        modifier = modifier,
        navController = navController,
        startDestination = Destinos.PANTALLA_BIENVENIDA
    ) {
        composable(Destinos.PANTALLA_BIENVENIDA) {
            // --- COMENTARIO: Pantalla de inicio que ahora es interactiva ---
            SplashScreen(onNavigateToBuscador = {
                // --- COMENTARIO: Navega al buscador. Se ha quitado el popUpTo para permitir volver atrás ---
                navController.navigate(Destinos.PANTALLA_BUSCADOR)
            })
        }

        composable(Destinos.PANTALLA_BUSCADOR) {
            // --- COMENTARIO: Pantalla principal de búsqueda de himnos ---
            BuscadorScreen(
                onHimnoClick = { himnoId ->
                    navController.navigate(Destinos.detalle(himnoId))
                },
                onAddClick = { 
                    navController.navigate(Destinos.PANTALLA_AGREGAR)
                }
            )
        }

        composable(
            route = Destinos.PANTALLA_DETALLE,
            arguments = listOf(navArgument(Destinos.ARG_HIMNO_ID) { type = NavType.IntType })
        ) { backStackEntry ->
            // --- COMENTARIO: Pantalla que muestra los detalles de un solo himno ---
            val himnoId = backStackEntry.arguments?.getInt(Destinos.ARG_HIMNO_ID) ?: 0
            DetalleHimnoScreen(himnoId = himnoId)
        }

        composable(Destinos.PANTALLA_AGREGAR) {
            // --- COMENTARIO: Pantalla para añadir un nuevo himno a la base de datos ---
            AgregarHimnoScreen(onNavigateBack = { navController.popBackStack() })
        }
    }
}
