package com.example.boxview.repository

import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.remote.*

class InventarioRepository(private val api: BoxViewApi, private val tokenDao: TokenDao) {
    private suspend fun autorizacion() = "Bearer " + (tokenDao.leer()?.takeIf { it.isNotBlank() } ?: error("Debes iniciar sesión"))

    suspend fun stockBodega(id: Long, historialCompleto: Boolean = false) =
        api.stockBodega(autorizacion(), id, historialCompleto)

    suspend fun stockTienda(id: Long) = api.stockTienda(autorizacion(), id).existencias

    suspend fun movimientos(id: Long) = stockBodega(id).movimientos

    suspend fun trasladar(id: Long, datos: TrasladoRequest) = api.trasladar(autorizacion(), id, datos)

    suspend fun detalleTienda(id: Long, historialCompleto: Boolean = false) =
        api.stockTienda(autorizacion(), id, historialCompleto)

    suspend fun configurarPrecio(sid: Long, pid: Long, precio: Long) =
        api.configurarPrecio(autorizacion(), sid, pid, PrecioVentaRequest(precio))

    suspend fun registrarSalida(sid: Long, datos: SalidaTiendaRequest) = api.registrarSalida(autorizacion(), sid, datos)

    suspend fun trasladarTienda(sid: Long, datos: TrasladoRequest) = api.trasladarTienda(autorizacion(), sid, datos)

    suspend fun campanias(tipo: String? = null, ubicacionId: Long? = null) = api.campanias(autorizacion(), tipo, ubicacionId)

    suspend fun abrirCampania(datos: CampaniaRequest) = api.abrirCampania(autorizacion(), datos)

    suspend fun actualizarCampania(id: Long, datos: ActualizacionCampaniaRequest) =
        api.actualizarCampania(autorizacion(), id, datos)
}
