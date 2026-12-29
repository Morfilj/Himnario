package com.example.himnario

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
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
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetalleHimnoScreen(
    himnoId: Int,
    initialOffset: Int = 0,
    onNavigateBack: () -> Unit,
    onEditClick: () -> Unit,
    modoEscenarioExterno: Boolean? = null,
    onModoEscenarioChange: ((Boolean) -> Unit)? = null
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
    val chordColor = remember(context) { Color(ReaderAppearancePrefs.getChordColorArgb(context)) }
    val lyricWeightMode = remember(context) { ReaderAppearancePrefs.getLyricWeightMode(context) }
    val lyricFontWeight = remember(lyricWeightMode) { ReaderAppearancePrefs.toFontWeight(lyricWeightMode) }
    val lyricFontFamily = remember(lyricWeightMode) { ReaderAppearancePrefs.toFontFamily(lyricWeightMode) }
    val lyricLetterSpacingSp = remember(lyricWeightMode) { ReaderAppearancePrefs.toLetterSpacingSp(lyricWeightMode) }
    val lyricScaleFactor = remember(lyricWeightMode) { ReaderAppearancePrefs.toScaleFactor(lyricWeightMode) }
    var tamanoFuente by remember { mutableFloatStateOf(NotationPrefs.getFontSize(context)) }
    val actualizarTamanoFuente: (Float) -> Unit = { nuevo ->
        val clamped = nuevo.coerceIn(11f, 26f)
        tamanoFuente = clamped
        NotationPrefs.setFontSize(context, clamped)
    }
    var cargaFinalizada by remember { mutableStateOf(false) }

    var menuTonoAbierto by remember { mutableStateOf(false) }
    var menuFuenteAbierto by remember { mutableStateOf(false) }

    // Auto-scroll
    val scrollState = rememberScrollState()
    var autoScrollActivo by remember(himnoId) { mutableStateOf(false) }
    var nivelVelocidad by remember { mutableIntStateOf(3) } // 1..10

    // Metrónomo (solo disponible si el himno tiene tempo válido)
    val bpm = remember(himno?.tempo) { MetronomeUtils.parseBpm(himno?.tempo.orEmpty()) }
    var metronomoActivo by remember(himnoId) { mutableStateOf(false) }
    var pulsoActual by remember(himnoId) { mutableIntStateOf(0) } // 0=apagado, 1..4
    var luzEncendida by remember(himnoId) { mutableStateOf(false) }
    val clickPlayer = remember { MetronomeClickPlayer() }

    LaunchedEffect(metronomoActivo, bpm, himnoId) {
        if (!metronomoActivo || bpm == null) {
            pulsoActual = 0
            luzEncendida = false
            return@LaunchedEffect
        }
        val intervaloMs = (60_000L / bpm).coerceAtLeast(250L)
        val destelloMs = minOf(160L, intervaloMs / 2L)
        var beat = 1
        while (metronomoActivo) {
            pulsoActual = beat
            luzEncendida = true
            if (MetronomePrefs.isSoundEnabled(context)) {
                clickPlayer.playBeat(isFourthBeat = (beat == 4))
            }
            delay(destelloMs)
            luzEncendida = false
            delay((intervaloMs - destelloMs).coerceAtLeast(20L))
            beat = if (beat >= 4) 1 else beat + 1
        }
    }

    // Modo Escenario (pantalla completa negro puro OLED)
    var modoEscenarioLocal by remember { mutableStateOf(false) }
    val modoEscenario = modoEscenarioExterno ?: modoEscenarioLocal
    val setModoEscenario: (Boolean) -> Unit = { nuevo ->
        if (onModoEscenarioChange != null) {
            onModoEscenarioChange(nuevo)
        } else {
            modoEscenarioLocal = nuevo
        }
    }
    var controlesEscenarioVisibles by remember { mutableStateOf(false) }

    LaunchedEffect(himnoId) {
        delay(300)
        cargaFinalizada = true
    }

    // Mostrar controles flotantes brevemente al entrar en Modo Escenario
    LaunchedEffect(modoEscenario) {
        if (modoEscenario) {
            controlesEscenarioVisibles = true
            delay(2800)
            controlesEscenarioVisibles = false
        } else {
            controlesEscenarioVisibles = false
        }
    }

    // Auto-scroll suave sincronizado con la tasa de refresco de la pantalla
    LaunchedEffect(autoScrollActivo, nivelVelocidad, himnoId) {
        if (!autoScrollActivo) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (autoScrollActivo) {
            val currentNanos = withFrameNanos { it }
            if (lastFrameNanos != 0L) {
                val dtSeconds = (currentNanos - lastFrameNanos) / 1_000_000_000f
                val pxPerSecond = 14f + (nivelVelocidad * 10f)
                val delta = pxPerSecond * dtSeconds
                if (scrollState.value < scrollState.maxValue) {
                    scrollState.scrollBy(delta)
                } else {
                    autoScrollActivo = false
                }
            }
            lastFrameNanos = currentNanos
        }
    }

    // Mantener la pantalla encendida mientras se lee un himno
    val view = LocalView.current
    DisposableEffect(view) {
        val anterior = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = anterior }
    }

    // Ocultar / mostrar barras del sistema (hora, batería, navegación) en Modo Escenario
    // (Cuando viene de PresentacionScreen, ella misma los gestiona para no parpadear al deslizar)
    if (modoEscenarioExterno == null) {
        BackHandler(enabled = modoEscenario) {
            setModoEscenario(false)
        }
        DisposableEffect(modoEscenario, view) {
            val window = context.findActivity()?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            if (controller != null) {
                if (modoEscenario) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            onDispose {
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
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
        containerColor = if (modoEscenario) Color.Black else MaterialTheme.colorScheme.background,
        contentWindowInsets = if (modoEscenario) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (!modoEscenario) {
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
                                .padding(horizontal = 2.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier.size(38.dp)
                            ) {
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

                                Spacer(modifier = Modifier.width(2.dp))

                                // Selector compacto de Tamaño de letra
                                Box {
                                    IconButton(
                                        onClick = { menuFuenteAbierto = true },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FormatSize,
                                            contentDescription = "Tamaño de letra",
                                            modifier = Modifier.size(20.dp)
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
                                                onValueChange = { actualizarTamanoFuente(it) },
                                                valueRange = 11f..26f
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                TextButton(onClick = {
                                                    actualizarTamanoFuente(tamanoFuente - 1.5f)
                                                }) { Text("A-") }
                                                TextButton(onClick = {
                                                    actualizarTamanoFuente(NotationPrefs.DEFAULT_FONT_SIZE)
                                                }) {
                                                    Text("Normal")
                                                }
                                                TextButton(onClick = {
                                                    actualizarTamanoFuente(tamanoFuente + 1.5f)
                                                }) { Text("A+") }
                                            }
                                        }
                                    }
                                }

                                // Botón directo: Mostrar Acordes / Solo Letra
                                IconButton(
                                    onClick = { mostrarAcordes = !mostrarAcordes },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (mostrarAcordes) Icons.Default.MusicNote else Icons.Default.MusicOff,
                                        contentDescription = if (mostrarAcordes) "Mostrar solo letra" else "Mostrar acordes",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (mostrarAcordes) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }

                                // Auto-scroll
                                IconButton(
                                    onClick = { autoScrollActivo = !autoScrollActivo },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (autoScrollActivo) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (autoScrollActivo) "Pausar auto-scroll" else "Iniciar auto-scroll",
                                        modifier = Modifier.size(22.dp),
                                        tint = if (autoScrollActivo) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }

                                // Modo Escenario (pantalla completa)
                                IconButton(
                                    onClick = { setModoEscenario(true) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Fullscreen,
                                        contentDescription = "Modo Escenario (pantalla completa)",
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                // Favorito
                                IconButton(
                                    onClick = { viewModel.toggleFavorito(himnoActual) },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (himnoActual.esFavorito) Icons.Default.Star else Icons.Outlined.StarBorder,
                                        contentDescription = if (himnoActual.esFavorito) "Quitar de favoritos" else "Agregar a favoritos",
                                        modifier = Modifier.size(20.dp),
                                        tint = if (himnoActual.esFavorito) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }

                                // Editar (solo en versión Admin)
                                if (FlavorConfig.IS_ADMIN) {
                                    IconButton(
                                        onClick = onEditClick,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Editar himno",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    }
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

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (modoEscenario) Color.Black else MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.size >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    actualizarTamanoFuente(tamanoFuente * zoom)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .clickable(
                    enabled = modoEscenario,
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    controlesEscenarioVisibles = !controlesEscenarioVisibles
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        horizontal = 14.dp,
                        vertical = if (modoEscenario) 12.dp else 16.dp
                    )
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
                            text = if (himnoActual.numero > 0) "#${himnoActual.numero}" else "♪",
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

                if (himnoActual.cantante.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = himnoActual.cantante,
                        style = MaterialTheme.typography.bodyMedium,
                        color = chordColor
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
                    if (himnoActual.tempo.isNotBlank()) {
                        add("Tempo: ${himnoActual.tempo}")
                    }
                    add(if (mostrarAcordes) "Acordes visibles" else "Solo letra")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = metaParts.joinToString("  •  "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (bpm != null) {
                        val colorPulso = when {
                            !metronomoActivo -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            luzEncendida && pulsoActual == 4 -> Color(0xFFFF5252) // Pulso 4: rojo
                            luzEncendida -> Color(0xFF00E676) // Pulsos 1, 2, 3: verde
                            pulsoActual == 4 -> Color(0x66FF5252)
                            else -> Color(0x5500E676)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = { metronomoActivo = !metronomoActivo },
                            shape = RoundedCornerShape(16.dp),
                            color = if (metronomoActivo) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(colorPulso)
                                )
                                Text(
                                    text = if (metronomoActivo && pulsoActual > 0) {
                                        "$bpm BPM · $pulsoActual"
                                    } else {
                                        "Metrónomo"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (metronomoActivo) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(
                    thickness = 1.dp,
                    color = chordColor.copy(alpha = 0.45f)
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Letra con acordes
                lineas.forEach { linea ->
                    if (linea.isBlank()) {
                        Spacer(modifier = Modifier.height((tamanoFuente * 0.9f).dp))
                    } else {
                        ChordLine(
                            line = linea,
                            showChords = mostrarAcordes,
                            fontSizeSp = tamanoFuente * lyricScaleFactor,
                            chordColor = chordColor,
                            lyricFontWeight = lyricFontWeight,
                            fontFamily = lyricFontFamily,
                            letterSpacingSp = lyricLetterSpacingSp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                Spacer(modifier = Modifier.height(72.dp))
            }

            // Luz flotante discreta en Modo Escenario mientras el metrónomo está encendido
            if (modoEscenario && metronomoActivo && bpm != null) {
                val colorFlotante = when {
                    luzEncendida && pulsoActual == 4 -> Color(0xFFFF5252) // Pulso 4: rojo
                    luzEncendida -> Color(0xFF00E676) // Pulsos 1, 2, 3: verde
                    pulsoActual == 4 -> Color(0x55FF5252)
                    else -> Color(0x4400E676)
                }
                Surface(
                    onClick = { metronomoActivo = false },
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xAA181818),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(colorFlotante)
                        )
                        if (pulsoActual > 0) {
                            Text(
                                text = "$pulsoActual",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Controles flotantes mínimos (solo en Modo Escenario al tocar la pantalla,
            // o mientras el auto-scroll está activo)
            AnimatedVisibility(
                visible = (modoEscenario && controlesEscenarioVisibles) || (!modoEscenario && autoScrollActivo),
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .then(if (modoEscenario) Modifier else Modifier.navigationBarsPadding())
                    .padding(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xCC181818),
                    tonalElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { nivelVelocidad = (nivelVelocidad - 1).coerceAtLeast(1) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Más lento",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "${nivelVelocidad}x",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = { nivelVelocidad = (nivelVelocidad + 1).coerceAtMost(10) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Más rápido",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { autoScrollActivo = !autoScrollActivo },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = if (autoScrollActivo) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (autoScrollActivo) "Pausar auto-scroll" else "Iniciar auto-scroll",
                                tint = if (autoScrollActivo) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (modoEscenario) {
                            IconButton(
                                onClick = { setModoEscenario(false) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FullscreenExit,
                                    contentDescription = "Salir de Modo Escenario",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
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
    fontSizeSp: Float,
    chordColor: Color = MaterialTheme.colorScheme.primary,
    lyricFontWeight: FontWeight = FontWeight.Normal,
    fontFamily: FontFamily = FontFamily.Monospace,
    letterSpacingSp: Float = 0f
) {
    val (plainLyric, placedChords) = remember(line) { ChordUtils.parsePlacedChords(line) }
    val lineHasChords = showChords && placedChords.isNotEmpty()
    val onBackgroundColor = MaterialTheme.colorScheme.onBackground

    if (!lineHasChords) {
        val isSectionHeader = remember(plainLyric) {
            SECTION_LABEL_REGEX.matches(plainLyric.trim())
        }
        val annotated = remember(plainLyric, isSectionHeader, chordColor, onBackgroundColor) {
            buildAnnotatedLyric(plainLyric, isSectionHeader, chordColor, onBackgroundColor)
        }
        Text(
            text = annotated,
            fontSize = fontSizeSp.sp,
            fontFamily = fontFamily,
            fontWeight = if (isSectionHeader) FontWeight.Bold else lyricFontWeight,
            letterSpacing = letterSpacingSp.sp,
            lineHeight = (fontSizeSp * 1.38f).sp
        )
        return
    }

    val wordChunks = remember(line) { ChordUtils.splitIntoWordChunks(line) }

    // Cada palabra completa lleva su propia línea de acordes.
    // Así: nunca se parten palabras Y si una palabra baja de renglón, su acorde baja con ella.
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Bottom
    ) {
        wordChunks.forEachIndexed { index, chunk ->
            val chordText = remember(chunk) { buildChunkChordLine(chunk) }
            val annotatedLyric = remember(chunk.lyric, index, chordColor, onBackgroundColor) {
                buildAnnotatedLyric(
                    text = chunk.lyric,
                    isSectionHeader = false,
                    accentColor = chordColor,
                    baseColor = onBackgroundColor,
                    highlightVerseNumber = (index == 0)
                )
            }
            Column {
                Text(
                    text = chordText,
                    fontSize = fontSizeSp.sp,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = letterSpacingSp.sp,
                    color = chordColor,
                    lineHeight = (fontSizeSp * 1.15f).sp,
                    softWrap = false
                )
                Text(
                    text = annotatedLyric,
                    fontSize = fontSizeSp.sp,
                    fontFamily = fontFamily,
                    fontWeight = lyricFontWeight,
                    letterSpacing = letterSpacingSp.sp,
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
