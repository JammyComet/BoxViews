package com.example.boxview.viewmodel

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

// Avisos breves de operaciones confirmadas por el servidor.
internal object AvisosOperacion {
    private val _exitos = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val exitos = _exitos.asSharedFlow()

    fun confirmar(mensaje: String) {
        if (mensaje.isNotBlank()) _exitos.tryEmit(mensaje)
    }
}
