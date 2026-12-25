package com.example.himnario

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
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
                    .padding(16.dp)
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
                androidx.compose.material3.TextButton(
                    onClick = {
                        letraConAcordes = HimnoIoUtils.convertChordOverLyricToChordPro(letraConAcordes)
                    },
                    enabled = letraConAcordes.isNotBlank() && !letraConAcordes.contains("[")
                ) {
                    Text("Convertir acordes de arriba a formato [Acorde]")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        guardando = true
                        val himnoActualizado = himnoActual.copy(
                            numero = numeroInt!!,
                            titulo = titulo.trim(),
                            letraConAcordes = letraConAcordes,
                            tono = tono.trim()
                        )
                        viewModel.actualizarHimno(himnoActualizado, onComplete = onNavigateBack)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = formularioValido && !guardando
                ) {
                    Text(if (guardando) "Guardando..." else "Guardar Cambios")
                }
            }
        }
    }
}
