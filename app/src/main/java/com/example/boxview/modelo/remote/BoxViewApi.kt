package com.example.boxview.modelo.remote

import com.example.boxview.modelo.Bodega
import com.example.boxview.modelo.Producto
import com.example.boxview.modelo.Sucursal
import com.example.boxview.modelo.ExistenciaTienda
import com.example.boxview.modelo.Movimiento
import retrofit2.http.*

interface BoxViewApi {
    @POST("api/auth/login")
    suspend fun ingresar(@Body datos: LoginRequest): LoginResponse

    @GET("api/auth/perfil")
    suspend fun perfil(@Header("Authorization") token: String): UsuarioResponse

    @PUT("api/auth/perfil")
    suspend fun actualizarPerfil(
        @Header("Authorization") token: String,
        @Body datos: PerfilRequest
    ): PerfilActualizadoResponse

    @GET("api/sucursales")
    suspend fun sucursales(@Header("Authorization") token: String): List<Sucursal>

    @GET("api/sucursales/{sid}/bodegas")
    suspend fun bodegas(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long
    ): List<Bodega>

    @GET("api/productos")
    suspend fun productos(
        @Header("Authorization") token: String,
        @Query("sucursalId") sid: Long
    ): List<Producto>

    @PUT("api/productos/{id}")
    suspend fun actualizarProducto(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Query("sucursalId") sid: Long,
        @Body datos: ProductoRequest
    ): Producto

    @GET("api/inventario/bodegas/{id}")
    suspend fun stockBodega(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Query("historialCompleto") historialCompleto: Boolean = false
    ): StockBodegaResponse

    @GET("api/inventario/tiendas/{id}")
    suspend fun stockTienda(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Query("historialCompleto") historialCompleto: Boolean = false
    ): TiendaResponse

    @POST("api/inventario/bodegas/{id}/traslados")
    suspend fun trasladar(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: TrasladoRequest
    ): Movimiento

    @GET("api/solicitudes-externas")
    suspend fun solicitudesExternas(
        @Header("Authorization") token: String,
        @Query("sucursalId") sid: Long? = null,
        @Query("bodegaId") bid: Long? = null
    ): List<SolicitudExternaResponse>

    @POST("api/solicitudes-externas")
    suspend fun crearSolicitudExterna(
        @Header("Authorization") token: String,
        @Body datos: SolicitudExternaRequest
    ): SolicitudExternaResponse

    @PUT("api/solicitudes-externas/{id}/estado")
    suspend fun actualizarEstadoSolicitud(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: EstadoSolicitudRequest
    ): SolicitudExternaResponse

    @GET("api/cajas")
    suspend fun cajas(
        @Header("Authorization") token: String,
        @Query("bodegaId") bid: Long?,
        @Query("codigo") codigo: String? = null,
        @Query("sucursalId") sid: Long? = null
    ): List<CajaResponse>

    @POST("api/cajas/ordenes")
    suspend fun crearOrden(
        @Header("Authorization") token: String,
        @Body datos: OrdenSalidaRequest
    ): com.example.boxview.modelo.Caja

    @PUT("api/cajas/{id}/despacho")
    suspend fun actualizarDespacho(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: EstadoDespachoRequest
    ): com.example.boxview.modelo.Caja

    @PUT("api/cajas/{id}/recepcion")
    suspend fun actualizarRecepcion(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: RecepcionCajaRequest
    ): CajaResponse

    @PUT("api/productos/{id}/qr")
    suspend fun vincularQr(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Query("bodegaId") bid: Long,
        @Body datos: QrProductoRequest
    ): Producto

    @GET("api/sucursales/{sid}/personal")
    suspend fun personal(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long
    ): List<EmpleadoResponse>

    @POST("api/sucursales/{sid}/personal")
    suspend fun crearEmpleado(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Body datos: EmpleadoRequest
    ): EmpleadoResponse

    @PUT("api/sucursales/{sid}/personal/{uid}")
    suspend fun actualizarEmpleado(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Path("uid") uid: Long,
        @Body datos: EmpleadoRequest
    ): EmpleadoResponse

    @GET("api/reposiciones")
    suspend fun reposiciones(
        @Header("Authorization") token: String,
        @Query("sucursalId") sid: Long? = null,
        @Query("bodegaId") bid: Long? = null
    ): List<com.example.boxview.modelo.SolicitudReposicion>

    @POST("api/reposiciones")
    suspend fun crearReposicion(
        @Header("Authorization") token: String,
        @Body datos: ReposicionRequest
    ): List<com.example.boxview.modelo.SolicitudReposicion>

    @DELETE("api/reposiciones/{id}")
    suspend fun cancelarReposicion(
        @Header("Authorization") token: String,
        @Path("id") id: Long
    )

    @PUT("api/inventario/tiendas/{sid}/precios/{pid}")
    suspend fun configurarPrecio(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Path("pid") pid: Long,
        @Body datos: PrecioVentaRequest
    ): com.example.boxview.modelo.PrecioVentaSucursal

    @POST("api/inventario/tiendas/{sid}/salidas")
    suspend fun registrarSalida(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Body datos: SalidaTiendaRequest
    ): com.example.boxview.modelo.SalidaTienda

    @POST("api/inventario/tiendas/{sid}/traslados")
    suspend fun trasladarTienda(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Body datos: TrasladoRequest
    ): com.example.boxview.modelo.MovimientoUbicacionTienda

    @POST("api/auth/recuperacion")
    suspend fun recuperarClave(@Body datos: RecuperacionRequest)

    @POST("api/sucursales/{sid}/personal/{uid}/recuperacion")
    suspend fun emitirRecuperacion(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Path("uid") uid: Long
    ): CodigoRecuperacion

    @POST("api/sucursales/{sid}/bodegas")
    suspend fun crearBodega(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Body datos: BodegaRequest
    ): Bodega

    @PUT("api/sucursales/{sid}/bodegas/{bid}")
    suspend fun actualizarBodega(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Path("bid") bid: Long,
        @Body datos: BodegaRequest
    ): Bodega

    @POST("api/inventario/bodegas/{bid}/ubicaciones")
    suspend fun crearUbicacionBodega(
        @Header("Authorization") token: String,
        @Path("bid") bid: Long,
        @Body datos: UbicacionRequest
    ): com.example.boxview.modelo.Posicion

    @PUT("api/inventario/bodegas/{bid}/ubicaciones/{id}")
    suspend fun actualizarUbicacionBodega(
        @Header("Authorization") token: String,
        @Path("bid") bid: Long,
        @Path("id") id: Long,
        @Body datos: UbicacionRequest
    ): com.example.boxview.modelo.Posicion

    @POST("api/inventario/tiendas/{sid}/ubicaciones")
    suspend fun crearUbicacionTienda(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Body datos: UbicacionRequest
    ): com.example.boxview.modelo.PosicionTienda

    @PUT("api/inventario/tiendas/{sid}/ubicaciones/{id}")
    suspend fun actualizarUbicacionTienda(
        @Header("Authorization") token: String,
        @Path("sid") sid: Long,
        @Path("id") id: Long,
        @Body datos: UbicacionRequest
    ): com.example.boxview.modelo.PosicionTienda

    @GET("api/inventarios-mensuales")
    suspend fun campanias(
        @Header("Authorization") token: String,
        @Query("tipo") tipo: String? = null,
        @Query("ubicacionId") ubicacionId: Long? = null
    ): List<CampaniaResponse>

    @POST("api/inventarios-mensuales")
    suspend fun abrirCampania(@Header("Authorization") token: String, @Body datos: CampaniaRequest): CampaniaResponse

    @PUT("api/inventarios-mensuales/{id}")
    suspend fun actualizarCampania(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Body datos: ActualizacionCampaniaRequest
    ): CampaniaResponse

    @PUT("api/productos/{id}/minimo")
    suspend fun configurarMinimo(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Query("sucursalId") sid: Long,
        @Body datos: MinimoRequest
    )

    @PUT("api/cajas/{id}/incidencias/{iid}")
    suspend fun revisarIncidencia(
        @Header("Authorization") token: String,
        @Path("id") id: Long,
        @Path("iid") incidenciaId: Long,
        @Body datos: IncidenciaRequest
    ): com.example.boxview.modelo.IncidenciaCaja
}
