package com.example.himnario

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListasScreen(
    onNavigateBack: () -> Unit,
    onOpenLista: (Int) -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as HimnarioApp
    val viewModel: SetlistViewModel = viewModel(
        factory = SetlistViewModelFactory(
            application.database.setlistDao(),
            application.database.himnoDao()
        )
    )

    val listas by viewModel.listas.collectAsState()
    val conteos by viewModel.conteoPorLista.collectAsState()

    var mostrarCrear by remember { mutableStateOf(false) }
    var nuevoNombre by remember { mutableStateOf("") }
    var listaAEliminar by remember { mutableStateOf<ListaCulto?>(null) }

    val importListaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        SetlistIoUtils.readFromUri(context, uri)
            .onSuccess { data ->
                viewModel.importarLista(data) { listaId, importadas, faltantes ->
                    val resumen = if (faltantes.isEmpty()) {
                        "Lista \"${data.nombre}\" importada ($importadas canciones)"
                    } else {
                        "Lista \"${data.nombre}\": $importadas cargadas, ${faltantes.size} no encontradas."
                    }
                    Toast.makeText(context, resumen, Toast.LENGTH_LONG).show()
                    onOpenLista(listaId)
                }
            }
            .onFailure {
                Toast.makeText(context, "No se pudo importar el archivo .himlist", Toast.LENGTH_LONG).show()
            }
    }

    if (mostrarCrear) {
        AlertDialog(
            onDismissRequest = {
                mostrarCrear = false
                nuevoNombre = ""
            },
            title = { Text("Nueva lista del día") },
            text = {
                OutlinedTextField(
                    value = nuevoNombre,
                    onValueChange = { nuevoNombre = it },
                    label = { Text("Ej: Domingo, Culto de jóvenes, Ensayo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = nuevoNombre.isNotBlank(),
                    onClick = {
                        val nombre = nuevoNombre.trim()
                        mostrarCrear = false
                        nuevoNombre = ""
                        viewModel.crearLista(nombre) { nuevoId ->
                            onOpenLista(nuevoId)
                        }
                    }
                ) { Text("Crear") }
            },
            dismissButton = {
                TextButton(onClick = {
                    mostrarCrear = false
                    nuevoNombre = ""
                }) { Text("Cancelar") }
            }
        )
    }

    if (listaAEliminar != null) {
        val lista = listaAEliminar!!
        AlertDialog(
            onDismissRequest = { listaAEliminar = null },
            title = { Text("Eliminar lista") },
            text = { Text("¿Eliminar \"${lista.nombre}\"? (Los himnos no se borrarán).") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.eliminarLista(lista)
                    listaAEliminar = null
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { listaAEliminar = null }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Listas del Día") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { importListaLauncher.launch(arrayOf("*/*")) }) {
                        Icon(
                            imageVector = Icons.Default.FileUpload,
                            contentDescription = "Importar archivo .himlist"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { mostrarCrear = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Nueva lista")
            }
        }
    ) { paddingValues ->
        if (listas.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aún no tienes listas.\nToca + para armar las canciones de un culto o ensayo.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(listas, key = { it.id }) { lista ->
                    val cantidad = conteos[lista.id] ?: 0
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenLista(lista.id) },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lista.nombre,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (cantidad == 1) "1 himno" else "$cantidad himnos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { listaAEliminar = lista }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Eliminar lista",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleListaScreen(
    listaId: Int,
    onNavigateBack: () -> Unit,
    onPresentar: (Int) -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as HimnarioApp
    val viewModel: SetlistViewModel = viewModel(
        factory = SetlistViewModelFactory(
            application.database.setlistDao(),
            application.database.himnoDao()
        )
    )

    val lista by viewModel.obtenerListaPorId(listaId).collectAsState(initial = null)
    val items by viewModel.obtenerItemsPresentacion(listaId).collectAsState(initial = emptyList())
    val todosLosHimnos by viewModel.todosLosHimnos.collectAsState()

    var mostrarSelector by remember { mutableStateOf(false) }
    var filtroSelector by remember { mutableStateOf("") }

    fun compartirPorWhatsApp() {
        val titulo = lista?.nombre ?: "Lista del Día"
        val texto = buildString {
            appendLine("Lista: $titulo")
            appendLine()
            items.forEachIndexed { idx, item ->
                val usarBemoles = ChordUtils.prefersFlats(item.himno.tono)
                val tono = if (item.himno.tono.isNotBlank()) {
                    ChordUtils.transposeChord(item.himno.tono, item.semitonosOffset, usarBemoles)
                } else ""
                val sufijoTono = if (tono.isNotBlank()) " ($tono)" else ""
                appendLine("${idx + 1}. ${item.himno.etiquetaLista()}$sufijoTono")
            }
        }.trim()

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, texto)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Compartir lista"))
    }

    if (mostrarSelector) {
        val filtrados = remember(todosLosHimnos, filtroSelector) {
            val q = filtroSelector.trim().lowercase()
            if (q.isEmpty()) todosLosHimnos
            else todosLosHimnos.filter {
                (it.numero > 0 && it.numero.toString().contains(q)) || it.titulo.lowercase().contains(q)
            }
        }
        AlertDialog(
            onDismissRequest = {
                mostrarSelector = false
                filtroSelector = ""
            },
            title = { Text("Agregar a la lista") },
            text = {
                Column {
                    OutlinedTextField(
                        value = filtroSelector,
                        onValueChange = { filtroSelector = it },
                        placeholder = { Text("Buscar número o título...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(filtrados, key = { it.id }) { himno ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.agregarHimno(listaId, himno.id)
                                        mostrarSelector = false
                                        filtroSelector = ""
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = himno.etiquetaLista(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (himno.tono.isNotBlank()) {
                                    Text(
                                        text = himno.tono,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    mostrarSelector = false
                    filtroSelector = ""
                }) { Text("Cerrar") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(lista?.nombre ?: "Lista", maxLines = 1) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    if (items.isNotEmpty()) {
                        var mostrarMenuCompartir by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { mostrarMenuCompartir = true }) {
                                Icon(Icons.Default.Share, contentDescription = "Compartir lista")
                            }
                            DropdownMenu(
                                expanded = mostrarMenuCompartir,
                                onDismissRequest = { mostrarMenuCompartir = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Texto para WhatsApp") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Share, contentDescription = null)
                                    },
                                    onClick = {
                                        mostrarMenuCompartir = false
                                        compartirPorWhatsApp()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Archivo .himlist (abrir en Himnario)") },
                                    leadingIcon = {
                                        Icon(Icons.Default.Description, contentDescription = null)
                                    },
                                    onClick = {
                                        mostrarMenuCompartir = false
                                        val listaActual = lista ?: ListaCulto(id = listaId, nombre = "Lista del Día")
                                        SetlistIoUtils.shareSetlistFile(context, listaActual, items)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = { mostrarSelector = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Agregar himno")
                    }
                }
            )
        },
        bottomBar = {
            if (items.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { mostrarSelector = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Agregar")
                    }
                    Button(
                        onClick = { onPresentar(listaId) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Presentar")
                    }
                }
            }
        }
    ) { paddingValues ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Esta lista está vacía.\nAgrega los himnos que van a cantar hoy.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { mostrarSelector = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Agregar himno")
                    }
                }
            }
        } else {
            val haptic = LocalHapticFeedback.current
            val lazyListState = rememberLazyListState()
            var itemsLocal by remember { mutableStateOf(items) }
            var draggedItemId by remember { mutableStateOf<Int?>(null) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }
            var itemEditandoTono by remember { mutableStateOf<ItemPresentacion?>(null) }

            LaunchedEffect(items, draggedItemId) {
                if (draggedItemId == null) {
                    itemsLocal = items
                }
            }

            // Diálogo para editar el tono del himno en esta lista
            itemEditandoTono?.let { seleccionado ->
                val actual = itemsLocal.find { it.itemId == seleccionado.itemId } ?: seleccionado
                val usarBemoles = remember(actual.himno.tono) {
                    ChordUtils.prefersFlats(actual.himno.tono)
                }
                val tonoOriginal = actual.himno.tono
                val tonoFinal = remember(tonoOriginal, actual.semitonosOffset, usarBemoles) {
                    if (tonoOriginal.isBlank()) ""
                    else ChordUtils.transposeChord(tonoOriginal, actual.semitonosOffset, usarBemoles)
                }
                val etiquetaOffset = when {
                    actual.semitonosOffset > 0 -> "+${actual.semitonosOffset}"
                    actual.semitonosOffset < 0 -> "${actual.semitonosOffset}"
                    else -> "Original"
                }

                AlertDialog(
                    onDismissRequest = { itemEditandoTono = null },
                    title = {
                        Text(
                            text = actual.himno.etiquetaLista(),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Tono para hoy",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(onClick = {
                                    val nuevo = actual.semitonosOffset - 1
                                    viewModel.cambiarOffset(actual.itemId, nuevo)
                                    itemsLocal = itemsLocal.map {
                                        if (it.itemId == actual.itemId) it.copy(semitonosOffset = nuevo) else it
                                    }
                                }) {
                                    Text("-1", fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (tonoFinal.isNotBlank()) tonoFinal else etiquetaOffset,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (tonoFinal.isNotBlank()) {
                                        Text(
                                            text = etiquetaOffset,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                OutlinedButton(onClick = {
                                    val nuevo = actual.semitonosOffset + 1
                                    viewModel.cambiarOffset(actual.itemId, nuevo)
                                    itemsLocal = itemsLocal.map {
                                        if (it.itemId == actual.itemId) it.copy(semitonosOffset = nuevo) else it
                                    }
                                }) {
                                    Text("+1", fontWeight = FontWeight.Bold)
                                }
                            }
                            if (actual.semitonosOffset != 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(onClick = {
                                    viewModel.cambiarOffset(actual.itemId, 0)
                                    itemsLocal = itemsLocal.map {
                                        if (it.itemId == actual.itemId) it.copy(semitonosOffset = 0) else it
                                    }
                                }) {
                                    Text(
                                        if (tonoOriginal.isNotBlank()) "Restablecer a $tonoOriginal"
                                        else "Restablecer tono original"
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { itemEditandoTono = null }) {
                            Text("Listo")
                        }
                    }
                )
            }

            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .pointerInput(Unit) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { startOffset ->
                                val hit = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                    startOffset.y.toInt() in info.offset..(info.offset + info.size)
                                }
                                if (hit != null && hit.index in itemsLocal.indices) {
                                    draggedItemId = itemsLocal[hit.index].itemId
                                    dragOffsetY = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            },
                            onDrag = { change, dragAmount ->
                                val activeId = draggedItemId ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                dragOffsetY += dragAmount.y

                                val currentIndex = itemsLocal.indexOfFirst { it.itemId == activeId }
                                if (currentIndex == -1) return@detectDragGesturesAfterLongPress

                                val currentInfo = lazyListState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == activeId }
                                    ?: return@detectDragGesturesAfterLongPress

                                val currentCenter = currentInfo.offset + dragOffsetY + currentInfo.size / 2f

                                val targetIndex = when {
                                    dragOffsetY > 0f && currentIndex < itemsLocal.lastIndex -> {
                                        val nextInfo = lazyListState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == currentIndex + 1 }
                                        if (nextInfo != null && currentCenter > nextInfo.offset + nextInfo.size / 2f) {
                                            currentIndex + 1
                                        } else null
                                    }
                                    dragOffsetY < 0f && currentIndex > 0 -> {
                                        val prevInfo = lazyListState.layoutInfo.visibleItemsInfo
                                            .firstOrNull { it.index == currentIndex - 1 }
                                        if (prevInfo != null && currentCenter < prevInfo.offset + prevInfo.size / 2f) {
                                            currentIndex - 1
                                        } else null
                                    }
                                    else -> null
                                }

                                if (targetIndex != null) {
                                    val targetInfo = lazyListState.layoutInfo.visibleItemsInfo
                                        .firstOrNull { it.index == targetIndex }
                                    val mutable = itemsLocal.toMutableList()
                                    val moved = mutable.removeAt(currentIndex)
                                    mutable.add(targetIndex, moved)
                                    itemsLocal = mutable
                                    if (targetInfo != null) {
                                        dragOffsetY += currentInfo.offset - targetInfo.offset
                                    }
                                }
                            },
                            onDragEnd = {
                                if (draggedItemId != null) {
                                    viewModel.guardarOrden(itemsLocal)
                                }
                                draggedItemId = null
                                dragOffsetY = 0f
                            },
                            onDragCancel = {
                                if (draggedItemId != null) {
                                    viewModel.guardarOrden(itemsLocal)
                                }
                                draggedItemId = null
                                dragOffsetY = 0f
                            }
                        )
                    },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(itemsLocal, key = { _, item -> item.itemId }) { index, item ->
                    val isDragging = draggedItemId == item.itemId
                    val usarBemoles = remember(item.himno.tono) {
                        ChordUtils.prefersFlats(item.himno.tono)
                    }
                    val tonoFinal = remember(item.himno.tono, item.semitonosOffset, usarBemoles) {
                        if (item.himno.tono.isBlank()) ""
                        else ChordUtils.transposeChord(item.himno.tono, item.semitonosOffset, usarBemoles)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            },
                        border = if (isDragging) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else null,
                        elevation = CardDefaults.cardElevation(
                            defaultElevation = if (isDragging) 8.dp else 1.dp
                        ),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 8.dp, top = 7.dp, bottom = 7.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.DragHandle,
                                contentDescription = "Mantén presionado para mover",
                                tint = if (isDragging) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                },
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(end = 2.dp)
                            )
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.himno.etiquetaLista(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtituloTono = when {
                                    tonoFinal.isNotBlank() && item.semitonosOffset != 0 -> "Tono: $tonoFinal (${if (item.semitonosOffset > 0) "+" else ""}${item.semitonosOffset})"
                                    tonoFinal.isNotBlank() -> "Tono: $tonoFinal"
                                    item.semitonosOffset != 0 -> "Ajuste: ${if (item.semitonosOffset > 0) "+" else ""}${item.semitonosOffset}"
                                    else -> ""
                                }
                                if (subtituloTono.isNotEmpty()) {
                                    Text(
                                        text = subtituloTono,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.semitonosOffset != 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            IconButton(
                                onClick = { itemEditandoTono = item },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Editar tono",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = { viewModel.quitarItem(item.itemId) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Quitar",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
