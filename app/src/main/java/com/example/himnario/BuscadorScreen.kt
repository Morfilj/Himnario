package com.example.himnario

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BuscadorScreen(
    onHimnoClick: (Int) -> Unit,
    onAddClick: () -> Unit,
    onListasClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val application = context.applicationContext as HimnarioApp
    val viewModel: HimnarioViewModel = viewModel(
        factory = HimnarioViewModelFactory(application.database.himnoDao())
    )

    val textoBusqueda by viewModel.textoBusqueda.collectAsState()
    val soloFavoritos by viewModel.soloFavoritos.collectAsState()
    val soloPendientes by viewModel.soloPendientes.collectAsState()
    val filtroTipo by viewModel.filtroTipo.collectAsState()
    val himnos by viewModel.himnos.collectAsState()
    val todosLosHimnos by viewModel.todosLosHimnos.collectAsState()

    var himnoAEliminar by remember { mutableStateOf<Himno?>(null) }
    var mostrarMenu by remember { mutableStateOf(false) }
    var confirmarEliminarTodos by remember { mutableStateOf(false) }
    var mostrarDialogoPublicar by remember { mutableStateOf(false) }
    var actualizacionApp by remember { mutableStateOf<AppUpdateInfo?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    AppUpdateDialog(
        updateInfo = actualizacionApp,
        onDismiss = { actualizacionApp = null }
    )

    AdminPublishDialog(
        visible = mostrarDialogoPublicar,
        himnos = todosLosHimnos,
        onDismiss = { mostrarDialogoPublicar = false },
        onResult = { mensaje ->
            scope.launch {
                snackbarHostState.showSnackbar(mensaje)
            }
        }
    )

    // Comprobación automática y silenciosa al abrir (catálogo de himnos + nueva versión de la app)
    LaunchedEffect(Unit) {
        when (val res = CatalogSyncManager.syncIfNeeded(context, application.database.himnoDao())) {
            is SyncResult.Updated -> {
                val detalles = buildList {
                    if (res.added > 0) add("${res.added} nuevos")
                    if (res.updated > 0) add("${res.updated} actualizados")
                }.joinToString(", ")
                snackbarHostState.showSnackbar("Himnario actualizado (v${res.version}): $detalles")
            }
            else -> Unit
        }
        AppUpdateManager.checkForUpdate(context)?.let { info ->
            actualizacionApp = info
        }
    }

    fun buscarActualizaciones() {
        scope.launch {
            launch { snackbarHostState.showSnackbar("Buscando actualizaciones...") }
            val nuevaApp = AppUpdateManager.checkForUpdate(context)
            if (nuevaApp != null) {
                actualizacionApp = nuevaApp
            }
            val mensaje = when (
                val res = CatalogSyncManager.syncIfNeeded(
                    context = context,
                    dao = application.database.himnoDao(),
                    forceDownload = false
                )
            ) {
                is SyncResult.Updated -> {
                    val detalles = buildList {
                        if (res.added > 0) add("${res.added} nuevos")
                        if (res.updated > 0) add("${res.updated} actualizados")
                    }.joinToString(", ")
                    "Himnario actualizado (v${res.version}): $detalles"
                }
                is SyncResult.UpToDate -> {
                    if (nuevaApp != null) {
                        "Nueva versión de la app disponible (v${nuevaApp.versionName})."
                    } else {
                        "Ya tienes la última versión (v${res.version})."
                    }
                }
                is SyncResult.Error -> res.message
            }
            snackbarHostState.showSnackbar(mensaje)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val resultado = withContext(Dispatchers.IO) {
                leerEImportarArchivo(
                    context = context,
                    uri = uri,
                    siguienteNumero = (himnos.maxOfOrNull { it.numero } ?: 0) + 1
                )
            }
            if (resultado.isSuccess) {
                val importados = resultado.getOrDefault(emptyList())
                if (importados.isEmpty()) {
                    snackbarHostState.showSnackbar("El archivo no contiene himnos válidos.")
                } else {
                    viewModel.importarSinDuplicados(importados) { agregados, omitidos ->
                        scope.launch {
                            val msg = when {
                                agregados == 0 ->
                                    "Todos los himnos ya existían ($omitidos omitidos)."
                                agregados == 1 && omitidos == 0 ->
                                    "Se importó \"${importados.first().titulo}\"."
                                omitidos == 0 ->
                                    "Se importaron $agregados himnos."
                                else ->
                                    "Se importaron $agregados himnos ($omitidos ya existían)."
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                }
            } else {
                snackbarHostState.showSnackbar("No se pudo leer el archivo.")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val json = HimnoIoUtils.exportToJson(himnos)
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.bufferedWriter().use { it.write(json) }
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            }
            snackbarHostState.showSnackbar(
                if (ok) "Backup exportado (${himnos.size} himnos)."
                else "No se pudo exportar el archivo."
            )
        }
    }

    if (confirmarEliminarTodos) {
        AlertDialog(
            onDismissRequest = { confirmarEliminarTodos = false },
            title = { Text("Eliminar todos los himnos") },
            text = { Text("¿Seguro que quieres dejar el himnario en cero? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarEliminarTodos = false
                    viewModel.eliminarTodos {
                        scope.launch {
                            snackbarHostState.showSnackbar("Se eliminaron todos los himnos.")
                        }
                    }
                }) { Text("Eliminar todos", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarEliminarTodos = false }) { Text("Cancelar") }
            }
        )
    }

    if (himnoAEliminar != null) {
        val himno = himnoAEliminar!!
        AlertDialog(
            onDismissRequest = { himnoAEliminar = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Estás seguro de que quieres eliminar el himno \"${himno.titulo}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.eliminarHimno(himno)
                    himnoAEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { himnoAEliminar = null }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextField(
                        value = textoBusqueda,
                        onValueChange = viewModel::onTextoBusquedaCambiado,
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                text = "Buscar himno o canción...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (textoBusqueda.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onTextoBusquedaCambiado("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpiar búsqueda"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        )
                    )

                    Box {
                        IconButton(onClick = { mostrarMenu = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Opciones de himnario"
                            )
                        }
                        DropdownMenu(
                            expanded = mostrarMenu,
                            onDismissRequest = { mostrarMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Buscar actualizaciones") },
                                leadingIcon = {
                                    Icon(Icons.Default.Sync, contentDescription = null)
                                },
                                onClick = {
                                    mostrarMenu = false
                                    buscarActualizaciones()
                                }
                            )
                            if (FlavorConfig.IS_ADMIN) {
                                DropdownMenuItem(
                                    text = { Text("Publicar en GitHub") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.CloudUpload,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    enabled = himnos.isNotEmpty(),
                                    onClick = {
                                        mostrarMenu = false
                                        mostrarDialogoPublicar = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Importar JSON / ChordPro") },
                                    leadingIcon = {
                                        Icon(Icons.Default.FileUpload, contentDescription = null)
                                    },
                                    onClick = {
                                        mostrarMenu = false
                                        importLauncher.launch(arrayOf("*/*"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Exportar backup JSON") },
                                    leadingIcon = {
                                        Icon(Icons.Default.FileDownload, contentDescription = null)
                                    },
                                    enabled = himnos.isNotEmpty(),
                                    onClick = {
                                        mostrarMenu = false
                                        exportLauncher.launch("himnario_backup.json")
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Eliminar todos los himnos") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    enabled = himnos.isNotEmpty(),
                                    onClick = {
                                        mostrarMenu = false
                                        confirmarEliminarTodos = true
                                    }
                                )
                            }
                            val versionActual = remember(context) {
                                runCatching { AppUpdateManager.getCurrentVersionName(context) }
                                    .getOrDefault("?")
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Versión v$versionActual",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                enabled = false,
                                onClick = {}
                            )
                        }
                    }
                }

                // Filtros rápidos: Todos / Himnos / Canciones / Favoritos / Listas / Pendientes (solo Admin)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !soloFavoritos && !soloPendientes && filtroTipo == FiltroTipo.TODOS,
                        onClick = {
                            viewModel.onSoloFavoritosCambiado(false)
                            viewModel.onSoloPendientesCambiado(false)
                            viewModel.onFiltroTipoCambiado(FiltroTipo.TODOS)
                        },
                        label = { Text("Todos") }
                    )
                    FilterChip(
                        selected = filtroTipo == FiltroTipo.HIMNOS,
                        onClick = {
                            viewModel.onFiltroTipoCambiado(
                                if (filtroTipo == FiltroTipo.HIMNOS) FiltroTipo.TODOS else FiltroTipo.HIMNOS
                            )
                        },
                        label = { Text("Himnos") }
                    )
                    FilterChip(
                        selected = filtroTipo == FiltroTipo.CANCIONES,
                        onClick = {
                            viewModel.onFiltroTipoCambiado(
                                if (filtroTipo == FiltroTipo.CANCIONES) FiltroTipo.TODOS else FiltroTipo.CANCIONES
                            )
                        },
                        label = { Text("Canciones") }
                    )
                    FilterChip(
                        selected = soloFavoritos,
                        onClick = { viewModel.onSoloFavoritosCambiado(!soloFavoritos) },
                        label = { Text("Favoritos") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (soloFavoritos) Icons.Default.Star else Icons.Outlined.StarBorder,
                                contentDescription = null
                            )
                        }
                    )
                    FilterChip(
                        selected = false,
                        onClick = onListasClick,
                        label = { Text("Listas") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                    if (FlavorConfig.IS_ADMIN) {
                        FilterChip(
                            selected = soloPendientes,
                            onClick = { viewModel.onSoloPendientesCambiado(!soloPendientes) },
                            label = { Text("Pendientes") },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (soloPendientes) {
                                        Icons.Outlined.CheckCircle
                                    } else {
                                        Icons.Default.CheckCircle
                                    },
                                    contentDescription = null,
                                    tint = if (soloPendientes) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color(0xFF4CAF50)
                                    }
                                )
                            }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (FlavorConfig.IS_ADMIN) {
                FloatingActionButton(
                    onClick = onAddClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Agregar Himno")
                }
            }
        }
    ) { paddingValues ->
        if (himnos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when {
                        soloPendientes && textoBusqueda.isBlank() ->
                            "¡Todo listo! No tienes himnos pendientes por revisar."
                        soloFavoritos && textoBusqueda.isBlank() ->
                            "Todavía no tienes himnos favoritos. Toca la estrella ☆ en cualquier himno."
                        textoBusqueda.isNotBlank() ->
                            "No se encontraron himnos para \"$textoBusqueda\"."
                        FlavorConfig.IS_ADMIN ->
                            "Aún no hay himnos. Toca + para agregar uno o importa un archivo desde el menú ⋮."
                        else ->
                            "Aún no hay himnos. Conéctate a internet y toca ⋮ → Buscar actualizaciones."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(himnos, key = { it.id }) { himno ->
                    HimnoCard(
                        himno = himno,
                        onClick = { onHimnoClick(himno.id) },
                        onLongClick = {
                            if (FlavorConfig.IS_ADMIN) {
                                himnoAEliminar = himno
                            }
                        },
                        onToggleFavorito = { viewModel.toggleFavorito(himno) },
                        onToggleRevisado = {
                            if (FlavorConfig.IS_ADMIN) {
                                viewModel.toggleRevisado(himno)
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun leerEImportarArchivo(
    context: Context,
    uri: Uri,
    siguienteNumero: Int
): Result<List<Himno>> {
    return runCatching {
        val fileName = obtenerNombreArchivo(context, uri)
        val contenido = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader().use { it.readText() }
        } ?: error("No se pudo abrir el archivo")

        val isJsonByExtension = fileName.endsWith(".json", ignoreCase = true)
        val trimmed = contenido.trim()

        if (isJsonByExtension || trimmed.startsWith("[")) {
            HimnoIoUtils.parseJson(contenido)
        } else {
            val jsonTry = if (trimmed.startsWith("{")) {
                runCatching { HimnoIoUtils.parseJson(contenido) }.getOrNull()
            } else null

            if (!jsonTry.isNullOrEmpty()) {
                jsonTry
            } else {
                val tituloBase = fileName.substringBeforeLast(".").ifBlank { "Himno importado" }
                val himno = HimnoIoUtils.parseChordPro(
                    content = contenido,
                    fallbackTitle = tituloBase,
                    fallbackNumber = siguienteNumero
                )
                if (himno.letraConAcordes.isBlank()) emptyList() else listOf(himno)
            }
        }
    }
}

private fun obtenerNombreArchivo(context: Context, uri: Uri): String {
    return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
    } ?: ""
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HimnoCard(
    himno: Himno,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorito: () -> Unit,
    onToggleRevisado: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 7.dp, bottom = 7.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 10.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = himno.etiquetaLista(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val subtitulo = buildList {
                    if (himno.esCancion()) add("Canción")
                    if (himno.tono.isNotBlank()) add("Tono: ${himno.tono}")
                }.joinToString("  •  ")
                if (subtitulo.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = subtitulo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (FlavorConfig.IS_ADMIN) {
                IconButton(onClick = onToggleRevisado) {
                    Icon(
                        imageVector = if (himno.revisado) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Outlined.CheckCircle
                        },
                        contentDescription = if (himno.revisado) {
                            "Marcar como pendiente"
                        } else {
                            "Marcar como listo"
                        },
                        tint = if (himno.revisado) {
                            Color(0xFF4CAF50)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        }
                    )
                }
            }
            IconButton(onClick = onToggleFavorito) {
                Icon(
                    imageVector = if (himno.esFavorito) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (himno.esFavorito) "Quitar de favoritos" else "Agregar a favoritos",
                    tint = if (himno.esFavorito) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
