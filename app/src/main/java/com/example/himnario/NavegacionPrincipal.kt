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
            SplashScreen(onNavigateToBuscador = {
                navController.navigate(Destinos.PANTALLA_BUSCADOR)
            })
        }

        composable(Destinos.PANTALLA_BUSCADOR) {
            BuscadorScreen(
                onHimnoClick = { himnoId ->
                    navController.navigate(Destinos.detalle(himnoId))
                },
                onAddClick = {
                    if (FlavorConfig.IS_ADMIN) {
                        navController.navigate(Destinos.PANTALLA_AGREGAR)
                    }
                }
            )
        }

        composable(
            route = Destinos.PANTALLA_DETALLE,
            arguments = listOf(navArgument(Destinos.ARG_HIMNO_ID) { type = NavType.IntType })
        ) { backStackEntry ->
            val himnoId = backStackEntry.arguments?.getInt(Destinos.ARG_HIMNO_ID) ?: 0
            DetalleHimnoScreen(
                himnoId = himnoId,
                onNavigateBack = { navController.popBackStack() },
                onEditClick = {
                    if (FlavorConfig.IS_ADMIN) {
                        navController.navigate(Destinos.editar(himnoId))
                    }
                }
            )
        }

        // Rutas exclusivas del flavor `admin` (en `publico` es un método vacío)
        registrarRutasAdmin(navController)
    }
}
