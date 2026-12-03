package com.example.boxview.viewmodel

// Lógica: Recepción, movimientos e inventarios de tienda.
import com.example.boxview.mensajeErrorUsuario
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.*
import com.example.boxview.repository.CajaRepository
import com.example.boxview.repository.InventarioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// operaciones de tienda
class TrabajadorTiendaViewModel(app: Application) : AndroidViewModel(app) {
    // Conexion con la capa de datos.
    private val api = RetrofitService.api
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    private val cajas = CajaRepository(api, token)
    private val inventario = InventarioRepository(api, token)
    private val _formularioRecepcion = MutableStateFlow(FormularioRecepcionModel())
    val formularioRecepcion: StateFlow<FormularioRecepcionModel> = _formularioRecepcion.asStateFlow()

    private val _formularioTraslado = MutableStateFlow(FormularioTrasladoModel())
    val formularioTraslado: StateFlow<FormularioTrasladoModel> = _formularioTraslado.asStateFlow()

    fun elegirProductoTraslado(id: Long?) {
        _formularioTraslado.value = FormularioTrasladoModel(productoId = id)
    }

    fun elegirOrigenTraslado(id: Long?) {
        _formularioTraslado.update { it.copy(origenId = id) }
    }

    fun elegirDestinoTraslado(id: Long?) {
        _formularioTraslado.update { it.copy(destinoId = id) }
    }

    fun cambiarCantidadTraslado(valor: String) {
        if (valor.isEmpty() || (valor.all(Char::isDigit) && valor.length <= 6)) {
            _formularioTraslado.update { it.copy(cantidad = valor) }
        }
    }

    fun limpiarFormularioTraslado() {
        _formularioTraslado.value = FormularioTrasladoModel()
    }

    private fun limpiarFormularioRecepcion() {
        _formularioRecepcion.value = FormularioRecepcionModel()
        siguienteUbicacionId = 1L
    }

    fun prepararRecepcion(cajaId: Long?) {
        if (_formularioRecepcion.value.cajaId != cajaId) {
            _formularioRecepcion.value = FormularioRecepcionModel(cajaId = cajaId)
        }
    }

    fun cambiarCantidadRecepcion(detalleId: Long, texto: String, esperado: Int) {
        if (texto.isNotEmpty() && (!texto.all(Char::isDigit) || texto.length > 6)) return
        _formularioRecepcion.update { actual ->
            val anterior = minOf(actual.cantidades[detalleId]?.toIntOrNull() ?: 0, esperado)
            val aceptado = minOf(texto.toIntOrNull() ?: 0, esperado)
            val filas = actual.ubicaciones.filter { it.detalleId == detalleId }
            actual.copy(
                cantidades = actual.cantidades + (detalleId to texto),
                ubicaciones = if (filas.size == 1 && (filas.first().cantidad.isBlank() ||
                    filas.first().cantidad == anterior.toString())) actual.ubicaciones.map { fila ->
                    if (fila.clave == filas.first().clave)
                        fila.copy(cantidad = if (texto.isBlank()) "" else aceptado.toString()) else fila
                } else actual.ubicaciones,
                comprobado = false
            )
        }
    }

    fun sumarUnidadRecepcion(detalleId: Long, esperado: Int) {
        _formularioRecepcion.update { estado ->
            val cantidad = estado.cantidades[detalleId]?.toIntOrNull() ?: 0
            if (cantidad >= 100000) estado else {
                val filas = estado.ubicaciones.filter { it.detalleId == detalleId }
                estado.copy(
                    cantidades = estado.cantidades + (detalleId to (cantidad + 1).toString()),
                    ubicaciones = if (filas.size == 1 && (filas.first().cantidad.isBlank() ||
                        filas.first().cantidad == minOf(cantidad, esperado).toString())) estado.ubicaciones.map { fila ->
                            if (fila.clave == filas.first().clave) fila.copy(cantidad = minOf(cantidad+1, esperado).toString())
                            else fila
                        } else estado.ubicaciones,
                    comprobado = false
                )
            }
        }
    }
    private var siguienteUbicacionId = 1L

    fun agregarUbicacionRecepcion(detalleId: Long, posicionInicial: Long? = null) {
        val nueva = UbicacionRecepcionForm(siguienteUbicacionId++, detalleId, posicionInicial)
        _formularioRecepcion.update { it.copy(ubicaciones = it.ubicaciones + nueva, comprobado = false) }
    }

    fun cambiarPosicionRecepcion(clave: Long, posicionId: Long, esperado: Int) {
        _formularioRecepcion.update { actual ->
            val linea = actual.ubicaciones.firstOrNull { it.clave == clave } ?: return@update actual
            val contadas = actual.cantidades[linea.detalleId]?.toIntOrNull() ?: 0
            val aceptadas = minOf(contadas, esperado).coerceAtLeast(0)
            val asignadasEnOtras = actual.ubicaciones.filter { it.detalleId == linea.detalleId && it.clave != clave }
                .sumOf { it.cantidad.toIntOrNull() ?: 0 }
            val disponibles = (aceptadas - asignadasEnOtras).coerceAtLeast(0)
            actual.copy(
                ubicaciones = actual.ubicaciones.map {
                if (it.clave == clave) it.copy(
                    posicionId = posicionId,
                    cantidad = if (it.cantidad.isBlank() && disponibles>0) disponibles.toString() else it.cantidad
                )
                else it
            },
                comprobado = false
            )
        }
    }

    // recepcion de productos
    fun ubicarTodoEnRecepcion(detalleId: Long, posicionRecepcionId: Long, cantidad: Int) {
        _formularioRecepcion.update { anterior ->
            val resto = anterior.ubicaciones.filterNot { it.detalleId == detalleId }
            val linea = if (cantidad > 0) listOf(UbicacionRecepcionForm(
                siguienteUbicacionId++,
                detalleId,
                posicionRecepcionId,
                cantidad.toString()
            )) else emptyList()
            anterior.copy(ubicaciones = resto + linea, comprobado = false)
        }
    }

    fun cambiarUnidadesUbicacion(clave: Long, valor: String) {
        if (valor.isNotEmpty() && (!valor.all(Char::isDigit) || valor.length > 6)) return
        _formularioRecepcion.update { actual -> actual.copy(
            ubicaciones = actual.ubicaciones.map { if (it.clave == clave) it.copy(cantidad = valor) else it },
            comprobado = false
        ) }
    }

    fun quitarUbicacionRecepcion(clave: Long) {
        _formularioRecepcion.update { it.copy(ubicaciones = it.ubicaciones.filterNot { linea -> linea.clave == clave }, comprobado = false) }
    }

    fun cambiarObservacionRecepcion(valor: String) {
        _formularioRecepcion.update { it.copy(observacion = valor.take(300)) }
    }

    fun marcarRecepcionComprobada(valor: Boolean) {
        _formularioRecepcion.update { it.copy(comprobado = valor) }
    }


    var tiendaActiva by mutableStateOf<Sucursal?>(null)
        private set
    var cajaActivaId by mutableStateOf<Long?>(null)
        private set

    fun tiendasAsignadas(usuarioId: Long): Flow<List<Sucursal>> =
        DatosRemotos.observar(emptyList()) { api.sucursales(token.autorizacion()) }

    fun pendientes() = observarCajas(emptyList<Caja>()) { lista ->
        lista.map { it.caja }.filter { it.estado in setOf("EN_TRANSITO", "EN_REVISION") }
    }

    fun recibidas() = observarCajas(emptyList<Caja>()) { lista ->
        lista.map { it.caja }.filter { it.estado in setOf("RECIBIDA", "CON_DIFERENCIA") }
    }

    fun existencias() = observarStock(emptyList<ExistenciaTienda>()) { it.existencias }

    fun diferenciasStock() = observarStock(emptyList<DiferenciaStockTienda>()) { stock ->
        val ubicadas = stock.ubicaciones.groupBy { it.productoId }.mapValues { (_, lote) -> lote.sumOf { it.cantidad } }
        stock.existencias.mapNotNull {
            val suma = ubicadas[it.productoId] ?: 0
            if (it.cantidad == suma) null else DiferenciaStockTienda(it.sucursalId, it.productoId, it.cantidad, suma)
        }
    }

    fun posiciones() = observarStock(emptyList<PosicionTienda>()) { it.posiciones.filter { p -> p.activa } }

    fun todasLasPosiciones() = observarStock(emptyList<PosicionTienda>()) { it.posiciones }

    fun stockPorUbicacion() = observarStock(emptyList<ExistenciaUbicacionTienda>()) { it.ubicaciones }

    fun movimientosUbicaciones() = observarStock(emptyList<MovimientoUbicacionTienda>()) { it.movimientos }

    fun movimientos() = observarCajas(emptyList<MovimientoTienda>()) { lista ->
        val sid = tiendaActiva?.id ?: return@observarCajas emptyList()
        lista.flatMap { entrada ->
            val evento = entrada.eventos.firstOrNull { it.accion in setOf(
                "RECEPCION_TIENDA_CONFIRMADA",
                "RECEPCION_TIENDA_CON_DIFERENCIA"
            ) }
            if (evento == null) emptyList() else entrada.detalles.filter { it.cantidadRecibida > 0 }.map {
                MovimientoTienda(it.id, evento.usuarioId, sid, entrada.caja.id, it.productoId, it.cantidadRecibida, evento.fecha)
            }
        }
    }

    fun incidencias() = observarCajas(emptyList<IncidenciaCaja>()) { lista -> lista.flatMap { it.incidencias } }

    fun eventosRecepcion() = observarCajas(emptyList<EventoCaja>()) { lista -> lista.flatMap { it.eventos } }

    fun observarCaja() = observarCajas(null as Caja?) { lista -> lista.firstOrNull { it.caja.id == cajaActivaId }?.caja }

    fun detallesCaja() = observarCajas(emptyList<DetalleCaja>()) { lista ->
        lista.firstOrNull { it.caja.id == cajaActivaId }?.detalles.orEmpty()
    }

    fun seleccionarTienda(usuario: Usuario?, tienda: Sucursal, respuesta: (Boolean, String) -> Unit) =
        operacionRemota(respuesta) {
            require(usuario?.rol in setOf("TRABAJADOR_TIENDA", "JEFE_TIENDA")) { "Acceso exclusivo de personal de tienda" }
            require(api.sucursales(token.autorizacion()).any { it.id == tienda.id }) { "Tienda no autorizada" }
            tiendaActiva = tienda
            cajaActivaId = null
            limpiarFormularioRecepcion()
            limpiarFormularioTraslado()
            ""
        }

    fun abrirCaja(usuario: Usuario?, codigo: String, respuesta: (Boolean, String) -> Unit) =
        operacionRemota(respuesta) {
            val sid = tiendaActiva?.id ?: error("Selecciona una tienda")
            require(usuario?.rol == "TRABAJADOR_TIENDA") { "Solo personal de tienda recibe despachos" }
            val caja = cajas.listarTienda(sid, codigo.trim()).singleOrNull()?.caja ?: error("Caja no encontrada")
            require(caja.estado in setOf("EN_TRANSITO", "EN_REVISION")) { "Esta caja ya no está pendiente de recepción" }
            if (caja.estado == "EN_TRANSITO") cajas.registrarLlegada(caja.id)
            cajaActivaId = caja.id
            prepararRecepcion(caja.id)
            ""
        }

    fun confirmarRecepcion(
        usuario: Usuario?,
        conteos: Map<Long, Int>,
        distribuciones: List<DistribucionRecepcion>,
        observacion: String,
        respuesta: (Boolean, String) -> Unit
    ) = operacionRemota(respuesta) {
        require(usuario?.rol == "TRABAJADOR_TIENDA") { "Solo personal de tienda recibe despachos" }
        val id = cajaActivaId ?: error("Selecciona una caja")
        val resultado = cajas.recibirTienda(
            id,
            conteos.map { (detalle, cantidad) ->
            ConteoRecepcionRequest(detalle, null, cantidad)
        },
            distribuciones.map { ConteoRecepcionRequest(it.detalleId, it.posicionId, it.cantidad) },
            observacion
        )
        cajaActivaId = null
        limpiarFormularioRecepcion()
        if (resultado.caja.estado == "CON_DIFERENCIA") "Recepción registrada con diferencias" else "Caja recibida correctamente"
    }

    fun trasladarEnTienda(
        usuario: Usuario?,
        productoId: Long,
        origenId: Long,
        destinoId: Long,
        cantidad: Int,
        respuesta: (Boolean, String) -> Unit
    ) = operacionRemota(respuesta) {
        require(usuario?.rol == "TRABAJADOR_TIENDA") { "Acceso no autorizado" }
        val sid = tiendaActiva?.id ?: error("Selecciona una tienda")
        inventario.trasladarTienda(sid, TrasladoRequest(productoId, origenId, destinoId, cantidad))
        "Productos trasladados correctamente"
    }

    fun salidas() = observarStock(emptyList<SalidaTienda>()) { it.salidas }

    fun preciosVentaTienda() = observarStock(emptyList<PrecioVentaSucursal>()) { it.precios }

    private fun <T> observarStock(vacio: T, presentar: (TiendaResponse) -> T) = DatosRemotos.observar(vacio) {
        tiendaActiva?.id?.let { presentar(inventario.detalleTienda(it)) } ?: vacio
    }

    private fun <T> observarCajas(vacio: T, presentar: (List<CajaResponse>) -> T) = DatosRemotos.observar(vacio) {
        tiendaActiva?.id?.let { presentar(cajas.listarTienda(it)) } ?: vacio
    }

    private fun operacionRemota(respuesta: (Boolean, String) -> Unit, tarea: suspend () -> String) {
        viewModelScope.launch {
            try {
                val mensaje = tarea()
                DatosRemotos.actualizar()
                AvisosOperacion.confirmar(mensaje)
                respuesta(true, mensaje)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { respuesta(false, mensajeErrorUsuario(e, "No se pudo completar la operación")) }
        }
    }

    fun inventariosTienda() = observarCampanias(emptyList<InventarioTienda>()) { lista ->
        lista.filter { it.estado == "FINALIZADA" }.map { it.comoInventarioTienda() }
    }

    fun campaniasMensualesTienda() = observarCampanias(emptyList<CampaniaMensual>()) { lista ->
        lista.map { it.comoCampania() }
    }

    fun inventarioTiendaAbierto() = observarCampanias(null as InventarioTienda?) { lista ->
        lista.firstOrNull { it.estado == "ABIERTA" }?.comoInventarioTienda()
    }

    private fun <T> observarCampanias(vacio: T, presentar: (List<CampaniaResponse>) -> T) =
        DatosRemotos.observar(vacio) {
            tiendaActiva?.id?.let { presentar(inventario.campanias("TIENDA", it)) } ?: vacio
        }

    fun errorCantidadSalida(cantidad: String, disponible: Int): String? {
        if (cantidad.isBlank()) return null
        val unidades = cantidad.toIntOrNull()
        return when {
            unidades == null || unidades <= 0 -> "Ingresa una cantidad mayor que cero"
            unidades > disponible -> "Stock insuficiente. Solo hay $disponible unidades disponibles"
            unidades > 100000 -> "El máximo por salida es de 100.000 unidades"
            else -> null
        }
    }

    fun registrarSalidaTienda(
        usuario: Usuario?,
        productoId: Long,
        posicionId: Long,
        cantidad: Int,
        tipo: String,
        motivo: String,
        respuesta: (Boolean, String) -> Unit
    ) = operacionRemota(respuesta) {
        require(usuario?.rol == "TRABAJADOR_TIENDA") { "Acceso no autorizado" }
        val sid = tiendaActiva?.id ?: error("Selecciona una tienda")
        inventario.registrarSalida(sid, SalidaTiendaRequest(productoId, posicionId, cantidad, tipo, motivo))
        "Salida registrada correctamente"
    }

    fun salirDetalle() {
        cajaActivaId = null
    }

    fun cerrarSesion() {
        tiendaActiva = null
        cajaActivaId = null
        limpiarFormularioRecepcion()
        limpiarFormularioTraslado()
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrabajadorTiendaViewModel(app) as T
    }
}
