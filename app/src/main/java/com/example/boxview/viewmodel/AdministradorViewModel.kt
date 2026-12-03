package com.example.boxview.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.mensajeErrorUsuario
import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.*
import com.example.boxview.repository.InventarioRepository
import com.example.boxview.repository.PersonalRepository
import com.example.boxview.repository.ProductoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AdministradorViewModel(app: Application) : AndroidViewModel(app) {
    private val api = RetrofitService.api
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    private val personas = PersonalRepository(api, token)
    private val catalogo = ProductoRepository(api, token)
    private val inventario = InventarioRepository(api, token)

    var sucursalActiva by mutableStateOf<Sucursal?>(null)
        private set

    fun cerrarSesion() {
        sucursalActiva = null
    }

    fun sucursales(uid: Long) = DatosRemotos.observar(emptyList()) { api.sucursales(token.autorizacion()) }

    fun permiso(uid: Long, sid: Long) = DatosRemotos.observar(-1) {
        if (api.perfil(token.autorizacion()).let { it.id == uid && it.rol == "ADMIN_SUCURSAL" } &&
            api.sucursales(token.autorizacion()).any { it.id == sid }) 1 else 0
    }

    fun bodegas(sid: Long) = DatosRemotos.observar(emptyList()) { api.bodegas(token.autorizacion(), sid) }

    fun configuracion(sid: Long) = DatosRemotos.observar(null as ConfiguracionSucursal?) {
        api.sucursales(token.autorizacion()).firstOrNull { it.id == sid }?.let {
            ConfiguracionSucursal(it.id, it.bodegaPrincipalId)
        }
    }

    fun personal(sid: Long) = DatosRemotos.observar(emptyList<Usuario>()) {
        personas.listar(sid).map { it.usuario.comoUsuario() }
    }

    fun minimos(sid: Long) = DatosRemotos.observar(emptyList<MinimoSucursal>()) {
        catalogo.listarProductos(sid).mapNotNull { p -> p.minimoSucursal?.let { MinimoSucursal(sid, p.id, it) } }
    }

    fun historial(sid: Long) = DatosRemotos.observar(emptyList<EventoAdministrativo>()) {
        api.sucursales(token.autorizacion()).firstOrNull { it.id == sid }?.historial.orEmpty()
    }

    fun productos(sid: Long) = DatosRemotos.observar(emptyList()) { catalogo.listarProductos(sid) }

    fun preciosVenta(sid: Long) = DatosRemotos.observar(emptyList()) { inventario.detalleTienda(sid).precios }

    fun editarProductoCatalogo(
        admin: Usuario,
        sid: Long,
        productoId: Long,
        nombre: String,
        categoria: String,
        minimo: Int,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        catalogo.actualizarProducto(productoId, sid, ProductoRequest(nombre, categoria, minimo))
        "Producto actualizado"
    }

    fun configurarPrecioVenta(
        admin: Usuario?,
        productoId: Long,
        precio: Long,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        val sid = sucursalActiva?.id ?: error("Selecciona una sucursal")
        inventario.configurarPrecio(sid, productoId, precio)
        "Precio de venta actualizado"
    }

    fun elegirSucursal(admin: Usuario, sucursal: Sucursal, respuesta: (Boolean, String) -> Unit) = accion(respuesta) {
        require(admin.rol == "ADMIN_SUCURSAL") { "Administración requerida" }
        sucursalActiva = api.sucursales(token.autorizacion()).firstOrNull { it.id == sucursal.id }
            ?: error("Sucursal no autorizada")
        ""
    }

    fun crearBodega(
        admin: Usuario,
        sid: Long,
        nombre: String,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        api.crearBodega(token.autorizacion(), sid, BodegaRequest(nombre.trim()))
        "Bodega registrada"
    }

    fun renombrarBodega(
        admin: Usuario,
        sid: Long,
        bid: Long,
        nombre: String,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        api.actualizarBodega(token.autorizacion(), sid, bid, BodegaRequest(nombre.trim()))
        "Nombre actualizado"
    }

    fun cambiarEstadoBodega(
        admin: Usuario,
        sid: Long,
        bid: Long,
        activar: Boolean,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        val bodega = buscarBodega(sid, bid)
        api.actualizarBodega(token.autorizacion(), sid, bid, BodegaRequest(bodega.nombre, activa = activar))
        if (activar) "Bodega activada" else "Bodega desactivada"
    }

    fun elegirPrincipal(
        admin: Usuario,
        sid: Long,
        bid: Long,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        val bodega = buscarBodega(sid, bid)
        api.actualizarBodega(token.autorizacion(), sid, bid, BodegaRequest(bodega.nombre, principal = true))
        "Bodega principal actualizada"
    }

    fun crearEmpleado(
        admin: Usuario,
        sid: Long,
        nombre: String,
        correo: String,
        rut: String,
        clave: String,
        rol: String,
        bodegaId: Long?,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta, notificar = false) {
        personas.crear(sid, EmpleadoRequest(nombre.trim(), correo.trim(), rut, clave, rol,
            bodegas = listOfNotNull(bodegaId)))
        "Usuario creado y asignado"
    }

    fun editarEmpleado(
        admin: Usuario,
        sid: Long,
        uid: Long,
        nombre: String,
        correo: String,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        personas.actualizar(sid, uid, EmpleadoRequest(nombre.trim(), correo.trim()))
        "Datos actualizados"
    }

    fun activarEmpleado(
        admin: Usuario,
        sid: Long,
        uid: Long,
        activo: Boolean,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        val u = buscarEmpleado(sid, uid).usuario
        personas.actualizar(sid, uid, EmpleadoRequest(u.nombre, u.correo, activo = activo))
        if (activo) "Cuenta activada" else "Cuenta desactivada"
    }

    fun asignarOperadorBodega(
        admin: Usuario,
        sid: Long,
        uid: Long,
        bid: Long,
        quitar: Boolean,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        val e = buscarEmpleado(sid, uid)
        val bodegas = if (quitar) e.bodegas - bid else (e.bodegas + bid).distinct()
        personas.actualizar(sid, uid, EmpleadoRequest(e.usuario.nombre, e.usuario.correo, bodegas = bodegas))
        "Permiso actualizado"
    }

    fun reasignarJefeBodega(
        admin: Usuario,
        sid: Long,
        uid: Long,
        nuevaBodega: Long,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        val e = buscarEmpleado(sid, uid)
        personas.actualizar(sid, uid, EmpleadoRequest(e.usuario.nombre, e.usuario.correo, bodegas = listOf(nuevaBodega)))
        "Jefatura reasignada"
    }

    fun guardarMinimo(
        admin: Usuario,
        sid: Long,
        pid: Long,
        valor: Int?,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        api.configurarMinimo(token.autorizacion(), pid, sid, MinimoRequest(valor))
        "Stock mínimo guardado"
    }

    fun emitirRecuperacion(sid: Long, uid: Long, respuesta: (Boolean, String) -> Unit) = accion(respuesta, notificar = false) {
        personas.emitirRecuperacion(sid, uid).codigo
    }

    private suspend fun buscarEmpleado(sid: Long, uid: Long) =
        personas.listar(sid).firstOrNull { it.usuario.id == uid } ?: error("Cuenta inexistente")

    private suspend fun buscarBodega(sid: Long, bid: Long) =
        api.bodegas(token.autorizacion(), sid).firstOrNull { it.id == bid } ?: error("Bodega inexistente")

    private fun accion(
        respuesta: (Boolean, String) -> Unit,
        notificar: Boolean = true,
        operacion: suspend () -> String
    ) {
        viewModelScope.launch {
            try {
                val mensaje = operacion()
                DatosRemotos.actualizar()
                if (notificar) AvisosOperacion.confirmar(mensaje)
                respuesta(true, mensaje)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { respuesta(false, mensajeErrorUsuario(e, "No se pudo completar la operación")) }
        }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AdministradorViewModel(app) as T
    }
}
