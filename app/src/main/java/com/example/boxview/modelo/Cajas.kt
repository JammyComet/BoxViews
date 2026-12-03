package com.example.boxview.modelo

// Modelo: Entidades de cajas y sus detalles.

// datos de la caja
data class Caja(
    val id: Long,
    val codigo: String,
    val tipo: String,
    // INGRESO o SALIDA
    val origen: String,
    val bodegaOrigenId: Long,
    val bodegaDestinoId: Long,
    val solicitadoPor: String,
    val asignadoA: Long,
    val estado: String,
    // ESPERADA, ORDEN_ASIGNADA, EN_TRANSITO, EN_REVISION (llegó), RECIBIDA, CON_DIFERENCIA
    val preparadoPor: Long? = null,
    val revisorId: Long? = null,
    val fecha: Long = System.currentTimeMillis(),
    val sucursalDestinoId: Long? = null // Para salidas hacia tienda; bodegaDestinoId conserva ingresos de proveedor
)

data class DetalleCaja(
    val id: Long = 0,
    val cajaId: Long,
    val productoId: Long,
    val cantidadEsperada: Int,
    val cantidadVerificada: Int = 0,
    // preparado en origen
    val posicionId: Long? = null,
    // posición de origen
    val cantidadRecibida: Int = 0,
    // unidades aceptadas e ingresadas
    val posicionDestinoId: Long? = null,
    val cantidadContadaFisica: Int? = null // unidades verificadas antes de aceptar
)

data class EventoCaja(
    val id: Long = 0,
    val cajaId: Long,
    val usuarioId: Long,
    val accion: String,
    val observacion: String = "",
    val fecha: Long = System.currentTimeMillis()
)

// diferencias de recepcion
data class IncidenciaCaja(
    val id: Long = 0,
    val cajaId: Long,
    val productoId: Long,
    val esperado: Int,
    val contado: Int,
    val estado: String = "PENDIENTE",
    val fecha: Long = System.currentTimeMillis()
)
