package com.example.himnario

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetalleHimnoScreen(
    himnoId: Int,
    initialOffset: Int = 0,
    onNavigateBack: () -> Unit,
    onEditClick: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as HimnarioApp
    val viewModel: HimnarioViewModel = viewModel(
        factory = HimnarioViewModelFactory(application.database.himnoDao())
    )

    val himno by viewModel.obtenerHimnoPorId(himnoId).collectAsState(initial = null)

    var semitonos by remember(himnoId, initialOffset) { mutableIntStateOf(initialOffset) }
    var mostrarAcordes by remember { mutableStateOf(true) }
    var usarNotacionLatina by remember { mutableStateOf(NotationPrefs.isLatin(context)) }
    var tamanoFuente by remember { mutableFloatStateOf(14.5f) }
    var cargaFinalizada by remember { mutableStateOf(false) }

    var menuTonoAbierto by remember { mutableStateOf(false) }
    var menuFuenteAbierto by remember { mutableStateOf(false) }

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

    val himnoActual = himno
    val usarBemoles = remember(himnoActual?.tono) {
        ChordUtils.prefersFlats(himnoActual?.tono.orEmpty())
    }
    val tonoActual = remember(himnoActual?.tono, semitonos, usarBemoles, usarNotacionLatina) {
        val base = himnoActual?.tono.orEmpty()
        if (base.isBlank()) ""
        else ChordUtils.formatChord(
            ChordUtils.transposeChord(base, semitonos, usarBemoles),
            usarNotacionLatina
        )
    }

    Scaffold(
        topBar = {
            // Barra superior única y compacta estilo OnSong
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver"
                            )
                        }

                        if (himnoActual != null) {
                            // Selector compacto de Tono / Transposición + Notación
                            Box {
                                ToolbarPill(
                                    text = if (tonoActual.isNotBlank()) tonoActual else formatOffset(semitonos),
                                    highlighted = semitonos != 0,
                                    onClick = { menuTonoAbierto = true }
                                )
                                DropdownMenu(
                                    expanded = menuTonoAbierto,
                                    onDismissRequest = { menuTonoAbierto = false }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(240.dp)
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "Transponer tono",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            TextButton(onClick = { semitonos -= 1 }) {
                                                Text("-1", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text(
                                                text = if (tonoActual.isNotBlank()) {
                                                    "$tonoActual (${formatOffset(semitonos)})"
                                                } else {
                                                    formatOffset(semitonos)
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            TextButton(onClick = { semitonos += 1 }) {
                                                Text("+1", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (semitonos != 0) {
                                            TextButton(
                                                onClick = { semitonos = 0 },
                                                modifier = Modifier.align(Alignment.CenterHorizontally)
                                            ) {
                                                Text("Restablecer tono original")
                                            }
                                        }
                                        HorizontalDivider(
                                            modifier = Modifier.padding(vertical = 6.dp),
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                        )
                                        Text(
                                            text = "Notación de acordes",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    usarNotacionLatina = false
                                                    NotationPrefs.setLatin(context, false)
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "C D E",
                                                    fontWeight = if (!usarNotacionLatina) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (!usarNotacionLatina) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                            TextButton(
                                                onClick = {
                                                    usarNotacionLatina = true
                                                    NotationPrefs.setLatin(context, true)
                                                },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "Do Re Mi",
                                                    fontWeight = if (usarNotacionLatina) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (usarNotacionLatina) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // Selector compacto de Tamaño de letra
                            Box {
                                IconButton(onClick = { menuFuenteAbierto = true }) {
                                    Icon(
                                        imageVector = Icons.Default.FormatSize,
                                        contentDescription = "Tamaño de letra"
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuFuenteAbierto,
                                    onDismissRequest = { menuFuenteAbierto = false }
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(230.dp)
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Tamaño de letra",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${tamanoFuente.toInt()} sp",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Slider(
                                            value = tamanoFuente,
                                            onValueChange = { tamanoFuente = it },
                                            valueRange = 11f..26f
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            TextButton(onClick = {
                                                tamanoFuente = (tamanoFuente - 1.5f).coerceAtLeast(11f)
                                            }) { Text("A-") }
                                            TextButton(onClick = { tamanoFuente = 14.5f }) {
                                                Text("Normal")
                                            }
                                            TextButton(onClick = {
                                                tamanoFuente = (tamanoFuente + 1.5f).coerceAtMost(26f)
                                            }) { Text("A+") }
                                        }
                                    }
                                }
                            }

                            // Botón directo: Mostrar Acordes / Solo Letra
                            IconButton(onClick = { mostrarAcordes = !mostrarAcordes }) {
                                Icon(
                                    imageVector = if (mostrarAcordes) Icons.Default.MusicNote else Icons.Default.MusicOff,
                                    contentDescription = if (mostrarAcordes) "Mostrar solo letra" else "Mostrar acordes",
                                    tint = if (mostrarAcordes) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            // Favorito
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

                            // Editar (solo en versión Admin)
                            if (FlavorConfig.IS_ADMIN) {
                                IconButton(onClick = onEditClick) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Editar himno"
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                }
            }
        }
    ) { paddingValues ->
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

        val letraTranspuesta = remember(
            himnoActual.letraConAcordes,
            semitonos,
            usarBemoles,
            usarNotacionLatina
        ) {
            val transpuesta = ChordUtils.transposeLyrics(
                himnoActual.letraConAcordes,
                semitonos,
                usarBemoles
            )
            ChordUtils.formatLyricsNotation(transpuesta, usarNotacionLatina)
        }
        val lineas = remember(letraTranspuesta) { letraTranspuesta.lines() }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 18.dp)
        ) {
            // Encabezado del himno dentro de la hoja (estilo OnSong)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "#${himnoActual.numero}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = himnoActual.titulo,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            val metaParts = buildList {
                if (himnoActual.tono.isNotBlank()) {
                    val tonoOriginal = ChordUtils.formatChord(himnoActual.tono, usarNotacionLatina)
                    if (semitonos == 0) {
                        add("Tono: $tonoOriginal")
                    } else {
                        add("Tono: $tonoActual (original: $tonoOriginal)")
                    }
                }
                add(if (mostrarAcordes) "Acordes visibles" else "Solo letra")
            }

            Text(
                text = metaParts.joinToString("  •  "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            )
            Spacer(modifier = Modifier.height(18.dp))

            // Letra con acordes
            lineas.forEach { linea ->
                if (linea.isBlank()) {
                    Spacer(modifier = Modifier.height((tamanoFuente * 0.9f).dp))
                } else {
                    ChordLine(
                        line = linea,
                        showChords = mostrarAcordes,
                        fontSizeSp = tamanoFuente
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

@Composable
private fun ToolbarPill(
    text: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = "Tono",
                modifier = Modifier.size(16.dp),
                tint = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

private val SECTION_LABEL_REGEX = Regex("^(coro|estrofa|verso|puente|intro|final|pre-coro|precoro)\\b.*", RegexOption.IGNORE_CASE)
private val VERSE_NUMBER_REGEX = Regex("^(\\d+[.)]?\\s+)")

private fun buildChunkChordLine(chunk: WordChordChunk): String {
    if (chunk.chords.isEmpty()) return ""
    val builder = StringBuilder()
    for (c in chunk.chords) {
        while (builder.length < c.lyricIndex) {
            builder.append(' ')
        }
        if (builder.length > c.lyricIndex && builder.isNotEmpty() && builder.last() != ' ') {
            builder.append(' ')
        }
        builder.append(c.chord)
    }
    return builder.toString()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChordLine(
    line: String,
    showChords: Boolean,
    fontSizeSp: Float
) {
    val (plainLyric, placedChords) = remember(line) { ChordUtils.parsePlacedChords(line) }
    val lineHasChords = showChords && placedChords.isNotEmpty()
    val primaryColor = MaterialTheme.colorScheme.primary
    val onBackgroundColor = MaterialTheme.colorScheme.onBackground

    if (!lineHasChords) {
        val isSectionHeader = remember(plainLyric) {
            SECTION_LABEL_REGEX.matches(plainLyric.trim())
        }
        val annotated = remember(plainLyric, isSectionHeader, primaryColor, onBackgroundColor) {
            buildAnnotatedLyric(plainLyric, isSectionHeader, primaryColor, onBackgroundColor)
        }
        Text(
            text = annotated,
            fontSize = fontSizeSp.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (isSectionHeader) FontWeight.Bold else FontWeight.Normal,
            lineHeight = (fontSizeSp * 1.38f).sp
        )
        return
    }

    val wordChunks = remember(line) { ChordUtils.splitIntoWordChunks(line) }

    // Cada palabra completa lleva su propia línea de acordes en monoespaciado.
    // Así: nunca se parten palabras Y si una palabra baja de renglón, su acorde baja con ella.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Bottom
    ) {
        wordChunks.forEachIndexed { index, chunk ->
            val chordText = remember(chunk) { buildChunkChordLine(chunk) }
            val annotatedLyric = remember(chunk.lyric, index, primaryColor, onBackgroundColor) {
                buildAnnotatedLyric(
                    text = chunk.lyric,
                    isSectionHeader = false,
                    accentColor = primaryColor,
                    baseColor = onBackgroundColor,
                    highlightVerseNumber = (index == 0)
                )
            }
            Column {
                Text(
                    text = chordText,
                    fontSize = fontSizeSp.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = primaryColor,
                    lineHeight = (fontSizeSp * 1.15f).sp,
                    softWrap = false
                )
                Text(
                    text = annotatedLyric,
                    fontSize = fontSizeSp.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = (fontSizeSp * 1.32f).sp,
                    softWrap = false
                )
            }
        }
    }
}

private fun buildAnnotatedLyric(
    text: String,
    isSectionHeader: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    baseColor: androidx.compose.ui.graphics.Color,
    highlightVerseNumber: Boolean = true
) = buildAnnotatedString {
    if (isSectionHeader) {
        pushStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold))
        append(text)
        pop()
        return@buildAnnotatedString
    }
    val verseMatch = if (highlightVerseNumber) VERSE_NUMBER_REGEX.find(text) else null
    if (verseMatch != null && verseMatch.range.first == 0) {
        pushStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold))
        append(verseMatch.value)
        pop()
        pushStyle(SpanStyle(color = baseColor))
        append(text.substring(verseMatch.range.last + 1))
        pop()
    } else {
        pushStyle(SpanStyle(color = baseColor))
        append(text)
        pop()
    }
}

private fun formatOffset(semitones: Int): String {
    return when {
        semitones > 0 -> "+$semitones"
        semitones < 0 -> "$semitones"
        else -> "Tono"
    }
}
