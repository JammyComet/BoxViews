package com.example.boxview.repository

import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.remote.*

class ReposicionRepository(private val api: BoxViewApi, private val tokenDao: TokenDao) {
    private suspend fun autorizacion() = "Bearer " + (tokenDao.leer()?.takeIf { it.isNotBlank() } ?: error("Debes iniciar sesión"))

    suspend fun listar(sid: Long? = null, bid: Long? = null) = api.reposiciones(autorizacion(), sid, bid)

    suspend fun crear(datos: ReposicionRequest) = api.crearReposicion(autorizacion(), datos)

    suspend fun cancelar(id: Long) = api.cancelarReposicion(autorizacion(), id)
}
