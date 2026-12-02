package com.example.boxview.remoto

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.DELETE
import retrofit2.http.Path
import retrofit2.http.Query

/** Contratos REST de BoxView. */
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

data class RestablecerEmpleadoAlta(val correo: String,val nueva: String)
interface BoxViewApi {
    @PUT("api/auth/empleados/restablecer")
    suspend fun restablecerEmpleado(@Header("Authorization") token: String,@Body datos: RestablecerEmpleadoAlta)

    @GET("api/sucursales/{sid}/minimos")
    suspend fun minimos(@Header("Authorization") token: String, @Path("sid") sid: Long): List<MinimoServidor>
    @PUT("api/sucursales/{sid}/minimos/{pid}")
    suspend fun guardarMinimo(@Header("Authorization") token: String, @Path("sid") sid: Long, @Path("pid") pid: Long, @Body datos: MinimoAlta)
    @DELETE("api/sucursales/{sid}/minimos/{pid}")
    suspend fun restaurarMinimo(@Header("Authorization") token: String, @Path("sid") sid: Long, @Path("pid") pid: Long)

    @GET("api/sucursales/{id}/existencias")
    suspend fun existencias(@Header("Authorization") token: String, @Path("id") sid: Long): List<ExistenciaServidor>
    @GET("api/solicitudes")
    suspend fun solicitudes(@Header("Authorization") token: String, @Query("sucursalId") sid: Long): List<SolicitudServidor>
    @GET("api/solicitudes/gerencia/todas")
    suspend fun todasGerencia(@Header("Authorization") token: String): List<SolicitudServidor>
    @GET("api/solicitudes/gerencia/pendientes")
    suspend fun pendientes(@Header("Authorization") token: String): List<SolicitudServidor>
    @POST("api/solicitudes")
    suspend fun crearSolicitud(@Header("Authorization") token: String, @Body datos: SolicitudAlta): SolicitudServidor
    @PUT("api/solicitudes/{id}/cotizacion")
    suspend fun cotizar(@Header("Authorization") token: String, @Path("id") id: Long, @Body datos: CotizacionAlta): SolicitudServidor
    @PUT("api/solicitudes/{id}/decision")
    suspend fun decidir(@Header("Authorization") token: String, @Path("id") id: Long, @Body datos: DecisionAlta): SolicitudServidor
    @PUT("api/solicitudes/{id}/programacion")
    suspend fun programar(@Header("Authorization") token: String, @Path("id") id: Long, @Body datos: ProgramacionAlta): EntregaServidor
    @POST("api/solicitudes/{id}/llegada")
    suspend fun llegada(@Header("Authorization") token: String, @Path("id") id: Long, @Body datos: LlegadaAlta): RecepcionServidor
    @GET("api/solicitudes/{id}/recepcion")
    suspend fun recepcion(@Header("Authorization") token: String, @Path("id") id: Long): RecepcionServidor
    @GET("api/solicitudes/{id}/productos")
    suspend fun productosSolicitud(@Header("Authorization") token: String, @Path("id") id: Long): List<ProductoSolicitudServidor>
    @PUT("api/solicitudes/{id}/productos/{pid}/qr")
    suspend fun vincular(@Header("Authorization") token: String, @Path("id") id: Long, @Path("pid") pid: Long, @Body datos: QrAlta): ProductoSolicitudServidor
    @POST("api/solicitudes/{id}/recepcion")
    suspend fun confirmar(@Header("Authorization") token: String, @Path("id") id: Long, @Body datos: ConfirmacionAlta): RecepcionServidor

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
