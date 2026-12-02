package com.example.boxview.viewmodel

import androidx.room.withTransaction

interface TransaccionesRoom {
    suspend fun <T> ejecutar(bloque: suspend () -> T): T
}

class TransaccionesBaseDatos(private val db: AppDatabase) : TransaccionesRoom {
    override suspend fun <T> ejecutar(bloque: suspend () -> T): T = db.withTransaction(bloque)
}
