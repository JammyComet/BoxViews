package com.example.boxview.modelo.remote

data class LoginRequest(val correo: String, val clave: String)

data class UsuarioResponse(
    val id: Long,
    val nombre: String,
    val correo: String,
    val rol: String,
    val activo: Boolean,
    val rut: String?,
    val sucursalResponsableId: Long?
)

data class LoginResponse(val token: String, val usuario: UsuarioResponse)

data class PerfilRequest(
    val nombre: String,
    val correo: String,
    val claveActual: String,
    val claveNueva: String? = null,
    val generarCodigoRecuperacion: Boolean = false
)

data class PerfilActualizadoResponse(val usuario: UsuarioResponse, val codigoRecuperacion: String?)

data class ProductoRequest(val nombre: String, val categoria: String, val minimo: Int)

data class StockBodegaResponse(
    val posiciones: List<com.example.boxview.modelo.Posicion>,
    val existencias: List<com.example.boxview.modelo.Existencia>,
    val movimientos: List<com.example.boxview.modelo.Movimiento>,
    val compromisos: List<com.example.boxview.modelo.CompromisoProducto>,
    val reservas: List<com.example.boxview.modelo.PreparacionCaja>
)

data class TrasladoRequest(
    val productoId: Long,
    val origenId: Long,
    val destinoId: Long,
    val cantidad: Int
)

data class LineaSolicitudRequest(
    val productoId: Long?,
    val cantidad: Int,
    val precioUnitarioCotizado: Long? = null,
    val nuevoProducto: ProductoRequest? = null,
    val precioUnitarioMoneda: java.math.BigDecimal? = null
)

data class SolicitudExternaRequest(
    val bodegaId: Long,
    val motivo: String,
    val lineas: List<LineaSolicitudRequest>,
    val proveedorCotizado: String? = null,
    val moneda: String? = null,
    val tipoCambioClp: java.math.BigDecimal? = null
)

data class EstadoSolicitudRequest(
    val estado: String,
    val observacion: String? = null,
    val proveedor: String? = null,
    val precios: Map<Long, Long>? = null,
    val operadorId: Long? = null,
    val moneda: String? = null,
    val tipoCambioClp: java.math.BigDecimal? = null,
    val preciosMoneda: Map<Long, java.math.BigDecimal>? = null
)

data class SolicitudExternaResponse(
    val solicitud: com.example.boxview.modelo.SolicitudExterna,
    val lineas: List<com.example.boxview.modelo.LineaSolicitudExterna>,
    val eventos: List<com.example.boxview.modelo.EventoSolicitudExterna>,
    val entrega: com.example.boxview.modelo.Caja?,
    val detalles: List<com.example.boxview.modelo.DetalleCaja>,
    val productos: List<com.example.boxview.modelo.Producto>
)

data class ConteoRecepcionRequest(val detalleId: Long, val posicionId: Long?, val cantidad: Int)

data class RecepcionCajaRequest(
    val estado: String,
    val conteos: List<ConteoRecepcionRequest>? = null,
    val distribuciones: List<ConteoRecepcionRequest>? = null,
    val observacion: String? = null
)

data class CajaResponse(
    val caja: com.example.boxview.modelo.Caja,
    val detalles: List<com.example.boxview.modelo.DetalleCaja>,
    val eventos: List<com.example.boxview.modelo.EventoCaja>,
    val incidencias: List<com.example.boxview.modelo.IncidenciaCaja>,
    val productos: List<com.example.boxview.modelo.Producto>,
    val preparaciones: List<com.example.boxview.modelo.PreparacionCaja>
)

data class QrProductoRequest(val qr: String)

data class EmpleadoRequest(
    val nombre: String,
    val correo: String,
    val rut: String? = null,
    val clave: String? = null,
    val rol: String? = null,
    val activo: Boolean? = null,
    val bodegas: List<Long>? = null,
    val tiendaAsignada: Boolean? = null
)

data class EmpleadoResponse(
    val usuario: UsuarioResponse,
    val bodegas: List<Long>,
    val sucursales: List<Long>
)

data class LineaReposicionRequest(val productoId: Long, val cantidad: Int)

data class ReposicionRequest(
    val sucursalId: Long,
    val bodegaId: Long,
    val lineas: List<LineaReposicionRequest>
)

data class PrecioVentaRequest(val precioClp: Long)

data class SalidaTiendaRequest(
    val productoId: Long,
    val posicionId: Long,
    val cantidad: Int,
    val tipo: String,
    val motivo: String
)

data class TiendaResponse(
    val posiciones: List<com.example.boxview.modelo.PosicionTienda>,
    val existencias: List<com.example.boxview.modelo.ExistenciaTienda>,
    val ubicaciones: List<com.example.boxview.modelo.ExistenciaUbicacionTienda>,
    val precios: List<com.example.boxview.modelo.PrecioVentaSucursal>,
    val salidas: List<com.example.boxview.modelo.SalidaTienda>,
    val movimientos: List<com.example.boxview.modelo.MovimientoUbicacionTienda>
)

data class OrdenSalidaRequest(
    val bodegaId: Long,
    val sucursalId: Long,
    val operadorId: Long,
    val solicitudId: Long? = null,
    val lineas: List<LineaReposicionRequest>? = null
)

data class EstadoDespachoRequest(
    val estado: String,
    val motivo: String? = null,
    val preparaciones: List<ConteoRecepcionRequest>? = null
)


data class RecuperacionRequest(val codigo: String, val claveNueva: String)

data class CodigoRecuperacion(val codigo: String)

data class BodegaRequest(val nombre: String, val activa: Boolean? = null, val principal: Boolean? = null)

data class UbicacionRequest(
    val codigo: String,
    val nombre: String,
    val tipo: String,
    val padreId: Long?,
    val categoria: String,
    val zona: String? = null,
    val activa: Boolean = true
)

data class CampaniaRequest(val tipo: String, val ubicacionId: Long, val mes: String)

data class ConteoMensualRequest(val productoId: Long, val cantidad: Int)

data class ActualizacionCampaniaRequest(
    val estado: String,
    val posicionId: Long? = null,
    val operadorId: Long? = null,
    val conteos: List<ConteoMensualRequest>? = null,
    val ajustar: Boolean = false,
    val posiciones: List<Long>? = null
)

data class ZonaMensual(
    val posicionId: Long,
    val ruta: String,
    val estado: String,
    val asignadoA: Long?,
    val fechaConteo: Long?
)

data class DetalleMensual(
    val posicionId: Long,
    val productoId: Long,
    val codigo: String,
    val producto: String,
    val cantidadSistema: Int,
    val cantidadContada: Int?,
    val ajusteAplicado: Boolean
)

data class CampaniaResponse(
    val id: Long,
    val tipo: String,
    val ubicacionId: Long,
    val sucursalId: Long,
    val mes: String,
    val estado: String,
    val fechaInicio: Long,
    val fechaFinal: Long?,
    val revisadaPor: Long?,
    val fechaRevision: Long?,
    val zonas: List<ZonaMensual>,
    val detalles: List<DetalleMensual>
)

data class MinimoRequest(val minimo: Int?)

data class IncidenciaRequest(val observacion: String)
