package com.example.himnario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer

class HimnarioViewModel(private val dao: HimnoDao) : ViewModel() {

    private val _textoBusqueda = MutableStateFlow("")
    val textoBusqueda = _textoBusqueda.asStateFlow()

    private val _soloFavoritos = MutableStateFlow(false)
    val soloFavoritos = _soloFavoritos.asStateFlow()

    val himnos = combine(dao.obtenerTodos(), textoBusqueda, soloFavoritos) { lista, texto, favoritos ->
        val consulta = normalizarTexto(texto.trim())
        lista.filter { himno ->
            val cumpleFavorito = !favoritos || himno.esFavorito
            val cumpleBusqueda = consulta.isEmpty() ||
                himno.numero.toString().contains(consulta) ||
                normalizarTexto(himno.titulo).contains(consulta) ||
                normalizarTexto(himno.tono).contains(consulta) ||
                normalizarTexto(himno.letraConAcordes).contains(consulta)
            cumpleFavorito && cumpleBusqueda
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

    fun insertarTodos(himnos: List<Himno>, onComplete: () -> Unit = {}) {
        if (himnos.isEmpty()) {
            onComplete()
            return
        }
        viewModelScope.launch {
            dao.insertarTodos(himnos)
            onComplete()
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

    fun eliminarHimno(himno: Himno) {
        viewModelScope.launch {
            dao.eliminarHimno(himno)
        }
    }

    private fun normalizarTexto(texto: String): String {
        val sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinAcentos.lowercase()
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
