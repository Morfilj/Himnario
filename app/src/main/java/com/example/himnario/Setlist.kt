package com.example.himnario

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "listas_culto")
data class ListaCulto(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val nombre: String,
    val creadoEn: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "lista_culto_items",
    foreignKeys = [
        ForeignKey(
            entity = ListaCulto::class,
            parentColumns = ["id"],
            childColumns = ["listaId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Himno::class,
            parentColumns = ["id"],
            childColumns = ["himnoId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("listaId"),
        Index("himnoId")
    ]
)
data class ListaCultoItem(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val listaId: Int,
    val himnoId: Int,
    val orden: Int,
    val semitonosOffset: Int = 0
)

/**
 * Elemento enriquecido para mostrar y presentar una lista con su himno y el tono guardado.
 */
data class ItemPresentacion(
    val itemId: Int,
    val listaId: Int,
    val himno: Himno,
    val orden: Int,
    val semitonosOffset: Int
)
