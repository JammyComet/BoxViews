package com.example.boxview.repository

import com.example.boxview.modelo.TokenDao
import com.example.boxview.modelo.TokenSesion
import com.example.boxview.modelo.remote.*
import kotlinx.coroutines.CancellationException

interface AuthRepository {
    suspend fun ingresar(correo: String, clave: String): Result<UsuarioResponse>

    suspend fun cerrarSesion()
}

class AuthRepositoryImpl(private val api: BoxViewApi, private val tokenDao: TokenDao): AuthRepository {
    override suspend fun ingresar(correo: String, clave: String): Result<UsuarioResponse> = try {
        val respuesta = api.ingresar(LoginRequest(correo.trim(), clave))
        require(respuesta.token.isNotBlank()) { "El servidor no devolvió un token" }
        tokenDao.guardar(TokenSesion(token = respuesta.token))
        Result.success(respuesta.usuario)
    } catch (e: CancellationException) { throw e }
      catch (e: Exception) { Result.failure(e) }

    override suspend fun cerrarSesion() {
        tokenDao.borrar()
    }

    suspend fun perfil() = api.perfil(tokenDao.autorizacion())

    suspend fun actualizarPerfil(datos: PerfilRequest) = api.actualizarPerfil(tokenDao.autorizacion(), datos)

    suspend fun recuperarClave(datos: RecuperacionRequest) = api.recuperarClave(datos)
}
