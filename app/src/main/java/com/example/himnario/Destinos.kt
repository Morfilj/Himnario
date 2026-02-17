package com.example.himnario

object Destinos {
    const val PANTALLA_BIENVENIDA = "bienvenida"
    const val PANTALLA_BUSCADOR = "buscador"
    const val PANTALLA_AGREGAR = "agregar"

    const val ARG_HIMNO_ID = "himnoId"

    // Ruta para la pantalla de detalles
    const val PANTALLA_DETALLE = "detalle/{$ARG_HIMNO_ID}"
    fun detalle(himnoId: Int) = "detalle/$himnoId"
}
