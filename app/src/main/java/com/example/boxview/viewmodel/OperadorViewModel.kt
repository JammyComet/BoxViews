package com.example.boxview.viewmodel

// Lógica: Login, sesión y operaciones de bodega.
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
import com.example.boxview.repository.AuthRepositoryImpl
import com.example.boxview.repository.CajaRepository
import com.example.boxview.repository.InventarioRepository
import com.example.boxview.repository.ProductoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class OperadorViewModel(app: Application) : AndroidViewModel(app) {
    // conexion a la base de datos
    // Conexion con la capa de datos.
    private val api = RetrofitService.api
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    internal val autenticacion = AuthRepositoryImpl(api, token)
    private val inventario = InventarioRepository(api, token)
    private val catalogo = ProductoRepository(api, token)
    private val cajas = CajaRepository(api, token)
    var sesion by mutableStateOf<Usuario?>(null)
        private set
    var bodegaActiva by mutableStateOf<Bodega?>(null)
        private set
    var codigoEscaneado by mutableStateOf("")
    var cajaActivaId by mutableStateOf<Long?>(null)
        private set
    var modoCaja by mutableStateOf("INGRESO")
        private set

    private val sucursalCatalogo = MutableStateFlow(-1L)

    fun establecerSucursalCatalogo(sucursalId: Long) {
        sucursalCatalogo.value = sucursalId
    }

    fun iniciarSesion(usuario: UsuarioResponse) {
        sesion = usuario.comoUsuario()
        bodegaActiva = null
        sucursalCatalogo.value = -1L
        DatosRemotos.actualizar()
    }

    suspend fun restaurarSesion(): Boolean {
        if (token.leer().isNullOrBlank()) return false
        return try {
            iniciarSesion(autenticacion.perfil())
            true
        } catch (e: CancellationException) { throw e }
        catch (e: retrofit2.HttpException) {
            if (e.code() == 401 || e.code() == 403) autenticacion.cerrarSesion()
            false
        } catch (e: java.io.IOException) { false }
    }

    fun elegirBodega(bodega: Bodega, resultado: (Boolean, String) -> Unit) =
        accionRemota("No se pudo seleccionar la bodega", resultado) {
            require(api.bodegas(token.autorizacion(), bodega.sucursalId).any { it.id == bodega.id && it.activa }) {
                "Bodega no autorizada"
            }
            bodegaActiva = bodega
            sucursalCatalogo.value = bodega.sucursalId
            cajaActivaId = null
            ""
        }

    fun cerrarSesion() {
        sesion = null
        bodegaActiva = null
        codigoEscaneado = ""
        cajaActivaId = null
        sucursalCatalogo.value = -1L
        modoCaja = "INGRESO"
        viewModelScope.launch {
            autenticacion.cerrarSesion()
            DatosRemotos.actualizar()
        }
    }

    fun actualizarPerfil(datos: PerfilRequest, resultado: (Boolean, String, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val respuesta = autenticacion.actualizarPerfil(datos)
                sesion = respuesta.usuario.comoUsuario()
                if (datos.claveNueva == null) DatosRemotos.actualizar()
                AvisosOperacion.confirmar("Perfil actualizado")
                resultado(true, "Perfil actualizado", respuesta.codigoRecuperacion)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                resultado(false, mensajeErrorUsuario(e, "No se pudo guardar el perfil"), null)
            }
        }
    }

    fun recuperarClave(codigo: String, clave: String, resultado: (Boolean, String) -> Unit) =
        accionRemota("No se pudo restablecer la contraseña", resultado) {
            autenticacion.recuperarClave(RecuperacionRequest(codigo.trim().lowercase(), clave))
            "Contraseña restablecida. Ya puedes ingresar."
        }

    fun bodegasAutorizadas(): Flow<List<Bodega>> = bodegas

    fun sucursalesAdministrador(): Flow<List<Sucursal>> =
        if (sesion?.rol == "ADMIN_SUCURSAL") sucursales else flowOf(emptyList())

    fun permisoAdministrador(uid: Long, sid: Long) = DatosRemotos.observar(-1) {
        if (sesion?.id == uid && sesion?.rol == "ADMIN_SUCURSAL" &&
            api.sucursales(token.autorizacion()).any { it.id == sid }) 1 else 0
    }

    fun minimosSucursal(sid: Long) = DatosRemotos.observar(emptyList<MinimoSucursal>()) {
        catalogo.listarProductos(sid).mapNotNull { p -> p.minimoSucursal?.let { MinimoSucursal(sid, p.id, it) } }
    }

    fun configuracionSucursal(sid: Long): Flow<ConfiguracionSucursal?> = DatosRemotos.observar(null as ConfiguracionSucursal?) {
        api.sucursales(token.autorizacion()).firstOrNull { it.id == sid }?.let { ConfiguracionSucursal(it.id, it.bodegaPrincipalId) }
    }

    fun permisoBodegaActivo(uid: Long, bid: Long, rol: String) = DatosRemotos.observar(-1) {
        val bodega = bodegaActiva
        if (sesion?.id == uid && sesion?.rol == rol && bodega != null &&
            api.bodegas(token.autorizacion(), bodega.sucursalId).any { it.id == bid && it.activa }) 1 else 0
    }

    fun permisoTiendaActivo(uid: Long, sid: Long, rol: String) = DatosRemotos.observar(-1) {
        if (sesion?.id == uid && sesion?.rol == rol &&
            api.sucursales(token.autorizacion()).any { it.id == sid }) 1 else 0
    }
    val bodegas: Flow<List<Bodega>> = DatosRemotos.observar(emptyList()) {
        val credencial = token.autorizacion()
        api.sucursales(credencial).flatMap { api.bodegas(credencial, it.id) }
    }
    val sucursales: Flow<List<Sucursal>> = DatosRemotos.observar(emptyList()) { api.sucursales(token.autorizacion()) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val productos: Flow<List<Producto>> = sucursalCatalogo.flatMapLatest { sid ->
        if (sid < 0) flowOf(emptyList()) else DatosRemotos.observar(emptyList()) { catalogo.listarProductos(sid) }
    }

    fun productosNuevosCaja(cajaId: Long) = observarCajas(0) { lista ->
        lista.firstOrNull { it.caja.id == cajaId }?.productos?.count { it.pendienteCatalogo } ?: 0
    }

    fun productosCajaActual() = observarCajas(emptyList<Producto>()) { lista ->
        lista.firstOrNull { it.caja.id == cajaActivaId }?.productos.orEmpty()
    }

    fun posiciones() = observarStock(emptyList<Posicion>()) { it.posiciones }

    fun campaniasBodega() = DatosRemotos.observar(emptyList<CampaniaMensual>()) {
        val bid = bodegaActiva?.id ?: return@observar emptyList()
        inventario.campanias("BODEGA", bid).map {
            CampaniaMensual(it.id, it.tipo, it.ubicacionId, it.sucursalId, it.mes, it.estado, it.fechaInicio, it.fechaFinal)
        }
    }

    fun existencias() = observarStock(emptyList<Existencia>()) { it.existencias }

    fun movimientos() = observarStock(emptyList<Movimiento>()) { stock -> stock.movimientos.filter { it.usuarioId == sesion?.id } }

    private fun <T> observarStock(vacio: T, presentar: (StockBodegaResponse) -> T) = DatosRemotos.observar(vacio) {
        bodegaActiva?.id?.let { presentar(inventario.stockBodega(it)) } ?: vacio
    }

    private fun <T> observarCajas(vacio: T, presentar: (List<CajaResponse>) -> T) = DatosRemotos.observar(vacio) {
        bodegaActiva?.id?.let { presentar(cajas.listar(it)) } ?: vacio
    }

    private fun accionRemota(
        alFallar: String,
        resultado: (Boolean, String) -> Unit,
        tarea: suspend () -> String
    ) {
        viewModelScope.launch {
            try {
                val mensaje = tarea()
                DatosRemotos.actualizar()
                AvisosOperacion.confirmar(mensaje)
                resultado(true, mensaje)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, alFallar)) }
        }
    }

    fun periodoInventario() = DatosRemotos.observar(null as CampaniaResponse?) {
        bodegaActiva?.id?.let { bid ->
            inventario.campanias("BODEGA", bid).firstOrNull { it.estado == "ABIERTA" && it.zonas.isNotEmpty() }
        }
    }

    fun cajasIngreso() = observarCajas(emptyList<Caja>()) { lista ->
        lista.map { it.caja }.filter { it.tipo == "INGRESO" && it.estado in setOf("ESPERADA", "EN_TRANSITO", "EN_REVISION") }
    }

    fun ordenesSalida() = observarCajas(emptyList<Caja>()) { lista ->
        lista.map { it.caja }.filter { it.tipo == "SALIDA" && it.estado in setOf("ORDEN_ASIGNADA", "PENDIENTE_REVISION") }
    }

    fun salidasEnviadas() = observarCajas(emptyList<Caja>()) { lista ->
        lista.map { it.caja }.filter { it.tipo == "SALIDA" && it.estado in setOf("EN_TRANSITO", "EN_REVISION", "RECIBIDA", "CON_DIFERENCIA") }
    }

    fun cajaActiva() = observarCajas(null as Caja?) { lista -> lista.firstOrNull { it.caja.id == cajaActivaId }?.caja }

    fun detallesCajaActiva() = observarCajas(emptyList<DetalleCaja>()) { lista ->
        lista.firstOrNull { it.caja.id == cajaActivaId }?.detalles.orEmpty()
    }

    fun preparacionesCajaActiva() = observarCajas(emptyList<PreparacionCaja>()) { lista ->
        lista.firstOrNull { it.caja.id == cajaActivaId }?.preparaciones.orEmpty()
    }

    fun compromisosSalida() = observarStock(emptyList<CompromisoProducto>()) { it.compromisos }

    fun reservasOtrasCajas(excluirCaja: Long = 0) = observarStock(emptyList<ReservaEstante>()) { stock ->
        stock.reservas.filter { it.cajaId != excluirCaja }.groupBy { it.productoId to it.posicionId }
            .map { (clave, filas) -> ReservaEstante(clave.first, clave.second, filas.sumOf { it.cantidad }) }
    }

    fun abrirCaja(codigo: String, tipo: String, resultado: (Boolean, String) -> Unit) =
        accionRemota("No se pudo abrir la caja", resultado) {
            val usuario = sesion ?: error("Inicia sesión")
            val bid = bodegaActiva?.id ?: error("Selecciona una bodega")
            val caja = cajas.listar(bid, codigo.trim()).singleOrNull()?.caja ?: error("Caja no registrada")
            require(caja.asignadoA == usuario.id) { "Caja no asignada" }
            when (tipo) {
                "INGRESO" -> {
                    require(caja.tipo == "INGRESO" && caja.estado in setOf("ESPERADA", "EN_TRANSITO", "EN_REVISION")) {
                        "Caja no disponible para recepción"
                    }
                    if (caja.estado != "EN_REVISION") cajas.registrarLlegada(caja.id)
                }
                "CONSULTA_SALIDA" -> require(caja.tipo == "SALIDA" &&
                    caja.estado in setOf("EN_TRANSITO", "EN_REVISION", "RECIBIDA", "CON_DIFERENCIA")) {
                    "La salida todavía está en preparación"
                }
                else -> require(caja.tipo == "SALIDA" && caja.estado == "ORDEN_ASIGNADA") { "Orden no disponible" }
            }
            cajaActivaId = caja.id
            modoCaja = tipo
            ""
        }

    fun guardarAvanceCaja(
        cantidades: Map<Long, Int>,
        posiciones: Map<Long, Long>,
        resultado: (
            Boolean,
            String
        ) -> Unit
    ) =
        operarIngreso(cantidades, posiciones, false, resultado)

    fun confirmarCaja(
        cantidades: Map<Long, Int>,
        posiciones: Map<Long, Long>,
        resultado: (Boolean, String) -> Unit
    ) =
        operarIngreso(cantidades, posiciones, true, resultado)

    private fun operarIngreso(
        cantidades: Map<Long, Int>,
        posiciones: Map<Long, Long>,
        confirmar: Boolean,
        resultado: (Boolean, String) -> Unit
    ) = accionRemota("No se pudo registrar la recepción", resultado) {
        val id = cajaActivaId ?: error("Selecciona una caja")
        require(modoCaja == "INGRESO") { "La caja no está en recepción" }
        val conteos = cantidades.map { (detalle, cantidad) ->
            ConteoRecepcionRequest(detalle, posiciones[detalle], cantidad)
        }
        if (confirmar) {
            val respuesta = cajas.confirmarRecepcion(id, conteos)
            if (respuesta.caja.estado == "CON_DIFERENCIA") "Recepción registrada con diferencias" else "Recepción confirmada"
        } else {
            cajas.guardarAvance(id, conteos)
            "Avance guardado"
        }
    }

    data class RegistroPreparacion(val detalleId: Long, val posicionId: Long, val cantidad: Int)

    fun guardarAvanceSalida(lineas: List<RegistroPreparacion>, resultado: (Boolean, String) -> Unit) =
        operarSalida(lineas, false, resultado)

    fun confirmarSalida(lineas: List<RegistroPreparacion>, resultado: (Boolean, String) -> Unit) =
        operarSalida(lineas, true, resultado)

    private fun operarSalida(
        lineas: List<RegistroPreparacion>,
        confirmar: Boolean,
        resultado: (
            Boolean,
            String
        ) -> Unit
    ) =
        accionRemota("No se pudo preparar la salida", resultado) {
            val id = cajaActivaId ?: error("Selecciona una caja")
            require(modoCaja == "SALIDA") { "La caja no está en preparación" }
            cajas.actualizarDespacho(
                id,
                EstadoDespachoRequest(
                    if (confirmar) "PENDIENTE_REVISION" else "AVANCE",
                    preparaciones = lineas.map { ConteoRecepcionRequest(it.detalleId, it.posicionId, it.cantidad) }
                )
            )
            if (confirmar) "Preparación enviada a revisión de jefatura" else "Avance guardado"
        }

    fun trasladar(
        producto: Long,
        origen: Long,
        destino: Long,
        cantidad: Int,
        resultado: (Boolean, String) -> Unit
    ) =
        accionRemota("No se pudo realizar el traslado", resultado) {
            val bid = bodegaActiva?.id ?: error("Selecciona una bodega")
            inventario.trasladar(bid, TrasladoRequest(producto, origen, destino, cantidad))
            "Traslado registrado"
        }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = OperadorViewModel(app) as T
    }
}
