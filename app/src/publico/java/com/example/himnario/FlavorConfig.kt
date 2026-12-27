package com.example.himnario

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

/**
 * Configuración del flavor `publico`: app liviana de solo lectura.
 * Ninguna pantalla de edición, borrado, importación o publicación se compila en este APK.
 */
object FlavorConfig {
    const val IS_ADMIN = false
}

fun NavGraphBuilder.registrarRutasAdmin(navController: NavController) {
    // Intencionalmente vacío en la versión pública.
}

@Composable
fun AdminPublishDialog(
    visible: Boolean,
    himnos: List<Himno>,
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    // Intencionalmente vacío en la versión pública.
}
