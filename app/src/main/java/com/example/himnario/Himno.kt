package com.example.himnario

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "himnos")
data class Himno(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val numero: Int,
    val titulo: String,
    val letraConAcordes: String,
    val tono: String,
    val esFavorito: Boolean = false,
    val revisado: Boolean = false
)
