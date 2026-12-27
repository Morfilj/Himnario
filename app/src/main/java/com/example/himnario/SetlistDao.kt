package com.example.himnario

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SetlistDao {

    @Query("SELECT * FROM listas_culto ORDER BY creadoEn DESC")
    fun obtenerListas(): Flow<List<ListaCulto>>

    @Query("SELECT * FROM listas_culto WHERE id = :listaId")
    fun obtenerListaPorId(listaId: Int): Flow<ListaCulto?>

    @Insert
    suspend fun insertarLista(lista: ListaCulto): Long

    @Query("UPDATE listas_culto SET nombre = :nombre WHERE id = :listaId")
    suspend fun renombrarLista(listaId: Int, nombre: String)

    @Delete
    suspend fun eliminarLista(lista: ListaCulto)

    @Query("SELECT * FROM lista_culto_items WHERE listaId = :listaId ORDER BY orden ASC, id ASC")
    fun obtenerItemsDeLista(listaId: Int): Flow<List<ListaCultoItem>>

    @Query("SELECT * FROM lista_culto_items")
    fun obtenerTodosLosItems(): Flow<List<ListaCultoItem>>

    @Query("SELECT COALESCE(MAX(orden), -1) + 1 FROM lista_culto_items WHERE listaId = :listaId")
    suspend fun siguienteOrden(listaId: Int): Int

    @Insert
    suspend fun insertarItem(item: ListaCultoItem)

    @Query("DELETE FROM lista_culto_items WHERE id = :itemId")
    suspend fun eliminarItem(itemId: Int)

    @Query("UPDATE lista_culto_items SET orden = :orden WHERE id = :itemId")
    suspend fun actualizarOrden(itemId: Int, orden: Int)

    @Query("UPDATE lista_culto_items SET semitonosOffset = :offset WHERE id = :itemId")
    suspend fun actualizarOffset(itemId: Int, offset: Int)
}
