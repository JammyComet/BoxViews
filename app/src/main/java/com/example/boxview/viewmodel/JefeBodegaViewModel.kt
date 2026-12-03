package com.example.boxview.viewmodel

// Lógica: Órdenes, stock e inventarios del jefe de bodega.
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

class JefeBodegaViewModel(app: Application) : AndroidViewModel(app) {
    // Conexion con la capa de datos.
    private val api = RetrofitService.api
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    private val personas = PersonalRepository(api, token)
    private val inventario = InventarioRepository(api, token)
    private val cajas = CajaRepository(api, token)
    private val reposiciones = ReposicionRepository(api, token)

    data class LineaOrden(val productoId: Long, val cantidad: Int)

    // estados de los formularios
    private val _formularioOrden = MutableStateFlow(FormularioOrdenModel())
    val formularioOrden: StateFlow<FormularioOrdenModel> = _formularioOrden.asStateFlow()

    fun prepararOrden(bodegaId: Long) {
        if (_formularioOrden.value.bodegaId != bodegaId) {
            _formularioOrden.value = FormularioOrdenModel(bodegaId = bodegaId)
        }
    }

    fun elegirDestinoOrden(id: Long?) {
        _formularioOrden.update { it.copy(destino = id) }
    }

    fun elegirOperadorOrden(id: Long?) {
        _formularioOrden.update { it.copy(operador = id) }
    }

    fun quitarProductoOrden(idFila: Int) {
        _formularioOrden.update { estado ->
            if (estado.filas.size <= 1) estado
            else estado.copy(filas = estado.filas.filterNot { it.id == idFila })
        }
    }

    fun elegirProductoOrden(idFila: Int, productoId: Long?) {
        _formularioOrden.update { estado ->
            estado.copy(filas = estado.filas.map { f ->
                if (f.id == idFila) f.copy(productoId = productoId, cantidad = "") else f
            })
        }
    }

    fun cambiarCantidadOrden(idFila: Int, cantidad: String) {
        val limpia = cantidad.filter(Char::isDigit).take(6)
        _formularioOrden.update { estado ->
            estado.copy(filas = estado.filas.map { f ->
                if (f.id == idFila) f.copy(cantidad = limpia) else f
            })
        }
    }

    fun anadirProductoOrden() {
        _formularioOrden.update { estado ->
            estado.copy(filas = estado.filas + FilaOrdenNueva(estado.siguienteFila),
                siguienteFila = estado.siguienteFila + 1)
        }
    }

    fun reiniciarOrden() {
        _formularioOrden.update { FormularioOrdenModel(bodegaId = it.bodegaId) }
    }

    private val _formularioOperador = MutableStateFlow(FormularioOperadorModel())
    val formularioOperador: StateFlow<FormularioOperadorModel> = _formularioOperador.asStateFlow()

    fun cambiarNombreOperador(nombre: String) {
        _formularioOperador.update { it.copy(nombre = nombre) }
    }

    fun cambiarCorreoOperador(correo: String) {
        _formularioOperador.update { it.copy(correo = correo) }
    }

    fun cambiarRutOperador(rut: String) {
        _formularioOperador.update { it.copy(rut = rut) }
    }

    fun cambiarClaveOperador(clave: String) {
        _formularioOperador.update { it.copy(clave = clave) }
    }

    fun reiniciarFormularioOperador() {
        _formularioOperador.value = FormularioOperadorModel()
    }

    fun cerrarSesion() {
        _formularioOrden.value = FormularioOrdenModel()
        reiniciarFormularioOperador()
    }



    private val catalogo = ProductoRepository(api, token)
    private val compras = AbastecimientoRepository(api, token)

    fun operadores(bodega: Long) = DatosRemotos.observar(emptyList<Usuario>()) {
        personalBodega(bodega).filter { bodega in it.bodegas && it.usuario.activo }.map { it.usuario.comoUsuario() }
    }

    fun todosOperadores(bid: Long) = DatosRemotos.observar(emptyList<Usuario>()) {
        personalBodega(bid).filter { bid !in it.bodegas && it.usuario.activo }.map { it.usuario.comoUsuario() }
    }

    fun ordenes(bodega: Long) = DatosRemotos.observar(emptyList<Caja>()) {
        cajas.listar(bodega).map { it.caja }.filter { it.tipo == "SALIDA" }
    }

    fun compromisos(bodega: Long) = DatosRemotos.observar(emptyList<CompromisoProducto>()) {
        inventario.stockBodega(bodega).compromisos
    }

    fun inventariosGenerales(bodega: Long) = DatosRemotos.observar(emptyList<CampaniaResponse>()) {
        inventario.campanias("BODEGA", bodega)
    }

    fun incidencias(bodega: Long) = DatosRemotos.observar(emptyList<IncidenciaCaja>()) {
        cajas.listar(bodega).filter { it.caja.tipo == "INGRESO" }.flatMap { it.incidencias }
    }

    fun cajasDestino(bodega: Long) = DatosRemotos.observar(emptyList<Caja>()) {
        cajas.listar(bodega).map { it.caja }.filter { it.tipo == "INGRESO" }
    }

    fun tiendasAbastecidas(bodega: Long) = DatosRemotos.observar(emptyList<Sucursal>()) {
        val sede = sucursalDeBodega(bodega)
        api.sucursales(token.autorizacion()).filter { it.id == sede }
    }

    fun stockTienda(sucursalId: Long) = DatosRemotos.observar(emptyList<ExistenciaTienda>()) {
        if (sucursalId > 0) inventario.stockTienda(sucursalId) else emptyList()
    }

    fun detalles(caja: Long) = DatosRemotos.observar(emptyList<DetalleCaja>()) { buscarCaja(caja)?.detalles.orEmpty() }

    fun preparaciones(caja: Long) = DatosRemotos.observar(emptyList<PreparacionCaja>()) { buscarCaja(caja)?.preparaciones.orEmpty() }

    fun revisionesCaja(id: Long) = DatosRemotos.observar(emptyList<EventoCaja>()) {
        buscarCaja(id)?.eventos.orEmpty().filter { it.accion in setOf("DESPACHO_REVISADO", "PREPARACION_DEVUELTA") }
    }

    fun catalogoProductos(sucursalId: Long) = DatosRemotos.observar(emptyList<Producto>()) {
        catalogo.listarProductos(sucursalId)
    }

    fun productosPendientesEntrega(bodegaId: Long) = DatosRemotos.observar(emptyList<Producto>()) {
        compras.solicitudes(bodegaId = bodegaId).filter { it.entrega?.estado == "EN_REVISION" }
            .flatMap { it.productos }.filter { it.pendienteCatalogo }.distinctBy { it.id }
    }

    fun vincularQr(
        jefe: Usuario,
        bodegaId: Long,
        productoId: Long,
        lectura: String,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        catalogo.vincularQr(productoId, bodegaId, validarContenidoQr(lectura))
        "QR vinculado"
    }

    fun crearOperador(
        jefe: Usuario,
        bodegaId: Long,
        nombre: String,
        correo: String,
        clave: String,
        rut: String,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado, notificar = false) {
        personas.crear(
            sucursalDeBodega(bodegaId),
            EmpleadoRequest(nombre.trim(), correo.trim(), rut, clave,
            "OPERADOR_BODEGA", bodegas = listOf(bodegaId))
        )
        "Operador creado y asignado"
    }

    fun asignarOperador(
        jefe: Usuario,
        bodegaId: Long,
        operadorId: Long,
        resultado: (Boolean, String) -> Unit
    ) =
        asignarPermiso(bodegaId, operadorId, true, resultado)

    fun retirarOperador(
        jefe: Usuario,
        bodegaId: Long,
        operadorId: Long,
        resultado: (Boolean, String) -> Unit
    ) =
        asignarPermiso(bodegaId, operadorId, false, resultado)

    fun crearOrden(
        jefe: Usuario,
        origen: Bodega,
        destinoId: Long,
        operadorId: Long,
        lineas: List<LineaOrden>,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        cajas.crearOrden(OrdenSalidaRequest(
            origen.id,
            destinoId,
            operadorId,
            lineas = lineas.map { LineaReposicionRequest(it.productoId, it.cantidad) }
        ))
        "Orden de salida asignada"
    }

    fun solicitudesDeReposicion(bodegaId: Long) = DatosRemotos.observar(emptyList<SolicitudReposicion>()) {
        reposiciones.listar(bid = bodegaId)
    }

    fun atenderSolicitud(
        jefe: Usuario,
        bodega: Bodega,
        solicitudId: Long,
        operadorId: Long,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        cajas.crearOrden(OrdenSalidaRequest(bodega.id, bodega.sucursalId, operadorId, solicitudId))
        "Reposición asignada"
    }

    fun devolverPreparacion(
        jefe: Usuario,
        bodegaId: Long,
        cajaId: Long,
        motivo: String,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        cajas.actualizarDespacho(cajaId, EstadoDespachoRequest("ORDEN_ASIGNADA", motivo))
        "Preparación devuelta al operador"
    }

    fun revisarDespacho(
        jefe: Usuario,
        bodegaId: Long,
        cajaId: Long,
        respuesta: (Boolean, String) -> Unit
    ) = realizar(respuesta) {
        cajas.actualizarDespacho(cajaId, EstadoDespachoRequest("EN_TRANSITO"))
        "Despacho aprobado y caja en tránsito"
    }

    fun cancelarOrden(
        jefe: Usuario,
        bodegaId: Long,
        cajaId: Long,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        cajas.actualizarDespacho(cajaId, EstadoDespachoRequest("CANCELADA"))
        "Orden cancelada"
    }

    fun resolverIncidencia(
        jefe: Usuario,
        bodegaId: Long,
        incidenciaId: Long,
        observacion: String,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        val caja = cajas.listar(bodegaId).firstOrNull { r -> r.incidencias.any { it.id == incidenciaId } }
            ?: error("Incidencia no disponible")
        api.revisarIncidencia(token.autorizacion(), caja.caja.id, incidenciaId, IncidenciaRequest(observacion))
        "Incidencia revisada"
    }

    fun ubicaciones(bodegaId: Long) = DatosRemotos.observar(emptyList<Posicion>()) {
        inventario.stockBodega(bodegaId).posiciones
    }

    fun crearUbicacionBodega(
        jefe: Usuario,
        bodegaId: Long,
        nombre: String,
        tipo: String,
        padreId: Long?,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        val padre = padreId?.let { buscarUbicacion(bodegaId, it) }
        api.crearUbicacionBodega(
            token.autorizacion(),
            bodegaId,
            UbicacionRequest(codigoUbicacion(), nombre, tipo, padreId, padre?.categoria ?: "General")
        )
        "Ubicación creada"
    }

    fun renombrarUbicacionBodega(
        jefe: Usuario,
        bodegaId: Long,
        id: Long,
        nombre: String,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        val p = buscarUbicacion(bodegaId, id)
        api.actualizarUbicacionBodega(
            token.autorizacion(),
            bodegaId,
            id,
            UbicacionRequest(p.codigo, nombre, p.tipo, p.padreId, p.categoria ?: "General", activa = p.activa)
        )
        "Nombre actualizado"
    }

    fun activarUbicacionBodega(
        jefe: Usuario,
        bodegaId: Long,
        id: Long,
        activar: Boolean,
        resultado: (Boolean, String) -> Unit
    ) = realizar(resultado) {
        val p = buscarUbicacion(bodegaId, id)
        api.actualizarUbicacionBodega(
            token.autorizacion(),
            bodegaId,
            id,
            UbicacionRequest(p.codigo, p.nombre, p.tipo, p.padreId, p.categoria ?: "General", activa = activar)
        )
        if (activar) "Ubicación activada" else "Ubicación desactivada"
    }

    private suspend fun buscarUbicacion(bid: Long, id: Long) =
        inventario.stockBodega(bid).posiciones.firstOrNull { it.id == id } ?: error("Ubicación inexistente")

    private suspend fun listarBodegas(): List<Bodega> {
        val credencial = token.autorizacion()
        return api.sucursales(credencial).flatMap { api.bodegas(credencial, it.id) }
    }

    private suspend fun sucursalDeBodega(bid: Long) =
        listarBodegas().firstOrNull { it.id == bid }?.sucursalId ?: error("Bodega no autorizada")

    private suspend fun personalBodega(bid: Long) =
        personas.listar(sucursalDeBodega(bid)).filter { it.usuario.rol == "OPERADOR_BODEGA" }

    private suspend fun buscarCaja(id: Long) = listarBodegas().asSequence()
        .firstOrNull()?.let { b -> cajas.listar(b.id).firstOrNull { it.caja.id == id } }

    private fun asignarPermiso(
        bid: Long,
        uid: Long,
        asignar: Boolean,
        resultado: (Boolean, String) -> Unit
    ) =
        realizar(resultado) {
            val sid = sucursalDeBodega(bid)
            val e = personas.listar(sid).firstOrNull { it.usuario.id == uid } ?: error("Cuenta inexistente")
            val permisos = if (asignar) (e.bodegas + bid).distinct() else e.bodegas - bid
            personas.actualizar(sid, uid, EmpleadoRequest(e.usuario.nombre, e.usuario.correo, bodegas = permisos))
            "Permiso actualizado"
        }

    private fun realizar(
        resultado: (Boolean, String) -> Unit,
        notificar: Boolean = true,
        tarea: suspend () -> String
    ) {
        viewModelScope.launch {
            try {
                val mensaje = tarea()
                DatosRemotos.actualizar()
                if (notificar) AvisosOperacion.confirmar(mensaje)
                resultado(true, mensaje)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo completar la operación")) }
        }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = JefeBodegaViewModel(app) as T
    }
}

internal fun codigoUbicacion(): String = "UB-" + java.util.UUID.randomUUID().toString().take(8).uppercase()
