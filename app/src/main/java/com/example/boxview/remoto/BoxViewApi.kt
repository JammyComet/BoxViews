package com.example.boxview.remoto

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.DELETE
import retrofit2.http.Path
import retrofit2.http.Query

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

data class EditarProductoServidorRequest(val nombre: String, val categoria: String, val minimo: Int)
data class EstadoEmpleadoServidorRequest(val correo: String, val activo: Boolean)
data class AltaEmpleadoServidorRequest(val correo: String, val contrasena: String, val rol: String)
data class CambiarClaveServidorRequest(val actual: String, val nueva: String)

interface BoxViewApi {
    @GET("api/estado")
    suspend fun estado(): EstadoServidorResponse

    @POST("api/auth/login")
    suspend fun iniciarSesion(@Body datos: LoginServidorRequest): SesionServidorResponse

    @GET("api/auth/me")
    suspend fun perfil(@Header("Authorization") autorizacion: String): UsuarioServidorResponse

    @GET("api/productos")
    suspend fun catalogo(@Header("Authorization") autorizacion: String): List<ProductoServidorResponse>

    @GET("api/productos")
    suspend fun catalogoAdministracion(@Header("Authorization") autorizacion: String,
        @Query("incluirInactivos") incluirInactivos: Boolean): List<ProductoServidorResponse>

    @PUT("api/productos/{id}")
    suspend fun editarProducto(@Header("Authorization") autorizacion: String, @Path("id") id: Long,
        @Body datos: EditarProductoServidorRequest): ProductoServidorResponse

    @DELETE("api/productos/{id}")
    suspend fun desactivarProducto(@Header("Authorization") autorizacion: String, @Path("id") id: Long)

    @PUT("api/productos/{id}/reactivar")
    suspend fun reactivarProducto(@Header("Authorization") autorizacion: String, @Path("id") id: Long): ProductoServidorResponse

    @POST("api/auth/empleados")
    suspend fun registrarEmpleado(@Header("Authorization") autorizacion: String, @Body datos: AltaEmpleadoServidorRequest)

    @PUT("api/auth/empleados/estado")
    suspend fun estadoEmpleado(@Header("Authorization") autorizacion: String, @Body datos: EstadoEmpleadoServidorRequest)

    @PUT("api/auth/contrasena")
    suspend fun cambiarClave(@Header("Authorization") autorizacion: String, @Body datos: CambiarClaveServidorRequest)

    @POST("api/auth/logout")
    suspend fun cerrarSesion(@Header("Authorization") autorizacion: String)
}
