package com.example.himnario

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PresentacionScreen(
    listaId: Int,
    onNavigateBack: () -> Unit,
    onEditClick: (Int) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val application = context.applicationContext as HimnarioApp
    val viewModel: SetlistViewModel = viewModel(
        factory = SetlistViewModelFactory(
            application.database.setlistDao(),
            application.database.himnoDao()
        )
    )

    val items by viewModel.obtenerItemsPresentacion(listaId).collectAsState(initial = emptyList())
    var modoEscenario by remember { mutableStateOf(false) }

    // Si está en pantalla completa y el usuario pulsa Atrás, primero sale de Modo Escenario
    BackHandler(enabled = modoEscenario) {
        modoEscenario = false
    }

    // Gestionar barras del sistema a nivel de lista para evitar parpadeos al deslizar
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

    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val pagerState = rememberPagerState(pageCount = { items.size })

    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        val item = items[page]
        DetalleHimnoScreen(
            himnoId = item.himno.id,
            initialOffset = item.semitonosOffset,
            onNavigateBack = onNavigateBack,
            onEditClick = { onEditClick(item.himno.id) },
            modoEscenarioExterno = modoEscenario,
            onModoEscenarioChange = { modoEscenario = it }
        )
    }
}

object NotationPrefs {
    private const val PREFS_NAME = "himnario_prefs"
    private const val KEY_USE_LATIN = "use_latin_notation"
    private const val KEY_FONT_SIZE = "reader_font_size_sp"
    const val DEFAULT_FONT_SIZE = 14.5f

    fun isLatin(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_USE_LATIN, false)
    }

    fun setLatin(context: Context, useLatin: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_USE_LATIN, useLatin)
            .apply()
    }

    fun getFontSize(context: Context): Float {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getFloat(KEY_FONT_SIZE, DEFAULT_FONT_SIZE)
            .coerceIn(11f, 26f)
    }

    fun setFontSize(context: Context, sizeSp: Float) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_FONT_SIZE, sizeSp.coerceIn(11f, 26f))
            .apply()
    }
}
