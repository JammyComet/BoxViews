package com.example.boxview.modelo

// Modelo: Entidades de ventas y operaciones de tienda.

data class SalidaTienda(
    val id: Long = 0,
    val sucursalId: Long,
    val usuarioId: Long,
    val productoId: Long,
    val posicionId: Long,
    val cantidad: Int,
    val tipo: String,
    val motivo: String,
    val fecha: Long = System.currentTimeMillis(),
    // Instantánea financiera inmutable: no recalcular ventas pasadas con el precio actual.
    val precioUnitarioVentaClp: Long? = null,
    val totalVentaClp: Long? = null
)

data class InventarioTienda(
    val id: Long = 0,
    val sucursalId: Long,
    val nombre: String,
    val estado: String = "ABIERTO",
    val fechaApertura: Long = System.currentTimeMillis(),
    val cerradoPor: Long? = null,
    val fechaCierre: Long? = null,
    val estadoRevision: String = "NUEVO",
    val revisadoPor: Long? = null,
    val fechaRevision: Long? = null,
    val motivoCierre: String = "",
    val verificacionVaciaPor: Long? = null,
    val fechaVerificacionVacia: Long? = null,
    val campaniaId: Long? = null
)

data class LineaInventarioTienda(
    val id: Long = 0,
    val inventarioId: Long,
    val productoId: Long,
    val posicionId: Long,
    val stockInicio: Int,
    val cantidadContada: Int? = null,
    val contadoPor: Long? = null,
    val fechaConteo: Long? = null,
    val codigoProductoCierre: String? = null,
    val nombreProductoCierre: String? = null,
    val rutaUbicacionCierre: String? = null
)


// cada posición física pertenece a un único trabajador durante el conteo
data class ZonaConteoTienda(
    val inventarioId: Long,
    val posicionId: Long,
    val asignadoA: Long = 0,
    val confirmadoPor: Long? = null,
    val fechaConfirmacion: Long? = null
)

// registro inmutable de conteos y reconteos
data class EventoConteoTienda(
    val id: Long = 0,
    val inventarioId: Long,
    val lineaId: Long,
    val productoId: Long,
    val posicionId: Long,
    val usuarioId: Long,
    val cantidadAnterior: Int?,
    val cantidadNueva: Int,
    val tipo: String,
    val fecha: Long = System.currentTimeMillis()
)
