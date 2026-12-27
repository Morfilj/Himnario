package com.example.himnario

object Destinos {
    const val PANTALLA_BIENVENIDA = "bienvenida"
    const val PANTALLA_BUSCADOR = "buscador"
    const val PANTALLA_AGREGAR = "agregar"
    const val PANTALLA_LISTAS = "listas"

    const val ARG_HIMNO_ID = "himnoId"
    const val ARG_LISTA_ID = "listaId"

    const val PANTALLA_DETALLE = "detalle/{$ARG_HIMNO_ID}"
    fun detalle(himnoId: Int) = "detalle/$himnoId"

    const val PANTALLA_EDITAR = "editar/{$ARG_HIMNO_ID}"
    fun editar(himnoId: Int) = "editar/$himnoId"

    const val PANTALLA_DETALLE_LISTA = "lista/{$ARG_LISTA_ID}"
    fun detalleLista(listaId: Int) = "lista/$listaId"

    const val PANTALLA_PRESENTACION = "presentacion/{$ARG_LISTA_ID}"
    fun presentacion(listaId: Int) = "presentacion/$listaId"
}
