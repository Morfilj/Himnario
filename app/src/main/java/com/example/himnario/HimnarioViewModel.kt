package com.example.himnario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer

enum class FiltroTipo {
    TODOS,
    HIMNOS,
    CANCIONES
}

class HimnarioViewModel(private val dao: HimnoDao) : ViewModel() {

    private val _textoBusqueda = MutableStateFlow("")
    val textoBusqueda = _textoBusqueda.asStateFlow()

    private val _soloFavoritos = MutableStateFlow(false)
    val soloFavoritos = _soloFavoritos.asStateFlow()

    private val _soloPendientes = MutableStateFlow(false)
    val soloPendientes = _soloPendientes.asStateFlow()

    private val _filtroTipo = MutableStateFlow(FiltroTipo.TODOS)
    val filtroTipo = _filtroTipo.asStateFlow()

    val todosLosHimnos = dao.obtenerTodos().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val himnos = combine(
        dao.obtenerTodos(),
        textoBusqueda,
        soloFavoritos,
        soloPendientes,
        filtroTipo
    ) { lista, texto, favoritos, pendientes, tipo ->
        val consulta = normalizarTexto(texto.trim())
        lista.filter { himno ->
            val cumpleFavorito = !favoritos || himno.esFavorito
            val cumplePendiente = !pendientes || !himno.revisado
            val cumpleTipo = when (tipo) {
                FiltroTipo.TODOS -> true
                FiltroTipo.HIMNOS -> himno.numero > 0
                FiltroTipo.CANCIONES -> himno.numero <= 0
            }
            val cumpleBusqueda = consulta.isEmpty() ||
                (himno.numero > 0 && himno.numero.toString().contains(consulta)) ||
                normalizarTexto(himno.titulo).contains(consulta) ||
                normalizarTexto(himno.cantante).contains(consulta) ||
                normalizarTexto(himno.tono).contains(consulta) ||
                normalizarTexto(himno.letraConAcordes).contains(consulta)
            cumpleFavorito && cumplePendiente && cumpleTipo && cumpleBusqueda
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    fun onTextoBusquedaCambiado(texto: String) {
        _textoBusqueda.value = texto
    }

    fun onSoloFavoritosCambiado(soloFavoritos: Boolean) {
        _soloFavoritos.value = soloFavoritos
        if (soloFavoritos) {
            _soloPendientes.value = false
            _filtroTipo.value = FiltroTipo.TODOS
        }
    }

    fun onSoloPendientesCambiado(soloPendientes: Boolean) {
        _soloPendientes.value = soloPendientes
        if (soloPendientes) {
            _soloFavoritos.value = false
            _filtroTipo.value = FiltroTipo.TODOS
        }
    }

    fun onFiltroTipoCambiado(tipo: FiltroTipo) {
        _filtroTipo.value = tipo
        if (tipo != FiltroTipo.TODOS) {
            _soloFavoritos.value = false
            _soloPendientes.value = false
        }
    }

    fun obtenerHimnoPorId(id: Int): Flow<Himno?> {
        return dao.obtenerHimnoPorId(id)
    }

    fun insertarHimno(himno: Himno, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            dao.insertarHimno(himno)
            onComplete()
        }
    }

    fun importarSinDuplicados(
        himnos: List<Himno>,
        onComplete: (agregados: Int, omitidos: Int) -> Unit = { _, _ -> }
    ) {
        if (himnos.isEmpty()) {
            onComplete(0, 0)
            return
        }
        viewModelScope.launch {
            val existentes = dao.obtenerTodos().first()
            val titulosExistentes = existentes
                .map { claveTitulo(it.titulo) }
                .toMutableSet()

            val nuevos = mutableListOf<Himno>()
            var omitidos = 0

            for (himno in himnos) {
                val clave = claveTitulo(himno.titulo)
                if (clave.isNotEmpty() && titulosExistentes.add(clave)) {
                    nuevos.add(himno)
                } else {
                    omitidos += 1
                }
            }

            if (nuevos.isNotEmpty()) {
                dao.insertarTodos(nuevos)
            }
            onComplete(nuevos.size, omitidos)
        }
    }

    fun actualizarHimno(himno: Himno, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            dao.actualizarHimno(himno)
            onComplete()
        }
    }

    fun toggleFavorito(himno: Himno) {
        viewModelScope.launch {
            dao.actualizarFavorito(himno.id, !himno.esFavorito)
        }
    }

    fun toggleRevisado(himno: Himno) {
        viewModelScope.launch {
            dao.actualizarRevisado(himno.id, !himno.revisado)
        }
    }

    fun eliminarHimno(himno: Himno) {
        viewModelScope.launch {
            dao.eliminarHimno(himno)
        }
    }

    fun eliminarTodos(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            dao.eliminarTodos()
            onComplete()
        }
    }

    private fun normalizarTexto(texto: String): String {
        val sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinAcentos.lowercase()
    }

    private fun claveTitulo(titulo: String): String {
        return normalizarTexto(titulo)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}

class HimnarioViewModelFactory(private val dao: HimnoDao) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HimnarioViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HimnarioViewModel(dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
