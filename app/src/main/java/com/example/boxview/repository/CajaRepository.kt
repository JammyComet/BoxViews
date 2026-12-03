package com.example.boxview.repository

import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.remote.*

class CajaRepository(private val api: BoxViewApi, private val tokenDao: TokenDao) {
    private suspend fun autorizacion() = "Bearer " + (tokenDao.leer()?.takeIf { it.isNotBlank() } ?: error("Debes iniciar sesión"))

    suspend fun listar(bodegaId: Long, codigo: String? = null) = api.cajas(autorizacion(), bodegaId, codigo)

    suspend fun listarTienda(sucursalId: Long, codigo: String? = null) = api.cajas(autorizacion(), null, codigo, sucursalId)

    suspend fun crearOrden(datos: OrdenSalidaRequest) = api.crearOrden(autorizacion(), datos)

    suspend fun actualizarDespacho(id: Long, datos: EstadoDespachoRequest) = api.actualizarDespacho(autorizacion(), id, datos)

    suspend fun recibirTienda(
        id: Long,
        conteos: List<ConteoRecepcionRequest>,
        distribuciones: List<ConteoRecepcionRequest>,
        observacion: String
    ) =
        api.actualizarRecepcion(autorizacion(), id, RecepcionCajaRequest("RECIBIDA", conteos, distribuciones, observacion))

    suspend fun registrarLlegada(id: Long) = api.actualizarRecepcion(autorizacion(), id, RecepcionCajaRequest("EN_REVISION"))

    suspend fun guardarAvance(id: Long, conteos: List<ConteoRecepcionRequest>) = api.actualizarRecepcion(
        autorizacion(),
        id,
        RecepcionCajaRequest("AVANCE", conteos)
    )

    suspend fun confirmarRecepcion(id: Long, conteos: List<ConteoRecepcionRequest>) = api.actualizarRecepcion(
        autorizacion(),
        id,
        RecepcionCajaRequest("RECIBIDA", conteos)
    )
}
