package com.example.himnario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import kotlinx.coroutines.launch

/**
 * Configuración del flavor `admin`: app de autor con herramientas de edición,
 * Mover acordes, importación/exportación, publicación en GitHub y borrado.
 */
object FlavorConfig {
    const val IS_ADMIN = true
}

fun NavGraphBuilder.registrarRutasAdmin(navController: NavController) {
    composable(Destinos.PANTALLA_AGREGAR) {
        AgregarHimnoScreen(onNavigateBack = { navController.popBackStack() })
    }

    composable(
        route = Destinos.PANTALLA_EDITAR,
        arguments = listOf(navArgument(Destinos.ARG_HIMNO_ID) { type = NavType.IntType })
    ) { backStackEntry ->
        val himnoId = backStackEntry.arguments?.getInt(Destinos.ARG_HIMNO_ID) ?: 0
        EditarHimnoScreen(
            himnoId = himnoId,
            onNavigateBack = { navController.popBackStack() }
        )
    }
}

@Composable
fun AdminPublishDialog(
    visible: Boolean,
    himnos: List<Himno>,
    onDismiss: () -> Unit,
    onResult: (String) -> Unit
) {
    if (!visible) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var versionTexto by remember { mutableStateOf("") }
    var notaCommit by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }
    var mostrarCampoToken by remember { mutableStateOf(false) }
    var publicando by remember { mutableStateOf(false) }

    val tokenGuardado = remember(visible) { AdminPublisher.getSavedToken(context) }

    LaunchedEffect(visible) {
        if (visible) {
            val sugerida = CatalogSyncManager.getLocalVersion(context) + 1
            versionTexto = sugerida.toString()
            notaCommit = ""
            tokenInput = tokenGuardado
            mostrarCampoToken = tokenGuardado.isEmpty()
            publicando = false
        }
    }

    val versionInt = versionTexto.trim().toIntOrNull()
    val versionValida = versionInt != null && versionInt > 0
    val puedePublicar = versionValida && tokenInput.isNotBlank() && himnos.isNotEmpty() && !publicando

    AlertDialog(
        onDismissRequest = { if (!publicando) onDismiss() },
        title = { Text("Publicar en GitHub") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reemplazará catalogo/himnos.json (${himnos.size} himnos) en GitHub.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = versionTexto,
                    onValueChange = { versionTexto = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nueva versión (entero: 1, 2, 3...)") },
                    isError = versionTexto.isNotEmpty() && !versionValida,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !publicando,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notaCommit,
                    onValueChange = { notaCommit = it },
                    label = { Text("Nota del commit (opcional)") },
                    placeholder = { Text("Ej: Publicar catálogo v${versionInt ?: 1}") },
                    singleLine = true,
                    enabled = !publicando,
                    modifier = Modifier.fillMaxWidth()
                )

                if (mostrarCampoToken) {
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Token de GitHub (Contents: Read & write)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !publicando,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Token guardado en este celular ✓",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = { mostrarCampoToken = true },
                            enabled = !publicando
                        ) {
                            Text("Cambiar")
                        }
                    }
                }

                if (publicando) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Subiendo catálogo a GitHub...",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = puedePublicar,
                onClick = {
                    publicando = true
                    scope.launch {
                        val res = AdminPublisher.publishCatalog(
                            context = context,
                            himnos = himnos,
                            newVersion = versionInt!!,
                            commitMessage = notaCommit,
                            githubToken = tokenInput
                        )
                        publicando = false
                        val msg = when (res) {
                            is PublishResult.Success -> res.message
                            is PublishResult.Error -> res.message
                        }
                        onDismiss()
                        onResult(msg)
                    }
                }
            ) {
                Text(if (publicando) "Publicando..." else "Publicar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !publicando
            ) {
                Text("Cancelar")
            }
        }
    )
}
