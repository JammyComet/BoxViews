package com.example.boxview.repository

import com.example.boxview.modelo.Producto
import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.remote.BoxViewApi
import com.example.boxview.modelo.remote.ProductoRequest

class ProductoRepository(private val api: BoxViewApi, private val tokenDao: TokenDao) {
    private suspend fun autorizacion(): String = "Bearer " + (tokenDao.leer()?.takeIf { it.isNotBlank() } ?: error("Debes iniciar sesión"))

    suspend fun listarProductos(sid: Long): List<Producto> = api.productos(autorizacion(), sid)

    suspend fun actualizarProducto(id: Long, sid: Long, datos: ProductoRequest): Producto =
        api.actualizarProducto(autorizacion(), id, sid, datos)

    suspend fun vincularQr(id: Long, bodegaId: Long, qr: String): Producto = api.vincularQr(
        autorizacion(),
        id,
        bodegaId,
        com.example.boxview.modelo.remote.QrProductoRequest(qr)
    )
}
