package com.example.himnario

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

private data class SelectedChord(
    val lineIndex: Int,
    val chordIndex: Int
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditarHimnoScreen(himnoId: Int, onNavigateBack: () -> Unit) {
    val application = LocalContext.current.applicationContext as HimnarioApp
    val viewModel: HimnarioViewModel = viewModel(
        factory = HimnarioViewModelFactory(application.database.himnoDao())
    )

    val himno by viewModel.obtenerHimnoPorId(himnoId).collectAsState(initial = null)

    var numero by remember { mutableStateOf("") }
    var titulo by remember { mutableStateOf("") }
    var letraConAcordes by remember { mutableStateOf("") }
    var tono by remember { mutableStateOf("") }
    var inicializado by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }

    var modoMoverAcordes by remember { mutableStateOf(false) }
    var acordeSeleccionado by remember { mutableStateOf<SelectedChord?>(null) }

    LaunchedEffect(himno?.id) {
        if (!inicializado && himno != null) {
            numero = himno!!.numero.toString()
            titulo = himno!!.titulo
            letraConAcordes = himno!!.letraConAcordes
            tono = himno!!.tono
            inicializado = true
        }
    }

    val numeroInt = numero.trim().toIntOrNull()
    val numeroValido = numeroInt != null && numeroInt > 0
    val formularioValido = numeroValido && titulo.isNotBlank() && letraConAcordes.isNotBlank()

    fun guardarCambios() {
        val himnoActual = himno ?: return
        if (!formularioValido || guardando) return
        guardando = true
        val himnoActualizado = himnoActual.copy(
            numero = numeroInt!!,
            titulo = titulo.trim(),
            letraConAcordes = letraConAcordes,
            tono = tono.trim()
        )
        viewModel.actualizarHimno(himnoActualizado, onComplete = onNavigateBack)
    }

    fun moverAcorde(delta: Int) {
        val sel = acordeSeleccionado ?: return
        val lineas = letraConAcordes.lines().toMutableList()
        if (sel.lineIndex !in lineas.indices) return
        lineas[sel.lineIndex] = ChordUtils.moveChordInLine(lineas[sel.lineIndex], sel.chordIndex, delta)
        letraConAcordes = lineas.joinToString("\n")
    }

    fun eliminarAcordeSeleccionado() {
        val sel = acordeSeleccionado ?: return
        val lineas = letraConAcordes.lines().toMutableList()
        if (sel.lineIndex !in lineas.indices) return
        lineas[sel.lineIndex] = ChordUtils.removeChordInLine(lineas[sel.lineIndex], sel.chordIndex)
        letraConAcordes = lineas.joinToString("\n")
        acordeSeleccionado = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Editar Himno") },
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
                }
            )
        },
        bottomBar = {
            if (himno != null && modoMoverAcordes) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        val sel = acordeSeleccionado
                        val acordeNombre = remember(sel, letraConAcordes) {
                            if (sel == null) null
                            else {
                                val line = letraConAcordes.lines().getOrNull(sel.lineIndex)
                                if (line == null) null
                                else ChordUtils.parsePlacedChords(line).second.getOrNull(sel.chordIndex)?.chord
                            }
                        }

                        if (sel != null && acordeNombre != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = acordeNombre,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                FilledTonalIconButton(onClick = { moverAcorde(-1) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Mover acorde a la izquierda"
                                    )
                                }

                                FilledTonalIconButton(onClick = { moverAcorde(+1) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Mover acorde a la derecha"
                                    )
                                }

                                IconButton(onClick = { eliminarAcordeSeleccionado() }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Borrar acorde",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                Button(
                                    onClick = { guardarCambios() },
                                    enabled = formularioValido && !guardando
                                ) {
                                    Text(if (guardando) "..." else "Guardar")
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Toca un acorde para moverlo",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = { guardarCambios() },
                                    enabled = formularioValido && !guardando
                                ) {
                                    Text(if (guardando) "Guardando..." else "Guardar")
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        val himnoActual = himno
        if (himnoActual == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Selector de modo: Texto / Mover acordes
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !modoMoverAcordes,
                        onClick = {
                            modoMoverAcordes = false
                            acordeSeleccionado = null
                        },
                        label = { Text("Texto") },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null)
                        }
                    )
                    FilterChip(
                        selected = modoMoverAcordes,
                        onClick = { modoMoverAcordes = true },
                        label = { Text("Mover acordes") },
                        leadingIcon = {
                            Icon(Icons.Default.OpenWith, contentDescription = null)
                        }
                    )
                }

                if (!modoMoverAcordes) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        OutlinedTextField(
                            value = numero,
                            onValueChange = { numero = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Número") },
                            isError = numero.isNotEmpty() && !numeroValido,
                            supportingText = if (numero.isNotEmpty() && !numeroValido) {
                                { Text("Ingresa un número mayor a 0") }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = titulo,
                            onValueChange = { titulo = it },
                            label = { Text("Título") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = tono,
                            onValueChange = { tono = it },
                            label = { Text("Tono (ej: G, C, Dm)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = letraConAcordes,
                            onValueChange = { letraConAcordes = it },
                            label = { Text("Letra con Acordes") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                        )
                        TextButton(
                            onClick = {
                                letraConAcordes = HimnoIoUtils.convertChordOverLyricToChordPro(letraConAcordes)
                            },
                            enabled = letraConAcordes.isNotBlank() && !letraConAcordes.contains("[")
                        ) {
                            Text("Convertir acordes de arriba a formato [Acorde]")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { guardarCambios() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = formularioValido && !guardando
                        ) {
                            Text(if (guardando) "Guardando..." else "Guardar Cambios")
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                } else {
                    val lineas = remember(letraConAcordes) { letraConAcordes.lines() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "Arrastra un acorde con el dedo (o tócalo y usa ← → abajo).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        lineas.forEachIndexed { lineIdx, line ->
                            if (line.isBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                            } else {
                                InteractiveChordLine(
                                    line = line,
                                    selectedChordIndex = if (acordeSeleccionado?.lineIndex == lineIdx) {
                                        acordeSeleccionado?.chordIndex
                                    } else null,
                                    onSelectChord = { chordIdx ->
                                        acordeSeleccionado = SelectedChord(lineIdx, chordIdx)
                                    },
                                    onMoveChord = { chordIdx, delta ->
                                        acordeSeleccionado = SelectedChord(lineIdx, chordIdx)
                                        val actuales = letraConAcordes.lines().toMutableList()
                                        if (lineIdx in actuales.indices) {
                                            actuales[lineIdx] = ChordUtils.moveChordInLine(
                                                actuales[lineIdx],
                                                chordIdx,
                                                delta
                                            )
                                            letraConAcordes = actuales.joinToString("\n")
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveChordLine(
    line: String,
    selectedChordIndex: Int?,
    onSelectChord: (Int) -> Unit,
    onMoveChord: (Int, Int) -> Unit
) {
    val wordChunks = remember(line) { ChordUtils.splitIntoWordChunks(line) }
    val hasAnyChord = wordChunks.any { it.chords.isNotEmpty() }
    val currentOnSelect by rememberUpdatedState(onSelectChord)
    val currentOnMove by rememberUpdatedState(onMoveChord)
    val stepPx = with(LocalDensity.current) { 9.dp.toPx() }

    if (!hasAnyChord) {
        Text(
            text = line,
            fontSize = 14.5.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onBackground,
            lineHeight = 20.sp
        )
        return
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Bottom
    ) {
        wordChunks.forEach { chunk ->
            Column {
                if (chunk.chords.isEmpty()) {
                    Text(
                        text = "",
                        fontSize = 14.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 20.sp
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var cursor = 0
                        chunk.chords.forEachIndexed { localIdx, placed ->
                            val globalIdx = chunk.startChordIndex + localIdx
                            val isSelected = selectedChordIndex == globalIdx
                            val spacesBefore = (placed.lyricIndex - cursor).coerceAtLeast(
                                if (localIdx > 0) 1 else 0
                            )
                            if (spacesBefore > 0) {
                                Text(
                                    text = " ".repeat(spacesBefore),
                                    fontSize = 14.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 20.sp
                                )
                                cursor += spacesBefore
                            }
                            var dragAccumPx by remember(globalIdx) { mutableFloatStateOf(0f) }
                            Text(
                                text = placed.chord,
                                fontSize = 14.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 20.sp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        }
                                    )
                                    .clickable { currentOnSelect(globalIdx) }
                                    .pointerInput(globalIdx, stepPx) {
                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                dragAccumPx = 0f
                                                currentOnSelect(globalIdx)
                                            },
                                            onDragEnd = { dragAccumPx = 0f },
                                            onDragCancel = { dragAccumPx = 0f },
                                            onHorizontalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragAccumPx += dragAmount
                                                val steps = (dragAccumPx / stepPx).toInt()
                                                if (steps != 0) {
                                                    dragAccumPx -= steps * stepPx
                                                    currentOnMove(globalIdx, steps)
                                                }
                                            }
                                        )
                                    }
                                    .padding(horizontal = 2.dp)
                            )
                            cursor += placed.chord.length
                        }
                    }
                }
                Text(
                    text = chunk.lyric,
                    fontSize = 14.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onBackground,
                    lineHeight = 20.sp,
                    softWrap = false
                )
            }
        }
    }
}
