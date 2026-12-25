package com.example.himnario

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetalleHimnoScreen(
    himnoId: Int,
    onNavigateBack: () -> Unit,
    onEditClick: () -> Unit
) {
    val application = LocalContext.current.applicationContext as HimnarioApp
    val viewModel: HimnarioViewModel = viewModel(
        factory = HimnarioViewModelFactory(application.database.himnoDao())
    )

    val himno by viewModel.obtenerHimnoPorId(himnoId).collectAsState(initial = null)

    var semitonos by remember { mutableIntStateOf(0) }
    var mostrarAcordes by remember { mutableStateOf(true) }
    var tamanoFuente by remember { mutableFloatStateOf(18f) }
    var cargaFinalizada by remember { mutableStateOf(false) }

    LaunchedEffect(himnoId) {
        delay(300)
        cargaFinalizada = true
    }

    // Mantener la pantalla encendida mientras se lee un himno
    val view = LocalView.current
    DisposableEffect(view) {
        val anterior = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = anterior }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = himno?.let { "${it.numero}. ${it.titulo}" } ?: "Cargando...",
                        maxLines = 1
                    )
                },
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
                    val himnoActual = himno
                    if (himnoActual != null) {
                        IconButton(onClick = { viewModel.toggleFavorito(himnoActual) }) {
                            Icon(
                                imageVector = if (himnoActual.esFavorito) Icons.Default.Star else Icons.Outlined.StarBorder,
                                contentDescription = if (himnoActual.esFavorito) "Quitar de favoritos" else "Agregar a favoritos",
                                tint = if (himnoActual.esFavorito) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        IconButton(onClick = onEditClick) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar himno"
                            )
                        }
                    }
                }
            )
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
                if (cargaFinalizada) {
                    Text(
                        text = "No se encontró este himno.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    CircularProgressIndicator()
                }
            }
            return@Scaffold
        }

        val usarBemoles = remember(himnoActual.tono) { ChordUtils.prefersFlats(himnoActual.tono) }
        val tonoActual = remember(himnoActual.tono, semitonos, usarBemoles) {
            if (himnoActual.tono.isBlank()) {
                ""
            } else {
                ChordUtils.transposeChord(himnoActual.tono, semitonos, usarBemoles)
            }
        }
        val letraTranspuesta = remember(himnoActual.letraConAcordes, semitonos, usarBemoles) {
            ChordUtils.transposeLyrics(himnoActual.letraConAcordes, semitonos, usarBemoles)
        }
        val lineas = remember(letraTranspuesta) { letraTranspuesta.lines() }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Barra compacta de controles musicales
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    // Transpositor de tonos
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { semitonos -= 1 }) {
                            Text("-1", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (tonoActual.isNotBlank()) "Tono: $tonoActual" else "Tono: ${formatOffset(semitonos)}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (semitonos != 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .clickable(enabled = semitonos != 0) { semitonos = 0 }
                                .padding(horizontal = 4.dp)
                        )
                        TextButton(onClick = { semitonos += 1 }) {
                            Text("+1", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Mostrar / ocultar acordes
                    FilterChip(
                        selected = mostrarAcordes,
                        onClick = { mostrarAcordes = !mostrarAcordes },
                        label = { Text(if (mostrarAcordes) "Acordes" else "Solo letra") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (mostrarAcordes) Icons.Default.MusicNote else Icons.Default.MusicOff,
                                contentDescription = null
                            )
                        }
                    )

                    // Tamaño de fuente
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { tamanoFuente = (tamanoFuente - 2f).coerceAtLeast(13f) }
                        ) {
                            Text("A-")
                        }
                        TextButton(
                            onClick = { tamanoFuente = (tamanoFuente + 2f).coerceAtMost(30f) }
                        ) {
                            Text("A+")
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                lineas.forEach { linea ->
                    if (linea.isBlank()) {
                        Spacer(modifier = Modifier.height((tamanoFuente * 0.9f).dp))
                    } else {
                        ChordLine(
                            line = linea,
                            showChords = mostrarAcordes,
                            fontSizeSp = tamanoFuente
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChordLine(
    line: String,
    showChords: Boolean,
    fontSizeSp: Float
) {
    val segments = remember(line) { ChordUtils.parseLine(line) }
    val lineHasChords = showChords && segments.any { !it.chord.isNullOrBlank() }

    if (!lineHasChords) {
        val plainText = remember(segments) { segments.joinToString("") { it.lyric } }
        Text(
            text = plainText,
            fontSize = fontSizeSp.sp,
            lineHeight = (fontSizeSp * 1.4f).sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        return
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Bottom
    ) {
        segments.forEach { segment ->
            Column(modifier = Modifier.padding(end = 2.dp)) {
                Text(
                    text = segment.chord ?: "",
                    fontSize = (fontSizeSp * 0.82f).sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    lineHeight = (fontSizeSp * 1.0f).sp
                )
                Text(
                    text = segment.lyric.ifEmpty { " " },
                    fontSize = fontSizeSp.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    lineHeight = (fontSizeSp * 1.35f).sp
                )
            }
        }
    }
}

private fun formatOffset(semitones: Int): String {
    return when {
        semitones > 0 -> "+$semitones"
        semitones < 0 -> "$semitones"
        else -> "Original"
    }
}
