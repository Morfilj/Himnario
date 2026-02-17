package com.example.himnario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HimnarioViewModel(private val dao: HimnoDao) : ViewModel() {

    private val _textoBusqueda = MutableStateFlow("")
    val textoBusqueda = _textoBusqueda.asStateFlow()

    val himnos = textoBusqueda
        .flatMapLatest { texto ->
            if (texto.isBlank()) {
                dao.obtenerTodos()
            } else {
                dao.buscarHimno(texto)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    fun onTextoBusquedaCambiado(texto: String) {
        _textoBusqueda.value = texto
    }

    fun obtenerHimnoPorId(id: Int): Flow<Himno> {
        return dao.obtenerHimnoPorId(id)
    }

    fun insertarHimno(himno: Himno) {
        viewModelScope.launch {
            dao.insertarHimno(himno)
        }
    }

    fun actualizarHimno(himno: Himno) {
        viewModelScope.launch {
            dao.actualizarHimno(himno)
        }
    }

    fun eliminarHimno(himno: Himno) {
        viewModelScope.launch {
            dao.eliminarHimno(himno)
        }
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
