package com.example.himnario

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

/**
 * Configuración del flavor `publico`: app liviana de solo lectura.
 * Ninguna pantalla de edición, borrado o importación se compila en este APK.
 */
object FlavorConfig {
    const val IS_ADMIN = false
}

fun NavGraphBuilder.registrarRutasAdmin(navController: NavController) {
    // Intencionalmente vacío en la versión pública.
}
