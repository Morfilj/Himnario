package com.example.himnario

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AppUpdateDialog(
    updateInfo: AppUpdateInfo?,
    onDismiss: () -> Unit
) {
    if (updateInfo == null) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var descargando by remember(updateInfo.versionCode) { mutableStateOf(false) }
    var progreso by remember(updateInfo.versionCode) { mutableIntStateOf(0) }
    var archivoDescargado by remember(updateInfo.versionCode) { mutableStateOf<File?>(null) }
    var pedirPermiso by remember(updateInfo.versionCode) { mutableStateOf(false) }
    var errorMsg by remember(updateInfo.versionCode) { mutableStateOf<String?>(null) }

    fun iniciarDescarga() {
        if (descargando) return
        errorMsg = null
        descargando = true
        progreso = 0
        scope.launch {
            try {
                val apk = AppUpdateManager.downloadApk(
                    context = context,
                    apkUrl = updateInfo.apkUrl,
                    onProgress = { percent -> progreso = percent }
                )
                archivoDescargado = apk
                descargando = false
                if (AppUpdateManager.canInstallPackages(context)) {
                    AppUpdateManager.installApk(context, apk)
                } else {
                    pedirPermiso = true
                }
            } catch (e: Exception) {
                descargando = false
                errorMsg = e.message ?: "No se pudo descargar la actualización."
            }
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!descargando) onDismiss()
        },
        title = {
            Text(
                text = when {
                    descargando -> "Descargando v${updateInfo.versionName}..."
                    pedirPermiso -> "Permiso para instalar"
                    else -> "Actualización disponible (v${updateInfo.versionName})"
                }
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                when {
                    descargando -> {
                        Text(
                            text = "Por favor espera mientras se descarga la nueva versión.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { (progreso / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$progreso%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    pedirPermiso -> {
                        Text(
                            text = "Android necesita tu permiso (solo esta primera vez) para instalar la actualización desde esta aplicación.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    errorMsg != null -> {
                        Text(
                            text = errorMsg ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> {
                        val cuerpo = if (updateInfo.notas.isNotBlank()) {
                            updateInfo.notas
                        } else {
                            "Hay una nueva versión de la aplicación lista para descargar e instalar."
                        }
                        Text(
                            text = cuerpo,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                descargando -> Unit
                pedirPermiso -> {
                    val apk = archivoDescargado
                    TextButton(onClick = {
                        if (AppUpdateManager.canInstallPackages(context) && apk != null && apk.exists()) {
                            pedirPermiso = false
                            AppUpdateManager.installApk(context, apk)
                        } else {
                            AppUpdateManager.openInstallPermissionSettings(context)
                        }
                    }) {
                        Text(
                            if (AppUpdateManager.canInstallPackages(context)) "Instalar ahora"
                            else "Permitir e instalar"
                        )
                    }
                }
                archivoDescargado != null && archivoDescargado!!.exists() && errorMsg == null -> {
                    TextButton(onClick = {
                        val apk = archivoDescargado ?: return@TextButton
                        if (AppUpdateManager.canInstallPackages(context)) {
                            AppUpdateManager.installApk(context, apk)
                        } else {
                            pedirPermiso = true
                        }
                    }) {
                        Text("Instalar ahora")
                    }
                }
                else -> {
                    TextButton(onClick = { iniciarDescarga() }) {
                        Text(if (errorMsg != null) "Reintentar" else "Actualizar ahora")
                    }
                }
            }
        },
        dismissButton = {
            if (!descargando) {
                TextButton(onClick = onDismiss) {
                    Text("Más tarde")
                }
            }
        }
    )
}
