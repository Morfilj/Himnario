package com.example.himnario

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

/**
 * Configuración del flavor `admin`: app de autor con herramientas de edición,
 * Mover acordes, importación/exportación y borrado.
 */
object FlavorConfig {
    const val IS_ADMIN = true
}

fun NavGraphBuilder.registrarRutasAdmin(navController: NavController) {
    composable(Destinos.PANTALLA_AGREGAR) {
        AgregarHimnoScreen(onNavigateBack = { navController.popBackStack() })
    }

    composable(
        route = Destinos.PANTALLA_EDITAR,
        arguments = listOf(navArgument(Destinos.ARG_HIMNO_ID) { type = NavType.IntType })
    ) { backStackEntry ->
        val himnoId = backStackEntry.arguments?.getInt(Destinos.ARG_HIMNO_ID) ?: 0
        EditarHimnoScreen(
            himnoId = himnoId,
            onNavigateBack = { navController.popBackStack() }
        )
    }
}
