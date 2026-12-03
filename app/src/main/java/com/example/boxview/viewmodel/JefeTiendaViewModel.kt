package com.example.boxview.viewmodel

// Lógica: Reposición y acciones del jefe de tienda.
import com.example.boxview.mensajeErrorUsuario
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.*
import com.example.boxview.repository.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class JefeTiendaViewModel(app: Application) : AndroidViewModel(app) {
    // Conexion con la capa de datos.
    private val api = RetrofitService.api
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    private val personas = PersonalRepository(api, token)
    private val inventario = InventarioRepository(api, token)
    private val cajas = CajaRepository(api, token)
    private val reposiciones = ReposicionRepository(api, token)

    // estados de los formularios
    private val _reposicion = MutableStateFlow(FormularioReposicionTiendaModel())
    val reposicion: StateFlow<FormularioReposicionTiendaModel> = _reposicion.asStateFlow()
    private val _trabajador = MutableStateFlow(FormularioTrabajadorTiendaModel())
    val trabajador: StateFlow<FormularioTrabajadorTiendaModel> = _trabajador.asStateFlow()

    fun cambiarBodega(id: Long?) {
        _reposicion.update { it.copy(bodegaId = id) }
    }

    fun cambiarProducto(id: Long?) {
        _reposicion.update { it.copy(productoId = id) }
    }

    fun cambiarCantidad(texto: String) {
        if (texto.isEmpty() || (texto.all(Char::isDigit) && texto.length <= 6))
            _reposicion.update { it.copy(cantidad = texto) }
    }

    fun agregarLineaReposicion(productoId: Long, cantidad: Int) {
        if (cantidad !in 1..100000) return
        _reposicion.update { actual ->
            if (actual.lineas.any { it.productoId == productoId }) actual
            else actual.copy(lineas = actual.lineas + LineaReposicionTiendaModel(productoId, cantidad.toString()))
        }
    }

    fun cargarSugerencias(sugerencias: List<Pair<Long, Int>>) {
        _reposicion.update { actual ->
            val nuevas = sugerencias.filter { (pid, n) ->
                n in 1..100000 && actual.lineas.none { it.productoId == pid }
            }.map { (pid, n) -> LineaReposicionTiendaModel(pid, n.toString()) }
            actual.copy(lineas = actual.lineas + nuevas)
        }
    }

    fun cambiarCantidadLinea(productoId: Long, texto: String) {
        if (texto.isNotEmpty() && (!texto.all(Char::isDigit) || texto.length > 6)) return
        _reposicion.update { actual ->
            actual.copy(lineas = actual.lineas.map {
                if (it.productoId == productoId) it.copy(cantidad = texto) else it
            })
        }
    }

    fun quitarLineaReposicion(productoId: Long) {
        _reposicion.update { actual -> actual.copy(lineas = actual.lineas.filterNot { it.productoId == productoId }) }
    }

    fun reiniciarReposicion() {
        _reposicion.value = FormularioReposicionTiendaModel()
    }

    fun cambiarNombre(texto: String) {
        _trabajador.update { it.copy(nombre = texto) }
    }

    fun cambiarCorreo(texto: String) {
        _trabajador.update { it.copy(correo = texto) }
    }

    fun cambiarRut(texto: String) {
        _trabajador.update { it.copy(rut = texto) }
    }

    fun cambiarClave(texto: String) {
        _trabajador.update { it.copy(clave = texto) }
    }

    fun reiniciarTrabajador() {
        _trabajador.value = FormularioTrabajadorTiendaModel()
    }

    fun cerrarSesion() {
        reiniciarReposicion();
        reiniciarTrabajador()
    }

    // Solicitudes observadas por la jefatura.
    fun solicitudes(sid: Long) =
        DatosRemotos.observar(emptyList<SolicitudReposicion>()) { reposiciones.listar(sid = sid) }

    fun productosEnReposicion(sid: Long) = DatosRemotos.observar(emptyList<Long>()) {
        val enCamino = cajas.listarTienda(sid).associate { it.caja.id to it.caja.estado }
        reposiciones.listar(sid = sid).filter {
            it.estado == "PENDIENTE" || it.estado == "ATENDIDA" &&
                enCamino[it.cajaId] !in setOf("RECIBIDA", "CON_DIFERENCIA", "CANCELADA")
        }.map { it.productoId }.distinct()
    }

    fun bodegas(sid: Long) = DatosRemotos.observar(emptyList<Bodega>()) {
        api.bodegas(token.autorizacion(), sid).filter { it.activa }
    }

    fun equipo(sid: Long) = DatosRemotos.observar(emptyList<Usuario>()) {
        trabajadoresSucursal(sid).filter { sid in it.sucursales && it.usuario.activo }.map { it.usuario.comoUsuario() }
    }

    fun trabajadores(sid: Long) = DatosRemotos.observar(emptyList<Usuario>()) {
        trabajadoresSucursal(sid).filter { it.sucursales.isEmpty() && it.usuario.activo }.map { it.usuario.comoUsuario() }
    }

    fun solicitarReposicion(
        jefe: Usuario,
        sid: Long,
        bodegaId: Long,
        productoId: Long,
        cantidad: Int,
        respuesta: (Boolean, String) -> Unit
    ) =
        solicitarPedido(jefe, sid, bodegaId, listOf(LineaReposicionTiendaModel(productoId, cantidad.toString())), respuesta)

    fun solicitarPedido(
        jefe: Usuario,
        sid: Long,
        bodegaId: Long,
        lineas: List<LineaReposicionTiendaModel>,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        reposiciones.crear(ReposicionRequest(
            sid,
            bodegaId,
            lineas.map {
            LineaReposicionRequest(it.productoId, it.cantidad.toIntOrNull() ?: 0)
        }
        ))
        "Solicitud de reposición enviada"
    }

    fun cancelarReposicion(
        jefe: Usuario,
        sid: Long,
        id: Long,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        reposiciones.cancelar(id)
        "Solicitud cancelada"
    }

    fun crearTrabajador(
        jefe: Usuario,
        sid: Long,
        nombre: String,
        correo: String,
        rut: String,
        clave: String,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta, notificar = false) {
        personas.crear(sid, EmpleadoRequest(nombre.trim(), correo.trim(), rut, clave, "TRABAJADOR_TIENDA"))
        "Trabajador registrado y asignado a la tienda"
    }

    fun asignarTrabajador(
        jefe: Usuario,
        sid: Long,
        uid: Long,
        respuesta: (Boolean, String) -> Unit
    ) =
        asignar(sid, uid, true, respuesta)

    fun quitarTrabajador(
        jefe: Usuario,
        sid: Long,
        uid: Long,
        respuesta: (Boolean, String) -> Unit
    ) =
        asignar(sid, uid, false, respuesta)

    fun revisarIncidencia(
        jefe: Usuario,
        sid: Long,
        incidencia: IncidenciaCaja,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        api.revisarIncidencia(
            token.autorizacion(),
            incidencia.cajaId,
            incidencia.id,
            IncidenciaRequest("Diferencia revisada por jefatura.")
        )
        "Incidencia revisada"
    }

    fun crearUbicacionJerarquica(
        jefe: Usuario,
        sid: Long,
        nombre: String,
        tipo: String,
        padreId: Long?,
        zona: String,
        categoria: String,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        val padre = padreId?.let { buscarUbicacion(sid, it) }
        api.crearUbicacionTienda(
            token.autorizacion(),
            sid,
            UbicacionRequest(codigoUbicacion(), nombre, tipo, padreId, padre?.categoria ?: categoria, zona)
        )
        "Ubicación creada"
    }

    fun cambiarUbicacion(
        jefe: Usuario,
        sid: Long,
        id: Long,
        activar: Boolean,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        val p = buscarUbicacion(sid, id)
        api.actualizarUbicacionTienda(
            token.autorizacion(),
            sid,
            id,
            UbicacionRequest(p.codigo, p.etiqueta(), p.tipo, p.padreId, p.categoria, p.zona, activar)
        )
        if (activar) "Ubicación activada" else "Ubicación desactivada"
    }

    fun renombrarUbicacionTienda(
        jefe: Usuario,
        sid: Long,
        id: Long,
        nombre: String,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        val p = buscarUbicacion(sid, id)
        api.actualizarUbicacionTienda(
            token.autorizacion(),
            sid,
            id,
            UbicacionRequest(p.codigo, nombre, p.tipo, p.padreId, p.categoria, p.zona, p.activa)
        )
        "Nombre actualizado"
    }

    private suspend fun buscarUbicacion(sid: Long, id: Long) =
        inventario.detalleTienda(sid).posiciones.firstOrNull { it.id == id } ?: error("Ubicación inexistente")

    private suspend fun trabajadoresSucursal(sid: Long) = personas.listar(sid).filter { it.usuario.rol == "TRABAJADOR_TIENDA" }

    private fun asignar(
        sid: Long,
        uid: Long,
        asignar: Boolean,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        val e = trabajadoresSucursal(sid).firstOrNull { it.usuario.id == uid } ?: error("Trabajador no encontrado")
        personas.actualizar(sid, uid, EmpleadoRequest(e.usuario.nombre, e.usuario.correo, tiendaAsignada = asignar))
        if (asignar) "Trabajador asignado" else "Asignación retirada"
    }

    private fun realizar(
        respuesta: (Boolean, String) -> Unit,
        notificar: Boolean = true,
        tarea: suspend () -> String
    ) {
        viewModelScope.launch {
            try {
                val mensaje = tarea()
                DatosRemotos.actualizar()
                if (notificar) AvisosOperacion.confirmar(mensaje)
                respuesta(true, mensaje)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { respuesta(false, mensajeErrorUsuario(e, "No se pudo completar la operación")) }
        }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = JefeTiendaViewModel(app) as T
    }
}
