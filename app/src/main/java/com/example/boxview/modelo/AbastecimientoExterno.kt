package com.example.boxview.modelo

// Modelo: Entidades de compras y solicitudes externas.

// solicitud de compra para una bodega
data class SolicitudExterna(
    val id: Long = 0,
    val sucursalId: Long,
    val bodegaId: Long,
    val solicitanteId: Long,
    val motivo: String,
    val estado: String = "PENDIENTE_ADMIN",
    val fecha: Long = System.currentTimeMillis(),
    val fechaRevision: Long? = null,
    val revisadoPor: Long? = null,
    val fechaDecision: Long? = null,
    val decididoPor: Long? = null,
    val observacion: String = "",
    val entregaCajaId: Long? = null,
    val proveedorCotizado: String = ""
) {
    var moneda: String? = null
    var tipoCambioClp: java.math.BigDecimal? = null
}

data class LineaSolicitudExterna(
    val id: Long = 0,
    val solicitudId: Long,
    val productoId: Long,
    val cantidad: Int,
    val precioUnitarioCotizado: Long? = null
) {
    var precioUnitarioMoneda: java.math.BigDecimal? = null
}

data class EventoSolicitudExterna(
    val id: Long = 0,
    val solicitudId: Long,
    val usuarioId: Long,
    val accion: String,
    val detalle: String = "",
    val fecha: Long = System.currentTimeMillis()
)

// indicadores para gerencia
data class IndicadorSucursal(
    val sucursalId: Long,
    val nombre: String,
    val bodegas: Int,
    val unidadesBodega: Long,
    val unidadesTienda: Long,
    val incidencias: Int
)

data class ProductoBajoMinimo(
    val sucursalId: Long,
    val sucursal: String,
    val codigo: String,
    val nombre: String,
    val disponible: Int,
    val minimo: Int
)

// Montos derivados de cotizaciones administrativas, no de precios de productos en bodega.
data class ResumenFinancieroSucursal(
    val sucursalId: Long,
    val sucursal: String,
    val totalAprobado: Long,
    val totalRecibido: Long,
    val totalPendiente: Long,
    val solicitudesPendientes: Int,
    val recepcionesCompletadas: Int,
    val solicitudesSinCotizacion: Int
)
