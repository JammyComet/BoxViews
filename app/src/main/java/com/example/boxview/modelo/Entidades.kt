package com.example.boxview.modelo

// Modelo: Tablas principales: usuarios, productos, sucursales y stock.

data class Usuario(
    val id: Long,
    val nombre: String,
    val correo: String,
    val rol: String,
    val activo: Boolean = true,
    val rut: String? = null,
    val sucursalResponsableId: Long? = null
)

data class Sucursal(val id: Long, val nombre: String) {
    var bodegaPrincipalId: Long? = null
    var historial: List<EventoAdministrativo>? = null
}

data class Bodega(
    val id: Long,
    val sucursalId: Long,
    val nombre: String,
    val activa: Boolean = true
)

// stock de tienda
data class ExistenciaTienda(
    val id: Long = 0,
    val sucursalId: Long,
    val productoId: Long,
    val cantidad: Int
)

data class Posicion(
    val id: Long,
    val bodegaId: Long,
    val codigo: String,
    val nombre: String = "",
    val tipo: String = "ESTANTERIA",
    val padreId: Long? = null,
    val activa: Boolean = true
) {
    var categoria: String? = null
}

data class Producto(
    val id: Long,
    val codigo: String,
    val nombre: String,
    val categoria: String,
    val minimo: Int = 5,
    // El código identifica el producto; su etiqueta QR puede vincularse después.
    val qrVinculado: String? = null,
    val pendienteCatalogo: Boolean = false,
    val sucursalRegistroId: Long? = null
) {
    var minimoSucursal: Int? = null
}


data class Existencia(
    val id: Long = 0,
    val productoId: Long,
    val posicionId: Long,
    val cantidad: Int
)

data class Movimiento(
    val id: Long = 0,
    val usuarioId: Long,
    val bodegaId: Long,
    val productoId: Long,
    val posicionOrigen: Long,
    val posicionDestino: Long,
    val cantidad: Int,
    val fecha: Long = System.currentTimeMillis(),
    val tipo: String = "TRASLADO"
)

// periodo de inventario mensual
// preparacion de ordenes
data class PreparacionCaja(
    val id: Long = 0,
    val cajaId: Long,
    val productoId: Long,
    val posicionId: Long,
    val cantidad: Int
)

// avance del inventario
data class ReservaEstante(
    val productoId: Long,
    val posicionId: Long,
    val cantidadReservada: Int
)

data class CompromisoProducto(val productoId: Long, val cantidadSolicitada: Int)

// asignacion de trabajadores a tiendas
data class MovimientoTienda(
    val id: Long = 0,
    val usuarioId: Long,
    val sucursalId: Long,
    val cajaId: Long,
    val productoId: Long,
    val cantidad: Int,
    val fecha: Long = System.currentTimeMillis()
)


// diferencias entre stock general y ubicaciones
data class DiferenciaStockTienda(
    val sucursalId: Long,
    val productoId: Long,
    val stockGeneral: Int,
    val stockUbicaciones: Int
)

// posiciones de tienda
data class PosicionTienda(
    val id: Long = 0,
    val sucursalId: Long,
    val codigo: String,
    val zona: String,
    // RECEPCION, VENTAS, ALMACEN
    val categoria: String,
    // Categoría sugerida o General
    val activa: Boolean = true,
    val nombre: String = "",
    val tipo: String = "ESTANTERIA",
    val padreId: Long? = null
)

// stock por ubicacion
data class ExistenciaUbicacionTienda(
    val id: Long = 0,
    val sucursalId: Long,
    val productoId: Long,
    val posicionId: Long,
    val cantidad: Int
)

// movimientos de tienda
data class MovimientoUbicacionTienda(
    val id: Long = 0,
    val usuarioId: Long,
    val sucursalId: Long,
    val productoId: Long,
    val posicionOrigenId: Long? = null,
    val posicionDestinoId: Long,
    val cantidad: Int,
    val tipo: String,
    // RECEPCION_UBICACION, TRASLADO_TIENDA
    val cajaId: Long? = null,
    val fecha: Long = System.currentTimeMillis()
)

// solicitudes de reposicion de tienda
data class SolicitudReposicion(
    val id: Long = 0,
    val sucursalId: Long,
    val bodegaId: Long,
    val productoId: Long,
    val cantidad: Int,
    val solicitadoPor: Long,
    val fecha: Long = System.currentTimeMillis(),
    val estado: String = "PENDIENTE",
    val cajaId: Long? = null,
    val loteId: String? = null
)
