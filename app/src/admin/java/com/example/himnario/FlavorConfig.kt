package com.example.himnario

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch

/**
 * Configuración del flavor `admin`: app de autor con herramientas de edición,
 * Mover acordes, importación/exportación, Google Sign-In, publicación en GitHub y borrado.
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
    val auth = remember { FirebaseAuth.getInstance() }

    var versionTexto by remember { mutableStateOf("") }
    var notaCommit by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }
    var mostrarCampoToken by remember { mutableStateOf(false) }
    var publicando by remember { mutableStateOf(false) }
    var correoAdmin by remember { mutableStateOf(auth.currentUser?.email) }
    var errorAuth by remember { mutableStateOf<String?>(null) }

    val listos = remember(himnos) { himnos.filter { it.revisado } }
    var soloListos by remember { mutableStateOf(false) }

    val tokenGuardado = remember(visible) { AdminPublisher.getSavedToken(context) }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            errorAuth = "Inicio de sesión cancelado."
            return@rememberLauncherForActivityResult
        }
        try {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken.isNullOrBlank()) {
                errorAuth = "Falta default_web_client_id en google-services.json."
                return@rememberLauncherForActivityResult
            }
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            auth.signInWithCredential(credential)
                .addOnSuccessListener {
                    correoAdmin = auth.currentUser?.email
                    errorAuth = null
                }
                .addOnFailureListener { e ->
                    errorAuth = "Error de Firebase Auth: ${e.message ?: "desconocido"}"
                }
        } catch (e: ApiException) {
            errorAuth = "No se pudo iniciar sesión (código ${e.statusCode}). Verifica el SHA-1 en Firebase."
        }
    }

    fun iniciarSesionGoogle() {
        errorAuth = null
        val clientIdRes = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (clientIdRes == 0) {
            errorAuth = "Agrega tu SHA-1 en Firebase y vuelve a bajar app/google-services.json."
            return
        }
        val webClientId = context.getString(clientIdRes)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        val client = GoogleSignIn.getClient(context, gso)
        googleSignInLauncher.launch(client.signInIntent)
    }

    LaunchedEffect(visible) {
        if (visible) {
            val sugerida = CatalogSyncManager.getLocalVersion(context) + 1
            versionTexto = sugerida.toString()
            notaCommit = ""
            tokenInput = tokenGuardado
            mostrarCampoToken = tokenGuardado.isEmpty()
            publicando = false
            correoAdmin = auth.currentUser?.email
            errorAuth = null
            soloListos = listos.isNotEmpty()
        }
    }

    val aPublicar = if (soloListos) listos else himnos
    val versionInt = versionTexto.trim().toIntOrNull()
    val versionValida = versionInt != null && versionInt > 0
    val puedePublicar = versionValida && tokenInput.isNotBlank() && aPublicar.isNotEmpty() && !publicando

    AlertDialog(
        onDismissRequest = { if (!publicando) onDismiss() },
        title = { Text("Publicar en GitHub y Firebase") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tienes ${himnos.size} himnos (${listos.size} listos ✓). Se publicarán ${aPublicar.size}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (listos.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = soloListos,
                            onCheckedChange = { soloListos = it },
                            enabled = !publicando
                        )
                        Text(
                            text = "Publicar solo los listos ✓ (${listos.size})",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // Estado de sesión Google (Admin para actualizar version en Firestore)
                if (!correoAdmin.isNullOrBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Firebase: $correoAdmin ✓",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                auth.signOut()
                                correoAdmin = null
                            },
                            enabled = !publicando
                        ) {
                            Text("Salir")
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { iniciarSesionGoogle() },
                        enabled = !publicando,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Entrar con Google (para Firebase)")
                    }
                }

                if (!errorAuth.isNullOrBlank()) {
                    Text(
                        text = errorAuth!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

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
                            text = "Token GitHub guardado ✓",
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
                            text = "Publicando...",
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
                            himnos = aPublicar,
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
