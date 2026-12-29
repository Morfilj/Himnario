package com.example.himnario

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ChordColorOption(val name: String, val argb: Long)

object ReaderAppearancePrefs {
    private const val PREFS_NAME = "himnario_prefs"
    private const val KEY_CHORD_COLOR = "chord_color_argb"
    private const val KEY_LYRIC_WEIGHT = "lyric_font_weight"

    const val WEIGHT_NORMAL = 0
    const val WEIGHT_MEDIUM = 1
    const val WEIGHT_BOLD = 2

    val CHORD_COLOR_OPTIONS = listOf(
        ChordColorOption("Ámbar", 0xFFFFB300),
        ChordColorOption("Celeste", 0xFF4FC3F7),
        ChordColorOption("Verde", 0xFF69F0AE),
        ChordColorOption("Coral", 0xFFFF8A65),
        ChordColorOption("Lila", 0xFFCE93D8),
        ChordColorOption("Blanco", 0xFFFFFFFF)
    )

    const val DEFAULT_CHORD_COLOR = 0xFFFFB300

    fun getChordColorArgb(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_CHORD_COLOR, DEFAULT_CHORD_COLOR)
    }

    fun setChordColorArgb(context: Context, argb: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_CHORD_COLOR, argb)
            .apply()
    }

    fun getLyricWeightMode(context: Context): Int {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_LYRIC_WEIGHT, WEIGHT_NORMAL)
            .coerceIn(WEIGHT_NORMAL, WEIGHT_BOLD)
    }

    fun setLyricWeightMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_LYRIC_WEIGHT, mode.coerceIn(WEIGHT_NORMAL, WEIGHT_BOLD))
            .apply()
    }

    fun toFontWeight(mode: Int): FontWeight {
        return when (mode) {
            WEIGHT_MEDIUM -> FontWeight.Bold
            WEIGHT_BOLD -> FontWeight.Black
            else -> FontWeight.Normal
        }
    }

    fun toFontFamily(mode: Int): FontFamily {
        return when (mode) {
            WEIGHT_MEDIUM, WEIGHT_BOLD -> FontFamily.SansSerif
            else -> FontFamily.Monospace
        }
    }

    fun toLetterSpacingSp(mode: Int): Float {
        return when (mode) {
            WEIGHT_MEDIUM -> 0.35f
            WEIGHT_BOLD -> 0.7f
            else -> 0f
        }
    }

    fun toScaleFactor(mode: Int): Float {
        return when (mode) {
            WEIGHT_MEDIUM -> 1.04f
            WEIGHT_BOLD -> 1.10f
            else -> 1f
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AjustesDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedColorArgb by remember {
        mutableLongStateOf(ReaderAppearancePrefs.getChordColorArgb(context))
    }
    var selectedWeightMode by remember {
        mutableIntStateOf(ReaderAppearancePrefs.getLyricWeightMode(context))
    }
    var metronomeSoundEnabled by remember {
        mutableStateOf(MetronomePrefs.isSoundEnabled(context))
    }

    val previewChordColor = Color(selectedColorArgb)
    val previewWeight = ReaderAppearancePrefs.toFontWeight(selectedWeightMode)
    val previewFamily = ReaderAppearancePrefs.toFontFamily(selectedWeightMode)
    val previewSpacing = ReaderAppearancePrefs.toLetterSpacingSp(selectedWeightMode).sp
    val previewSize = (14f * ReaderAppearancePrefs.toScaleFactor(selectedWeightMode)).sp

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustes") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Color de los acordes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ReaderAppearancePrefs.CHORD_COLOR_OPTIONS.forEach { option ->
                        val isSelected = selectedColorArgb == option.argb
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(option.argb))
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedColorArgb = option.argb
                                        ReaderAppearancePrefs.setChordColorArgb(context, option.argb)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = option.name,
                                        tint = Color.Black,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = option.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Grosor y ancho de la letra",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ReaderAppearancePrefs.WEIGHT_NORMAL to "Normal",
                        ReaderAppearancePrefs.WEIGHT_MEDIUM to "Gruesa",
                        ReaderAppearancePrefs.WEIGHT_BOLD to "Ancha"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = selectedWeightMode == mode,
                            onClick = {
                                selectedWeightMode = mode
                                ReaderAppearancePrefs.setLyricWeightMode(context, mode)
                            },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = ReaderAppearancePrefs.toFontWeight(mode),
                                    fontFamily = ReaderAppearancePrefs.toFontFamily(mode)
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Vista previa",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF121212),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "G               C",
                            fontFamily = previewFamily,
                            fontSize = previewSize,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = previewSpacing,
                            color = previewChordColor,
                            lineHeight = 18.sp
                        )
                        Text(
                            text = "Sublime gracia del Señor",
                            fontFamily = previewFamily,
                            fontSize = previewSize,
                            fontWeight = previewWeight,
                            letterSpacing = previewSpacing,
                            color = Color.White,
                            lineHeight = 22.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sonido del metrónomo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Activa el tic-tac (por defecto es solo visual)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = metronomeSoundEnabled,
                        onCheckedChange = { enabled ->
                            metronomeSoundEnabled = enabled
                            MetronomePrefs.setSoundEnabled(context, enabled)
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Listo")
            }
        }
    )
}
