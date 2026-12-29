package com.example.himnario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SetlistViewModel(
    private val setlistDao: SetlistDao,
    private val himnoDao: HimnoDao
) : ViewModel() {

    val listas = setlistDao.obtenerListas().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    val conteoPorLista = setlistDao.obtenerTodosLosItems()
        .combine(listas) { items, _ ->
            items.groupingBy { it.listaId }.eachCount()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    val todosLosHimnos = himnoDao.obtenerTodos().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList()
    )

    fun obtenerListaPorId(listaId: Int): Flow<ListaCulto?> = setlistDao.obtenerListaPorId(listaId)

    fun obtenerItemsPresentacion(listaId: Int): Flow<List<ItemPresentacion>> {
        return combine(
            setlistDao.obtenerItemsDeLista(listaId),
            himnoDao.obtenerTodos()
        ) { items, himnos ->
            val himnosPorId = himnos.associateBy { it.id }
            items.mapNotNull { item ->
                val himno = himnosPorId[item.himnoId] ?: return@mapNotNull null
                ItemPresentacion(
                    itemId = item.id,
                    listaId = item.listaId,
                    himno = himno,
                    orden = item.orden,
                    semitonosOffset = item.semitonosOffset
                )
            }
        }
    }

    fun crearLista(nombre: String, onCreated: (Int) -> Unit = {}) {
        val limpio = nombre.trim()
        if (limpio.isEmpty()) return
        viewModelScope.launch {
            val id = setlistDao.insertarLista(ListaCulto(nombre = limpio)).toInt()
            onCreated(id)
        }
    }

    fun renombrarLista(listaId: Int, nuevoNombre: String) {
        val limpio = nuevoNombre.trim()
        if (limpio.isEmpty()) return
        viewModelScope.launch {
            setlistDao.renombrarLista(listaId, limpio)
        }
    }

    fun eliminarLista(lista: ListaCulto) {
        viewModelScope.launch {
            setlistDao.eliminarLista(lista)
        }
    }

    fun agregarHimno(listaId: Int, himnoId: Int) {
        viewModelScope.launch {
            val orden = setlistDao.siguienteOrden(listaId)
            setlistDao.insertarItem(
                ListaCultoItem(
                    listaId = listaId,
                    himnoId = himnoId,
                    orden = orden,
                    semitonosOffset = 0
                )
            )
        }
    }

    fun quitarItem(itemId: Int) {
        viewModelScope.launch {
            setlistDao.eliminarItem(itemId)
        }
    }

    fun moverItem(items: List<ItemPresentacion>, index: Int, delta: Int) {
        val targetIndex = index + delta
        if (index !in items.indices || targetIndex !in items.indices) return
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(targetIndex, moved)
        viewModelScope.launch {
            mutable.forEachIndexed { nuevoOrden, item ->
                setlistDao.actualizarOrden(item.itemId, nuevoOrden)
            }
        }
    }

    fun guardarOrden(items: List<ItemPresentacion>) {
        viewModelScope.launch {
            items.forEachIndexed { nuevoOrden, item ->
                setlistDao.actualizarOrden(item.itemId, nuevoOrden)
            }
        }
    }

    fun cambiarOffset(itemId: Int, nuevoOffset: Int) {
        viewModelScope.launch {
            setlistDao.actualizarOffset(itemId, nuevoOffset)
        }
    }

    fun importarLista(
        data: SetlistImportData,
        onComplete: (listaId: Int, importadas: Int, faltantes: List<String>) -> Unit
    ) {
        viewModelScope.launch {
            val catalogo = himnoDao.obtenerTodos().first()
            val porTitulo = catalogo.associateBy { SetlistIoUtils.normalizarClaveTitulo(it.titulo) }
            val porNumero = catalogo.filter { it.numero > 0 }.associateBy { it.numero }

            val listaId = setlistDao.insertarLista(ListaCulto(nombre = data.nombre)).toInt()
            var orden = 0
            val faltantes = mutableListOf<String>()

            for (item in data.items) {
                val clave = SetlistIoUtils.normalizarClaveTitulo(item.titulo)
                val himno = (if (clave.isNotEmpty()) porTitulo[clave] else null)
                    ?: (if (item.numero > 0) porNumero[item.numero] else null)

                if (himno != null) {
                    setlistDao.insertarItem(
                        ListaCultoItem(
                            listaId = listaId,
                            himnoId = himno.id,
                            orden = orden,
                            semitonosOffset = item.semitonosOffset
                        )
                    )
                    orden += 1
                } else {
                    val etiqueta = if (item.titulo.isNotBlank()) item.titulo else "#${item.numero}"
                    faltantes.add(etiqueta)
                }
            }
            onComplete(listaId, orden, faltantes)
        }
    }
}

class SetlistViewModelFactory(
    private val setlistDao: SetlistDao,
    private val himnoDao: HimnoDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SetlistViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SetlistViewModel(setlistDao, himnoDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
