package com.example.boxview.remoto

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

/** Contratos compatibles con boxview-backend, etapa 8. */
data class LoginServidorRequest(val correo: String, val contrasena: String)

data class SesionServidorResponse(
    val token: String,
    val tipo: String,
    val expiraEn: String,
    val usuarioId: Long,
    val correo: String,
    val rol: String,
    val sucursalId: Long?
)

data class UsuarioServidorResponse(val usuarioId: Long, val correo: String, val rol: String, val sucursalId: Long?)

data class EstadoServidorResponse(val aplicacion: String, val estado: String)

data class ProductoServidorResponse(
    val id: Long,
    val codigo: String,
    val nombre: String,
    val categoria: String,
    val minimo: Int,
    val qrVinculado: String?,
    val sucursalRegistroId: Long,
    val activo: Boolean
)

interface BoxViewApi {
    @GET("api/estado")
    suspend fun estado(): EstadoServidorResponse

    @POST("api/auth/login")
    suspend fun iniciarSesion(@Body datos: LoginServidorRequest): SesionServidorResponse

    @GET("api/auth/me")
    suspend fun perfil(@Header("Authorization") autorizacion: String): UsuarioServidorResponse

    @GET("api/productos")
    suspend fun catalogo(@Header("Authorization") autorizacion: String): List<ProductoServidorResponse>

    @POST("api/auth/logout")
    suspend fun cerrarSesion(@Header("Authorization") autorizacion: String)
}
