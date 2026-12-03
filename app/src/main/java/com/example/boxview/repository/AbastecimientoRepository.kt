package com.example.boxview.repository

import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.remote.*

class AbastecimientoRepository(private val api: BoxViewApi, private val tokenDao: TokenDao) {
    private suspend fun autorizacion() = "Bearer " + (tokenDao.leer()?.takeIf { it.isNotBlank() } ?: error("Debes iniciar sesión"))

    suspend fun solicitudes(sucursalId: Long? = null, bodegaId: Long? = null) =
        api.solicitudesExternas(autorizacion(), sucursalId, bodegaId)

    suspend fun solicitar(datos: SolicitudExternaRequest) = api.crearSolicitudExterna(autorizacion(), datos)

    suspend fun cotizar(
        id: Long,
        proveedor: String,
        precios: Map<Long, Long>,
        observacion: String
    ) =
        api.actualizarEstadoSolicitud(autorizacion(), id, EstadoSolicitudRequest("EN_GERENCIA", observacion, proveedor, precios))

    suspend fun decidir(id: Long, aprobar: Boolean, motivo: String) = api.actualizarEstadoSolicitud(
        autorizacion(),
        id,
        EstadoSolicitudRequest(if (aprobar) "APROBADA" else "RECHAZADA", motivo)
    )

    suspend fun programar(id: Long, operadorId: Long) = api.actualizarEstadoSolicitud(
        autorizacion(),
        id,
        EstadoSolicitudRequest(
            "ENTREGA_PROGRAMADA",
            operadorId = operadorId
        )
    )
}
