package com.example.boxview.modelo

// Modelo: Entidades de administración de sucursales.

// configuracion de cada sucursal
data class ConfiguracionSucursal(val sucursalId: Long, val bodegaPrincipalId: Long? = null)

data class MinimoSucursal(val sucursalId: Long, val productoId: Long, val minimo: Int)

// datos del historial administrativo
data class EventoAdministrativo(
    val id: Long = 0,
    val sucursalId: Long,
    val usuarioId: Long,
    val accion: String,
    val detalle: String,
    val fecha: Long = System.currentTimeMillis()
)
