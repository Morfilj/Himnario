package com.example.himnario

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgregarHimnoScreen(onNavigateBack: () -> Unit) {
    val application = LocalContext.current.applicationContext as HimnarioApp
    val viewModel: HimnarioViewModel = viewModel(
        factory = HimnarioViewModelFactory(application.database.himnoDao())
    )

    var numero by remember { mutableStateOf("") }
    var titulo by remember { mutableStateOf("") }
    var letraConAcordes by remember { mutableStateOf("") }
    var tono by remember { mutableStateOf("") }
    var cantante by remember { mutableStateOf("") }
    var tempo by remember { mutableStateOf("") }
    var guardando by remember { mutableStateOf(false) }

    val numeroLimpio = numero.trim()
    val numeroInt = if (numeroLimpio.isEmpty()) 0 else numeroLimpio.toIntOrNull()
    val numeroValido = numeroInt != null && numeroInt >= 0
    val formularioValido = numeroValido && titulo.isNotBlank() && letraConAcordes.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Agregar Himno o Canción") },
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
                label = { Text("Número (opcional — vacío para canción)") },
                isError = numero.isNotEmpty() && !numeroValido,
                supportingText = if (numero.isNotEmpty() && !numeroValido) {
                    { Text("Ingresa un número válido o déjalo vacío") }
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
                value = cantante,
                onValueChange = { cantante = it },
                label = { Text("Cantante / Autor (opcional)") },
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
                value = tempo,
                onValueChange = { tempo = it },
                label = { Text("Tempo (opcional, ej: 72 BPM)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = letraConAcordes,
                onValueChange = { letraConAcordes = it },
                label = { Text("Letra con Acordes (ej: [G]Te loamos, oh, [C]Dios...)") },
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
                    val himno = Himno(
                        numero = numeroInt ?: 0,
                        titulo = titulo.trim(),
                        letraConAcordes = letraConAcordes,
                        tono = tono.trim(),
                        cantante = cantante.trim(),
                        tempo = tempo.trim()
                    )
                    viewModel.insertarHimno(himno, onComplete = onNavigateBack)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = formularioValido && !guardando
            ) {
                Text(
                    when {
                        guardando -> "Guardando..."
                        (numeroInt ?: 0) == 0 -> "Guardar Canción"
                        else -> "Guardar Himno"
                    }
                )
            }
        }
    }
}
