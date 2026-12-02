package com.example.boxview.remoto

import com.example.boxview.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/** Única sesión del proceso. El token queda en memoria, no en Room ni preferencias. */
class SesionServidorRepository(
    crearApi: () -> BoxViewApi = { CatalogoServidorRepository().conectar(BuildConfig.BOXVIEW_API_URL).second }
) {
    private val api by lazy(crearApi)
    private var actual: SesionServidorResponse? = null
    private var cierreConfirmado = true

    suspend fun iniciar(correo: String, clave: String): UsuarioServidorResponse {
        check(actual == null) { "Ya existe una sesión." }
        cierreConfirmado = true
        val respuesta = api.iniciarSesion(LoginServidorRequest(correo.trim(), clave))
        actual = respuesta
        try {
            require(respuesta.tipo == "Bearer" && respuesta.token.isNotBlank() && respuesta.usuarioId > 0) {
                "El servidor devolvió una sesión inválida."
            }
            require(respuesta.correo.equals(correo.trim(), ignoreCase = true)) { "La cuenta del servidor no coincide." }
            return verificar()
        } catch (e: Exception) {
            withContext(NonCancellable) { cerrar() }
            throw e
        }
    }

    suspend fun verificar(): UsuarioServidorResponse {
        val sesion = actual ?: error("No hay sesión activa.")
        val perfil = api.perfil("Bearer ${sesion.token}")
        require(perfil.usuarioId == sesion.usuarioId && perfil.correo.equals(sesion.correo, ignoreCase = true) &&
            perfil.rol == sesion.rol && perfil.sucursalId == sesion.sucursalId) {
            "Los permisos de la cuenta cambiaron. Inicia sesión nuevamente."
        }
        return perfil
    }

    // Las peticiones autenticadas reutilizan la sesión activa.
    suspend fun catalogo(): List<ProductoServidorResponse> =
        api.catalogo("Bearer ${checkNotNull(actual).token}")

    private fun autorizacion() = "Bearer ${checkNotNull(actual).token}"

    suspend fun catalogoAdministracion() = api.catalogoAdministracion(autorizacion(), true)
    suspend fun editarProducto(id: Long, datos: EditarProductoServidorRequest) = api.editarProducto(autorizacion(), id, datos)
    suspend fun desactivarProducto(id: Long) = api.desactivarProducto(autorizacion(), id)
    suspend fun reactivarProducto(id: Long) = api.reactivarProducto(autorizacion(), id)
    suspend fun estadoEmpleado(correo: String, activo: Boolean) =
        api.estadoEmpleado(autorizacion(), EstadoEmpleadoServidorRequest(correo, activo))
    suspend fun registrarEmpleado(correo: String, clave: String, rol: String) =
        api.registrarEmpleado(autorizacion(), AltaEmpleadoServidorRequest(correo, clave, rol))
    suspend fun restablecerEmpleado(correo: String,nueva: String) = api.restablecerEmpleado(autorizacion(), RestablecerEmpleadoAlta(correo,nueva))
    suspend fun cambiarClave(actual: String, nueva: String) = api.cambiarClave(autorizacion(), CambiarClaveServidorRequest(actual, nueva))

    suspend fun stock(sid: Long) = StockServidor(catalogo(), api.existencias(autorizacion(), sid), api.minimos(autorizacion(), sid))
    suspend fun guardarMinimo(sid: Long, pid: Long, valor: Int) = api.guardarMinimo(autorizacion(), sid, pid, MinimoAlta(valor))
    suspend fun restaurarMinimo(sid: Long, pid: Long) = api.restaurarMinimo(autorizacion(), sid, pid)
    suspend fun solicitudes(sid: Long) = api.solicitudes(autorizacion(), sid)
    suspend fun todasGerencia() = api.todasGerencia(autorizacion())
    suspend fun pendientes() = api.pendientes(autorizacion())
    suspend fun crearSolicitud(datos: SolicitudAlta) = api.crearSolicitud(autorizacion(), datos)
    suspend fun cotizar(id: Long, datos: CotizacionAlta) = api.cotizar(autorizacion(), id, datos)
    suspend fun decidir(id: Long, datos: DecisionAlta) = api.decidir(autorizacion(), id, datos)
    suspend fun programar(id: Long) = api.programar(autorizacion(), id, ProgramacionAlta(id))
    suspend fun llegada(id: Long) = api.llegada(autorizacion(), id, LlegadaAlta(""))
    suspend fun recepcion(id: Long) = api.recepcion(autorizacion(), id)
    suspend fun productosSolicitud(id: Long) = api.productosSolicitud(autorizacion(), id)
    suspend fun vincular(id: Long, pid: Long, qr: String) = api.vincular(autorizacion(), id, pid, QrAlta(qr))
    suspend fun confirmar(id: Long, datos: ConfirmacionAlta) = api.confirmar(autorizacion(), id, datos)

    /** Descartar primero la sesión local. Un fallo de red no significa revocación confirmada. */
    suspend fun cerrar(): Boolean {
        val anterior = actual ?: return cierreConfirmado
        actual = null
        cierreConfirmado = try {
            api.cerrarSesion("Bearer ${anterior.token}")
            true
        } catch (e: CancellationException) { throw e }
        catch (e: HttpException) { e.code() == 401 }
        catch (_: Exception) { false }
        return cierreConfirmado
    }
}
