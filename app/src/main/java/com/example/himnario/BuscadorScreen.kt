package com.example.himnario

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuscadorScreen(
    onHimnoClick: (Int) -> Unit,
    onAddClick: () -> Unit
) {
    val application = LocalContext.current.applicationContext as HimnarioApp
    val viewModel: HimnarioViewModel = viewModel(
        factory = HimnarioViewModelFactory(application.database.himnoDao())
    )

    val textoBusqueda by viewModel.textoBusqueda.collectAsState()
    val himnos by viewModel.himnos.collectAsState()

    var himnoAEliminar by remember { mutableStateOf<Himno?>(null) }

    LaunchedEffect(Unit) {
        if (application.database.himnoDao().obtenerTodos().first().isEmpty()) {
            val himnosDeEjemplo = listOf(
                Himno(numero = 1, titulo = "TE LOAMOS OH DIOS", letraConAcordes = "[G]Te loamos, oh, [C]Dios,\ncon [G]una voz u[D]nida...", tono = "G"),
                Himno(numero = 2, titulo = "SANTO, SANTO, SANTO", letraConAcordes = "[C]Santo, Santo, [F]Santo, Señor Om[C]nipotente...", tono = "C"),
                Himno(numero = 3, titulo = "CUAN GRANDE ES EL", letraConAcordes = "[A]Señor, mi Dios, al con[D]templar los [A]cielos...", tono = "A"),
                Himno(numero = 4, titulo = "GRANDE ES TU FIDELIDAD", letraConAcordes = "[C]Oh, Dios e[F]terno, tu mi[C]sericordia...", tono = "C"),
                Himno(numero = 5, titulo = "QUIERO LLENAR TU TRONO", letraConAcordes = "[C]Quiero llenar tu [G]trono de a[Am]labanza...", tono = "C")
            )
            himnosDeEjemplo.forEach { application.database.himnoDao().insertarHimno(it) }
        }
    }

    if (himnoAEliminar != null) {
        AlertDialog(
            onDismissRequest = { himnoAEliminar = null },
            title = { Text("Confirmar Eliminación") },
            text = { Text("¿Estás seguro de que quieres eliminar el himno \"${himnoAEliminar!!.titulo}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.eliminarHimno(himnoAEliminar!!)
                    himnoAEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                TextButton(onClick = { himnoAEliminar = null }) { Text("Cancelar") }
            }
        )
    }

    Scaffold(
        topBar = {
            TextField(
                value = textoBusqueda,
                onValueChange = viewModel::onTextoBusquedaCambiado,
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                placeholder = { Text("Buscar himno...", color = Color.Gray) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                colors = TextFieldDefaults.colors(focusedContainerColor = Color(0xFF1E1E1E), unfocusedContainerColor = Color(0xFF1E1E1E), focusedTextColor = Color.White, unfocusedTextColor = Color.White)
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Agregar Himno")
            }
        },
        containerColor = Color(0xFF121212)
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier.padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(himnos, key = { it.id }) { himno ->
                HimnoCard(
                    himno = himno,
                    onClick = { onHimnoClick(himno.id) },
                    onLongClick = { himnoAEliminar = himno }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HimnoCard(himno: Himno, onClick: () -> Unit, onLongClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A2A))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = Icons.Default.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.padding(end = 16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "${himno.numero}. ${himno.titulo}", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Tono: ${himno.tono}", style = MaterialTheme.typography.bodyMedium, color = Color.LightGray)
            }
        }
    }
}
