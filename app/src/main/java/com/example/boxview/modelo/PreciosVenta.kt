package com.example.boxview.modelo

// Modelo: Entidades y consultas de precios de venta.

/** Precio de venta vigente por sucursal, definido únicamente por Administración. CLP enteros. */
data class PrecioVentaSucursal(
    val sucursalId: Long,
    val productoId: Long,
    val precioClp: Long,
    val actualizadoPor: Long,
    val fechaActualizacion: Long = System.currentTimeMillis()
)

/** Totales basados solamente en ventas efectivamente confirmadas y valorizadas. */
data class ResumenVentasSucursal(
    val sucursalId: Long,
    val sucursal: String,
    val unidadesVendidas: Long,
    val ventasValoradas: Long,
    val ingresoVentaClp: Long,
    val ventasAnterioresSinValor: Long
)
