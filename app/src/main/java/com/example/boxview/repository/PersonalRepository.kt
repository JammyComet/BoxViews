package com.example.boxview.repository

import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.remote.*

class PersonalRepository(private val api: BoxViewApi, private val tokenDao: TokenDao) {
    private suspend fun autorizacion() = "Bearer " + (tokenDao.leer()?.takeIf { it.isNotBlank() } ?: error("Debes iniciar sesión"))

    suspend fun listar(sid: Long) = api.personal(autorizacion(), sid)

    suspend fun crear(sid: Long, datos: EmpleadoRequest) = api.crearEmpleado(autorizacion(), sid, datos)

    suspend fun actualizar(sid: Long, uid: Long, datos: EmpleadoRequest) = api.actualizarEmpleado(autorizacion(), sid, uid, datos)

    suspend fun emitirRecuperacion(sid: Long, uid: Long) = api.emitirRecuperacion(autorizacion(), sid, uid)
}
