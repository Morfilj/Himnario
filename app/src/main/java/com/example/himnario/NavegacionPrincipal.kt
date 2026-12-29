package com.example.himnario

import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

@Composable
fun NavegacionPrincipal(
    modifier: Modifier = Modifier,
    pendingSetlistUri: Uri? = null,
    onSetlistUriConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val view = LocalView.current
    val application = context.applicationContext as HimnarioApp
    val setlistViewModel: SetlistViewModel = viewModel(
        factory = SetlistViewModelFactory(
            application.database.setlistDao(),
            application.database.himnoDao()
        )
    )
    val backStackEntry by navController.currentBackStackEntryAsState()
    val rutaActual = backStackEntry?.destination?.route

    // Seguro global: fuera de Detalle o Presentación, siempre mostrar las barras del sistema
    LaunchedEffect(rutaActual, view) {
        val enPantallaLector = rutaActual == Destinos.PANTALLA_DETALLE ||
            rutaActual == Destinos.PANTALLA_PRESENTACION
        if (!enPantallaLector) {
            context.findActivity()?.window?.let { window ->
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Abrir automáticamente archivos .himlist compartidos por WhatsApp o Files
    LaunchedEffect(pendingSetlistUri) {
        val uri = pendingSetlistUri ?: return@LaunchedEffect
        onSetlistUriConsumed()
        SetlistIoUtils.readFromUri(context, uri)
            .onSuccess { data ->
                setlistViewModel.importarLista(data) { listaId, importadas, faltantes ->
                    val resumen = if (faltantes.isEmpty()) {
                        "Lista \"${data.nombre}\" importada ($importadas canciones)"
                    } else {
                        val preview = faltantes.take(2).joinToString(", ")
                        "Lista \"${data.nombre}\": $importadas cargadas, ${faltantes.size} no encontradas ($preview). Actualiza tu himnario."
                    }
                    Toast.makeText(context, resumen, Toast.LENGTH_LONG).show()
                    navController.navigate(Destinos.detalleLista(listaId))
                }
            }
            .onFailure {
                Toast.makeText(
                    context,
                    "No se pudo leer el archivo .himlist",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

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
                },
                onListasClick = {
                    navController.navigate(Destinos.PANTALLA_LISTAS)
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

        composable(Destinos.PANTALLA_LISTAS) {
            ListasScreen(
                onNavigateBack = { navController.popBackStack() },
                onOpenLista = { listaId ->
                    navController.navigate(Destinos.detalleLista(listaId))
                }
            )
        }

        composable(
            route = Destinos.PANTALLA_DETALLE_LISTA,
            arguments = listOf(navArgument(Destinos.ARG_LISTA_ID) { type = NavType.IntType })
        ) { backStackEntry ->
            val listaId = backStackEntry.arguments?.getInt(Destinos.ARG_LISTA_ID) ?: 0
            DetalleListaScreen(
                listaId = listaId,
                onNavigateBack = { navController.popBackStack() },
                onPresentar = { id ->
                    navController.navigate(Destinos.presentacion(id))
                }
            )
        }

        composable(
            route = Destinos.PANTALLA_PRESENTACION,
            arguments = listOf(navArgument(Destinos.ARG_LISTA_ID) { type = NavType.IntType })
        ) { backStackEntry ->
            val listaId = backStackEntry.arguments?.getInt(Destinos.ARG_LISTA_ID) ?: 0
            PresentacionScreen(
                listaId = listaId,
                onNavigateBack = { navController.popBackStack() },
                onEditClick = { himnoId ->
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
