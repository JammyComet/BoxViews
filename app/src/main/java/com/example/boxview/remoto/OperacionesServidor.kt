package com.example.boxview.remoto

data class ExistenciaServidor(val productoId: Long, val codigoProducto: String, val sucursalId: Long, val tipoUbicacion: String, val ubicacionId: Long, val cantidad: Int)
data class LineaServidor(val id: Long, val solicitudId: Long, val productoId: Long, val cantidad: Int, val precioUnitarioCotizado: Long?)
data class SolicitudServidor(val id: Long, val sucursalId: Long, val bodegaId: Long, val solicitanteId: Long, val origen: String, val motivo: String, val estado: String, val proveedorCotizado: String?, val observacion: String?, val entregaCajaId: Long?, val lineas: List<LineaServidor>)
data class NuevoProductoAlta(val nombre: String, val categoria: String, val minimo: Int)
data class LineaAlta(val productoId: Long?, val nuevoProducto: NuevoProductoAlta?, val cantidad: Int, val precioUnitarioCotizado: Long?)
data class SolicitudAlta(val sucursalId: Long, val bodegaId: Long, val origen: String, val motivo: String, val proveedorCotizado: String?, val lineas: List<LineaAlta>)
data class PrecioAlta(val lineaId: Long, val precioUnitarioCotizado: Long)
data class CotizacionAlta(val proveedorCotizado: String, val precios: List<PrecioAlta>)
data class DecisionAlta(val decision: String, val observacion: String)
data class ProgramacionAlta(val entregaCajaId: Long)
data class LlegadaAlta(val observacion: String)
data class QrAlta(val qr: String)
data class LineaConfirmacion(val lineaId: Long, val cantidadRecibida: Int)
data class ConfirmacionAlta(val lineas: List<LineaConfirmacion>, val observacion: String)
data class EntregaServidor(val solicitudId: Long, val estado: String, val entregaCajaId: Long)
data class RecepcionServidor(val id: Long, val solicitudId: Long, val etapa: String, val estadoSolicitud: String)
data class ProductoSolicitudServidor(val id: Long, val codigo: String, val nombre: String, val categoria: String, val minimo: Int, val qrVinculado: String?, val pendienteCatalogo: Boolean = false)
data class MinimoServidor(val productoId: Long, val minimo: Int)
data class MinimoAlta(val minimo: Int)
data class StockServidor(val productos: List<ProductoServidorResponse>, val existencias: List<ExistenciaServidor>, val minimos: List<MinimoServidor> = emptyList()) {
    fun minimo(p: ProductoServidorResponse): Int = minimos.firstOrNull { it.productoId == p.id }?.minimo ?: p.minimo
    fun cantidad(id: Long, tipo: String? = null, ubicacion: Long? = null): Long = existencias.asSequence().filter { it.productoId == id && (tipo == null || it.tipoUbicacion == tipo) && (ubicacion == null || it.ubicacionId == ubicacion) }.sumOf { it.cantidad.toLong() }
    fun total(tipo: String): Long = existencias.filter { it.tipoUbicacion == tipo }.sumOf { it.cantidad.toLong() }
    fun alertas(): List<AlertaServidor> = productos.filter { it.activo }.map { AlertaServidor(it.codigo, it.nombre, cantidad(it.id), minimo(it)) }.filter { it.disponible <= it.minimo }
}
data class AlertaServidor(val codigo: String, val nombre: String, val disponible: Long, val minimo: Int)
