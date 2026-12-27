package com.example.himnario

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HimnoDao {

    @Query(
        """
        SELECT * FROM himnos
        ORDER BY CASE WHEN numero > 0 THEN 0 ELSE 1 END,
                 numero ASC,
                 titulo COLLATE NOCASE ASC
        """
    )
    fun obtenerTodos(): Flow<List<Himno>>

    @Query("SELECT * FROM himnos WHERE id = :id")
    fun obtenerHimnoPorId(id: Int): Flow<Himno?>

    @Query(
        """
        SELECT * FROM himnos
        WHERE (numero > 0 AND numero LIKE '%' || :busqueda || '%')
           OR titulo LIKE '%' || :busqueda || '%'
           OR letraConAcordes LIKE '%' || :busqueda || '%'
        ORDER BY CASE WHEN numero > 0 THEN 0 ELSE 1 END,
                 numero ASC,
                 titulo COLLATE NOCASE ASC
        """
    )
    fun buscarHimno(busqueda: String): Flow<List<Himno>>

    @Insert
    suspend fun insertarHimno(himno: Himno)

    @Insert
    suspend fun insertarTodos(himnos: List<Himno>)

    @Update
    suspend fun actualizarHimno(himno: Himno)

    @Query("UPDATE himnos SET esFavorito = :esFavorito WHERE id = :id")
    suspend fun actualizarFavorito(id: Int, esFavorito: Boolean)

    @Query("UPDATE himnos SET revisado = :revisado WHERE id = :id")
    suspend fun actualizarRevisado(id: Int, revisado: Boolean)

    @Delete
    suspend fun eliminarHimno(himno: Himno)

    @Query("DELETE FROM himnos")
    suspend fun eliminarTodos()
}
