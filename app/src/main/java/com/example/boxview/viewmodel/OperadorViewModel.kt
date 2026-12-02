package com.example.boxview.viewmodel

// Lógica: Login, sesión y operaciones de bodega.
import com.example.boxview.mensajeErrorUsuario
import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.modelo.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.example.boxview.remoto.IdentidadSesion
import com.example.boxview.remoto.SesionServidorRepository
import com.example.boxview.remoto.ProductoServidorResponse
import com.example.boxview.remoto.EditarProductoServidorRequest
import com.example.boxview.remoto.mensajeServidor
import retrofit2.HttpException
import java.io.IOException

class OperadorViewModel(
    app: Application,
    private val db: AppDatabase = AppDatabase.getDatabase(app),
    private val transacciones: TransaccionesRoom = TransaccionesBaseDatos(db),
    private val servidor: SesionServidorRepository = SesionServidorRepository(),
    private val indicadorExterno: com.example.boxview.remoto.IndicadorExternoRepository = com.example.boxview.remoto.IndicadorExternoRepository()
) : AndroidViewModel(app) {
    // conexion a la base de datos
    // Conexion con la capa de datos.
    private val dao = db.inventarioDao()
    // La misma sesión que autentica al usuario se reutiliza en todas las consultas oficiales.
    suspend fun dolarExterno() = indicadorExterno.dolar()
    suspend fun stockServidor(sid: Long) = servidor.stock(sid)
    suspend fun solicitudesServidor(sid: Long?) = if (sid == null) servidor.todasGerencia() else servidor.solicitudes(sid)
    suspend fun productosSolicitudServidor(id: Long) = servidor.productosSolicitud(id)
    suspend fun recepcionServidor(id: Long) = servidor.recepcion(id)
    suspend fun catalogoServidor() = servidor.catalogo()
    fun ejecutarOperacionServidor(operacion: suspend com.example.boxview.remoto.SesionServidorRepository.() -> Unit,
        respuesta: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try { servidor.operacion(); respuesta(true, "Operación guardada en el servidor") }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { respuesta(false, mensajeServidor(e)) }
        }
    }
    private var vigilanciaSesion: Job? = null
    private var tareaCatalogo: Job? = null
    var catalogoAdmin by mutableStateOf(CatalogoAdminEstado())
        private set

    fun cargarCatalogoAdmin(respuesta: (Boolean, String) -> Unit = { _, _ -> }) = operarCatalogoAdmin(null, respuesta)

    fun editarCatalogoAdmin(producto: ProductoServidorResponse, nombre: String, categoria: String, minimo: Int,
        respuesta: (Boolean, String) -> Unit) = operarCatalogoAdmin({
        val n = limpiarTextoCatalogo(nombre); val c = limpiarTextoCatalogo(categoria)
        validarCamposCatalogo(n, c, minimo)
        require(producto.activo && producto.sucursalRegistroId == sucursalSesion) { "Producto no editable" }
        servidor.editarProducto(producto.id, EditarProductoServidorRequest(n, c, minimo))
    }, respuesta)

    fun cambiarEstadoCatalogoAdmin(producto: ProductoServidorResponse, respuesta: (Boolean, String) -> Unit) =
        operarCatalogoAdmin({
            require(producto.sucursalRegistroId == sucursalSesion) { "Producto de otra sucursal" }
            if (producto.activo) servidor.desactivarProducto(producto.id) else servidor.reactivarProducto(producto.id)
        }, respuesta)

    private fun operarCatalogoAdmin(operacion: (suspend () -> Unit)?, respuesta: (Boolean, String) -> Unit = { _, _ -> }) {
        val usuario = sesion ?: return
        val sid = sucursalSesion ?: return
        if (usuario.rol != "ADMIN_SUCURSAL" || tareaCatalogo?.isActive == true) return
        catalogoAdmin = catalogoAdmin.copy(cargando = true, error = "")
        tareaCatalogo = viewModelScope.launch {
            var mutacionConfirmada = false
            try {
                if (operacion != null) { operacion(); mutacionConfirmada = true }
                val productos = (servidor.catalogoAdministracion() + servidor.catalogo()).distinctBy { it.id }.sortedBy { it.codigo }
                catalogoAdmin = CatalogoAdminEstado(productos = productos)
                respuesta(true, if (operacion != null) "Cambios guardados en el servidor" else "Catálogo actualizado")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val msg = if (mutacionConfirmada) "Cambio guardado; no se pudo actualizar la lista. Pulsa Actualizar."
                    else mensajeServidor(e)
                catalogoAdmin = CatalogoAdminEstado(error = msg)
                respuesta(mutacionConfirmada, msg)
            }
        }
    }

    suspend fun estadoEmpleadoServidor(sid: Long, correo: String, activo: Boolean) {
        require(sesion?.rol == "ADMIN_SUCURSAL" && sucursalSesion == sid) { "No administras esta sucursal" }
        try { servidor.estadoEmpleado(correo, activo) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw IllegalArgumentException(mensajeServidor(e), e) }
    }

    suspend fun registrarEmpleadoServidor(sid: Long, correo: String, clave: String, rol: String) {
        require(sesion?.rol == "ADMIN_SUCURSAL" && sucursalSesion == sid) { "No administras esta sucursal" }
        try { servidor.registrarEmpleado(correo, clave, rol) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { throw IllegalArgumentException(mensajeServidor(e), e) }
    }

    fun cambiarClaveCuenta(actual: String, nueva: String, respuesta: (Boolean, String) -> Unit) {
        if (sesion == null) return respuesta(false, "Inicia sesión")
        viewModelScope.launch {
            try {
                validarNuevaClave(actual, nueva)
                servidor.cambiarClave(actual, nueva)
                cerrarSesion("Contraseña cambiada. Inicia sesión nuevamente.")
                respuesta(true, "Contraseña cambiada")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { respuesta(false, mensajeServidor(e)) }
        }
    }
    private var ingresando = false
    private var cerrando = false
    var sucursalSesion by mutableStateOf<Long?>(null)
        private set
    var avisoSesion by mutableStateOf("")
        private set
    var preparado by mutableStateOf(false)
        private set
    var errorInicio by mutableStateOf("")
        private set
    var avisoInicio by mutableStateOf("")
        private set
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
    fun establecerSucursalCatalogo(sucursalId: Long) { sucursalCatalogo.value = sucursalId }

    init {
        viewModelScope.launch {
            try {
                inicializar()
            } catch (e: Exception) {
                Log.e("BoxViewAcceso", "Fallo al preparar los datos iniciales", e)
                // una falla de carga no debe bloquear cuentas que ya existen
                try {
                    val cuentas = dao.numeroUsuarios()
                    if (cuentas > 0) {
                        // crear gerencia por separado si faltó durante la carga
                        try {
                            // Operacion agrupada en Room.
                            transacciones.ejecutar { asegurarGerencia(dao, ::hash) }
                        } catch (errorGerencia: Exception) {
                            Log.e("BoxViewAcceso", "No se pudo comprobar la cuenta de gerencia", errorGerencia)
                        }
                        avisoInicio = "Algunas funciones podrían no estar disponibles. Puedes intentar ingresar."
                    } else {
                        // El catálogo de pruebas y los usuarios se cargan juntos. Si falla
                        // cualquier dato de muestra, Room revierte también todas las cuentas.
                        // Recuperar SOLO acceso básico, sin ocultar el problema del catálogo.
                        try {
                            transacciones.ejecutar {
                                asegurarAccesoBasicoTrasFalloInicial(dao, ::hash)
                            }
                            avisoInicio = "Algunas funciones podrían no estar disponibles. Puedes intentar ingresar."
                            Log.w("BoxViewAcceso", "Cuentas recuperadas; carga completa pendiente")
                        } catch (errorRecuperacion: Exception) {
                            Log.e("BoxViewAcceso", "Tampoco se pudieron crear las cuentas básicas", errorRecuperacion)
                            errorInicio = "No se pudo preparar el acceso. Inténtalo nuevamente."
                        }
                    }
                } catch (errorBase: Exception) {
                    Log.e("BoxViewAcceso", "No se puede abrir la base de datos Room", errorBase)
                    errorInicio = "No se pudo iniciar BoxView. Inténtalo nuevamente."
                }
            } finally {
                preparado = true
            }
        }
    }
    fun ingresar(correo: String, clave: String, resultado: (Boolean, String) -> Unit) {
        if (ingresando || cerrando || sesion != null) { resultado(false, "Espera a que termine la operación de sesión."); return }
        ingresando = true
        viewModelScope.launch {
            try {
                if (!preparado || errorInicio.isNotBlank()) {
                    resultado(false, errorInicio.ifBlank { "Iniciando BoxView..." }); return@launch
                }
                avisoSesion = ""
                // Solo Spring Boot comprueba la contraseña. Room aporta el perfil y sus IDs locales.
                val perfil = servidor.iniciar(correo, clave)
                val user = dao.usuarioPorCorreo(perfil.correo.trim().lowercase())
                    ?: error("La cuenta existe en el servidor, pero aún no tiene perfil local. Contacta a administración.")
                val sucursales = when (user.rol) {
                    "ADMIN_SUCURSAL" -> dao.sucursalesAdministradas(user.id).first().map { it.id }.toSet()
                    "OPERADOR_BODEGA", "JEFE_BODEGA" -> dao.bodegasAutorizadas(user.id).first().map { it.sucursalId }.toSet()
                    "TRABAJADOR_TIENDA", "JEFE_TIENDA" -> dao.tiendasAutorizadas(user.id).first().map { it.id }.toSet()
                    else -> emptySet()
                }
                require(IdentidadSesion.compatible(perfil.correo, perfil.rol, perfil.sucursalId,
                    user.correo, user.rol, user.activo, sucursales)) {
                    "El perfil local no coincide con los permisos de la cuenta del servidor."
                }
                sucursalSesion = perfil.sucursalId
                sesion = user
                bodegaActiva = null
                sucursalCatalogo.value = -1L
                vigilarSesion()
                resultado(true, "")
            } catch (e: CancellationException) {
                withContext(NonCancellable) { servidor.cerrar() }
                throw e
            } catch (e: Exception) {
                val revocada = servidor.cerrar()
                if (!revocada) avisoSesion = "No se pudo confirmar la revocación de la sesión del servidor."
                val mensaje = when (e) {
                    is HttpException -> when (e.code()) {
                        401 -> "Correo o contraseña incorrectos, o cuenta inactiva."
                        403 -> "La cuenta no tiene permiso para ingresar."
                        else -> "El servidor devolvió un error (${e.code()})."
                    }
                    is IOException -> "No hay conexión con BoxView. Revisa que el servidor esté disponible."
                    is IllegalArgumentException, is IllegalStateException -> e.message ?: "No se pudo validar el perfil."
                    else -> "No se pudo iniciar sesión. Inténtalo nuevamente."
                }
                resultado(false, mensaje)
            } finally { ingresando = false }
        }
    }

    private fun vigilarSesion() {
        vigilanciaSesion?.cancel()
        vigilanciaSesion = viewModelScope.launch {
            while (sesion != null) {
                delay(60_000)
                try { servidor.verificar() }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    val motivo = if (e is HttpException && e.code() == 401)
                        "Tu sesión venció o fue revocada. Inicia sesión nuevamente."
                    else "No se pudo verificar tu sesión con el servidor. Inicia sesión nuevamente."
                    vigilanciaSesion = null
                    cerrarSesion(motivo)
                    break
                }
            }
        }
    }
    fun elegirBodega(bodega: Bodega, resultado: (Boolean, String) -> Unit) {
        val user = sesion ?: return resultado(false, "Debes iniciar sesión")
        viewModelScope.launch {
            if (bodega.sucursalId != sucursalSesion || dao.accesoBodega(user.id, bodega.id) == 0) resultado(false, "Bodega no autorizada")
            else { bodegaActiva = bodega; sucursalCatalogo.value = bodega.sucursalId;
                cajaActivaId = null; resultado(true, "") }
        }
    }
    fun cerrarSesion(motivo: String = "") {
        if (cerrando) return
        cerrando = true
        vigilanciaSesion?.cancel()
        vigilanciaSesion = null
        tareaCatalogo?.cancel(); tareaCatalogo = null; catalogoAdmin = CatalogoAdminEstado()
        sesion = null; sucursalSesion = null; bodegaActiva = null; codigoEscaneado = ""; cajaActivaId = null
        sucursalCatalogo.value = -1L; modoCaja = "INGRESO"
        avisoSesion = motivo
        viewModelScope.launch {
            try {
                if (!servidor.cerrar()) avisoSesion = listOf(motivo,
                    "Sesión cerrada en este dispositivo; no se pudo confirmar la revocación en el servidor.")
                    .filter { it.isNotBlank() }.joinToString(" ")
            } finally { cerrando = false }
        }
    }
    // Datos consultados para las pantallas.
    fun bodegasAutorizadas(): Flow<List<Bodega>> = dao.bodegasAutorizadas(sesion?.id ?: -1).map { lista -> lista.filter { it.sucursalId == sucursalSesion } }
    fun sucursalesAdministrador(): Flow<List<Sucursal>> = dao.sucursalesAdministradas(sesion?.id ?: -1).map { lista -> lista.filter { it.id == sucursalSesion } }
    fun permisoAdministrador(uid: Long, sid: Long): Flow<Int> = dao.observarAdministrador(uid, sid)
    fun minimosSucursal(sid: Long): Flow<List<MinimoSucursal>> = dao.minimosSucursal(sid)
    fun configuracionSucursal(sid: Long): Flow<ConfiguracionSucursal?> = dao.configuracionSucursal(sid)
    fun permisoBodegaActivo(uid: Long, bid: Long, rol: String): Flow<Int> =
        dao.observarAccesoBodega(uid, bid, rol)
    fun permisoTiendaActivo(uid: Long, sid: Long, rol: String): Flow<Int> =
        dao.observarAccesoTienda(uid, sid, rol)
    val bodegas = dao.todasBodegas()
    val sucursales = dao.sucursales()
    // Catalogo que consultan las pantallas.
    val productos: Flow<List<Producto>> = dao.productos().combine(sucursalCatalogo) { lista, sid ->
        lista.filter { it.sucursalRegistroId == null || it.sucursalRegistroId == sid }
    }
    fun productosNuevosCaja(cajaId: Long): Flow<Int> = dao.nuevosEnCaja(cajaId)
    fun productosCajaActual(): Flow<List<Producto>> =
        dao.productosParaCaja(cajaActivaId ?: -1L, bodegaActiva?.sucursalId ?: -1L)
    fun posiciones() = dao.posiciones(bodegaActiva?.id ?: -1)
    fun campaniasBodega() = db.campaniasMensualesDao().listarPorUbicacion("BODEGA", bodegaActiva?.id ?: -1)
    // Existencias de la bodega activa.
    fun existencias() = dao.existencias(bodegaActiva?.id ?: -1)
    fun movimientos() = dao.movimientos(sesion?.id ?: -1, bodegaActiva?.id ?: -1)
    fun periodoInventario() = dao.periodoInventario(sesion?.id ?: -1, bodegaActiva?.id ?: -1)
    fun lineasInventario(periodo: Long) = dao.lineasInventario(periodo)
    fun cajasIngreso() = dao.cajasIngreso(bodegaActiva?.id ?: -1, sesion?.id ?: -1)
    fun ordenesSalida() = dao.ordenesSalida(sesion?.id ?: -1, bodegaActiva?.id ?: -1)
    fun salidasEnviadas() = dao.salidasEnviadas(sesion?.id ?: -1, bodegaActiva?.id ?: -1)
    fun cajaActiva() = dao.observarCaja(cajaActivaId ?: -1)
    fun detallesCajaActiva() = dao.observarDetallesCaja(cajaActivaId ?: -1)
    fun preparacionesCajaActiva() = dao.observarPreparacionesCaja(cajaActivaId ?: -1)
    fun compromisosSalida() = dao.compromisosSalida(bodegaActiva?.id ?: -1)
    fun reservasOtrasCajas(excluirCaja: Long = 0) = dao.reservasOtrasCajas(bodegaActiva?.id ?: -1, excluirCaja)
    fun borradorInventario(periodoId: Long) = dao.borradorInventario(periodoId)
    fun zonasAsignadasInventario(periodoId: Long) = dao.zonasPeriodo(periodoId)
    fun referenciasInventario(inventarioId: Long) = dao.observarReferenciasInventario(inventarioId)

    fun abrirCaja(codigo: String, tipo: String, resultado: (Boolean, String) -> Unit) {
        val usuario = sesion ?: return resultado(false, "Inicia sesión")
        val bodega = bodegaActiva?.id ?: return resultado(false, "Selecciona una bodega")
        viewModelScope.launch {
            try {
                val caja = dao.cajaPorCodigo(codigo.trim()) ?: error("Caja no registrada")
                require(dao.autorizado(usuario.id, bodega) > 0) { "Bodega no autorizada" }
                val ingreso = tipo == "INGRESO"
                val consulta = tipo == "CONSULTA_SALIDA"
                require(if (ingreso) caja.tipo == "INGRESO" else caja.tipo == "SALIDA") { "El código no corresponde a esta operación" }
                require(if (ingreso) caja.bodegaDestinoId == bodega && caja.asignadoA == usuario.id
                    else caja.bodegaOrigenId == bodega && caja.asignadoA == usuario.id) {
                    "La caja no corresponde a la bodega o al operador seleccionado"
                }
                if (!ingreso && !consulta) require(caja.sucursalDestinoId != null) { "La salida no tiene tienda de destino" }
                require(if (ingreso) caja.estado in listOf("ESPERADA", "EN_TRANSITO", "EN_REVISION")
                        else if (consulta) caja.estado in listOf("EN_TRANSITO", "EN_REVISION", "RECIBIDA", "CON_DIFERENCIA")
                        else caja.estado == "ORDEN_ASIGNADA") {
                    "La caja ya fue procesada o no está disponible"
                }
                if (ingreso) {
                    require(dao.detallesCaja(caja.id).isNotEmpty()) { "La caja no contiene productos" }
                    // Al identificar la caja por QR (o por código manual de respaldo),
                    // se registra su llegada. La comprobación y el stock son posteriores.
                    if (caja.estado != "EN_REVISION") {
                        transacciones.ejecutar {
                            require(dao.autorizado(usuario.id, bodega) > 0) { "Bodega no autorizada" }
                            require(dao.registrarLlegadaBodega(caja.id, bodega, usuario.id) == 1) {
                                "La caja cambió de estado. Actualiza la lista e inténtalo nuevamente"
                            }
                            dao.guardarEventoCaja(EventoCaja(cajaId = caja.id, usuarioId = usuario.id,
                                accion = "LLEGADA_BODEGA", observacion = "Llegada registrada en ${bodegaActiva?.nombre.orEmpty()}"))
                        }
                    }
                }
                cajaActivaId = caja.id
                modoCaja = tipo
                resultado(true, "")
            } catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo abrir la caja")) }
        }
    }

    // registro de ingresos
    fun guardarAvanceCaja(cantidades: Map<Long, Int>, posiciones: Map<Long, Long>, resultado: (Boolean, String) -> Unit) =
        operarIngreso(cantidades, posiciones, false, resultado)

    fun confirmarCaja(cantidades: Map<Long, Int>, posiciones: Map<Long, Long>, resultado: (Boolean, String) -> Unit) =
        operarIngreso(cantidades, posiciones, true, resultado)

    private fun operarIngreso(cantidades: Map<Long, Int>, posiciones: Map<Long, Long>, confirmar: Boolean,
                             resultado: (Boolean, String) -> Unit) {
        val usuario = sesion ?: return resultado(false, "Inicia sesión")
        val bodega = bodegaActiva?.id ?: return resultado(false, "Selecciona bodega")
        val id = cajaActivaId ?: return resultado(false, "Selecciona una caja")
        if (modoCaja != "INGRESO") return resultado(false, "La caja no está en modo recepción")
        viewModelScope.launch {
            try {
                transacciones.ejecutar {
                    require(dao.autorizado(usuario.id, bodega) > 0) { "Sin permiso en esta bodega" }
                    val caja = dao.cajaPorId(id) ?: error("Caja inexistente")
                    require(caja.bodegaDestinoId == bodega && caja.asignadoA == usuario.id &&
                        caja.estado == "EN_REVISION" && caja.tipo == "INGRESO") {
                        "Registra primero la llegada de la caja por QR o código manual"
                    }
                    val detalles = dao.detallesCaja(id)
                    require(detalles.isNotEmpty()) { "Caja sin productos" }
                    if (confirmar) require(cantidades.keys == detalles.map { it.id }.toSet()) {
                        "Debes contar expresamente todas las líneas (cero también se registra)"
                    }
                    if (confirmar) {
                        detalles.filter { dao.productoPorId(it.productoId)?.pendienteCatalogo == true }.forEach { d ->
                            val nuevo = dao.productoPorId(d.productoId)!!
                            require(nuevo.sucursalRegistroId == caja.bodegaDestinoId.let { bid ->
                                dao.bodegaAdministradaPorId(bid)?.sucursalId
                            }) { "Producto nuevo destinado a otra sucursal" }
                            require(!nuevo.qrVinculado.isNullOrBlank()) {
                                "El jefe de bodega debe vincular el QR de ${nuevo.codigo} antes de confirmar"
                            }
                            require((cantidades[d.id] ?: 0) > 0) {
                                "No se recibió ninguna unidad de ${nuevo.codigo}; conserva la entrega pendiente"
                            }
                        }
                    }
                    val campañaEnCurso = db.campaniasMensualesDao().campañaActiva("BODEGA", bodega) > 0
                    val recepcion = if (campañaEnCurso) dao.posicionesActuales(bodega).firstOrNull {
                        it.tipo == "RECEPCION" && it.activa
                    } ?: error("Esta bodega no tiene zona de recepción") else null
                    detalles.forEach { d ->
                        val unidades = cantidades[d.id] ?: if (confirmar) error("Falta un conteo") else 0
                        val posicion = recepcion?.id ?: posiciones[d.id] ?: error("Indica una posición por producto")
                        require(unidades in 0..100000) { "Cantidad de recepción fuera de rango" }
                        require(dao.posicionPorId(posicion)?.bodegaId == bodega) { "Posición fuera de la bodega" }
                        val categoria = dao.productoPorId(d.productoId)?.categoria ?: error("Producto no encontrado")
                        require(posicionCompatibleBodega(dao, dao.posicionPorId(posicion)!!, categoria)) {
                            "Elige un estante de $categoria o Reserva para recibir este producto"
                        }
                        if (confirmar) require(dao.posicionBloqueada(posicion) == 0 &&
                            dao.posicionCongeladaPorCampania(posicion) == 0) { "Estante bloqueado por inventario mensual" }
                        dao.actualizarDetalleCaja(d.copy(cantidadContadaFisica = unidades,
                            cantidadRecibida = if (confirmar) minOf(unidades, d.cantidadEsperada) else 0,
                            posicionDestinoId = posicion))
                    }
                    if (confirmar) {
                        val diferencia = detalles.any { (cantidades[it.id] ?: 0) != it.cantidadEsperada }
                        detalles.forEach { d ->
                            val contadas = cantidades[d.id] ?: 0
                            val posicion = recepcion?.id ?: posiciones.getValue(d.id)
                            val aceptadas = minOf(contadas, d.cantidadEsperada)
                            if (contadas != d.cantidadEsperada) dao.guardarIncidenciaCaja(
                                IncidenciaCaja(cajaId = id, productoId = d.productoId,
                                    esperado = d.cantidadEsperada, contado = contadas))
                            if (aceptadas > 0) {
                                val actual = dao.existencia(d.productoId, posicion)
                                if (actual == null) dao.guardarExistencia(
                                    Existencia(productoId = d.productoId, posicionId = posicion, cantidad = aceptadas))
                                else dao.sumar(actual.id, aceptadas)
                                dao.guardarMovimiento(Movimiento(usuarioId = usuario.id, bodegaId = bodega,
                                    productoId = d.productoId, posicionOrigen = 0, posicionDestino = posicion,
                                    cantidad = aceptadas, tipo = "RECEPCION_CAJA"))
                            }
                        }
                        // El alta del catálogo ocurre junto al movimiento de stock, de forma atómica.
                        detalles.forEach { d ->
                            val nuevo = dao.productoPorId(d.productoId)
                            if (nuevo?.pendienteCatalogo == true) {
                                require(dao.activarProductoRecibido(d.productoId) == 1) {
                                    "El producto nuevo no pudo activarse en catálogo"
                                }
                            }
                        }
                        dao.actualizarCaja(caja.copy(estado = if (diferencia) "CON_DIFERENCIA" else "RECIBIDA"))
                        // finalizar la solicitud externa al recibir la caja
                        val externas = db.abastecimientoExternoDao()
                        val solicitudExterna = externas.solicitudPorCaja(id)
                        if (solicitudExterna != null) {
                            val estadoExterno = if (diferencia) "CON_DIFERENCIA" else "RECIBIDA"
                            if (externas.completarEntrega(id, estadoExterno) == 1) {
                                externas.nuevoEvento(EventoSolicitudExterna(solicitudId = solicitudExterna.id,
                                    usuarioId = usuario.id, accion = estadoExterno,
                                    detalle = "Recepción de ${caja.codigo}"))
                            }
                        }
                        dao.guardarEventoCaja(EventoCaja(cajaId = id, usuarioId = usuario.id,
                            accion = if (diferencia) "RECEPCION_CON_DIFERENCIA" else "RECEPCION_CONFIRMADA"))
                    } else {
                        // Guardar un avance no sustituye el registro de llegada.
                        dao.guardarEventoCaja(EventoCaja(cajaId = id, usuarioId = usuario.id, accion = "AVANCE_RECEPCION"))
                    }
                }
                resultado(true, if (confirmar) "Recepción registrada" else "Avance guardado")
            } catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo guardar")) }
        }
    }

    // preparar orden de salida
    data class RegistroPreparacion(val detalleId: Long, val posicionId: Long, val cantidad: Int)

    fun guardarAvanceSalida(lineas: List<RegistroPreparacion>, resultado: (Boolean, String) -> Unit) =
        operarSalida(lineas, false, resultado)

    fun confirmarSalida(lineas: List<RegistroPreparacion>, resultado: (Boolean, String) -> Unit) =
        operarSalida(lineas, true, resultado)

    private fun operarSalida(lineas: List<RegistroPreparacion>, confirmar: Boolean,
                            resultado: (Boolean, String) -> Unit) {
        val usuario = sesion ?: return resultado(false, "Inicia sesión")
        val bodega = bodegaActiva?.id ?: return resultado(false, "Selecciona bodega")
        val id = cajaActivaId ?: return resultado(false, "Selecciona una caja")
        if (modoCaja != "SALIDA") return resultado(false, "La caja no está en preparación")
        viewModelScope.launch {
            try {
                transacciones.ejecutar {
                    require(dao.autorizado(usuario.id, bodega) > 0) { "Sin permiso en esta bodega" }
                    val caja = dao.cajaPorId(id) ?: error("Caja inexistente")
                    require(caja.tipo == "SALIDA" && caja.bodegaOrigenId == bodega &&
                        caja.asignadoA == usuario.id && caja.estado == "ORDEN_ASIGNADA") {
                        "Esta orden ya fue enviada o no está asignada a ti"
                    }
                    val tiendaId = caja.sucursalDestinoId ?: error("La orden no tiene tienda de destino")
                    require(dao.existeSucursal(tiendaId) == 1 && dao.abasteceSucursal(bodega, tiendaId) == 1) {
                        "La tienda de destino no está autorizada para esta bodega"
                    }
                    val detalles = dao.detallesCaja(id)
                    require(detalles.isNotEmpty()) { "Orden sin productos" }
                    val ids = detalles.associateBy { it.id }
                    require(lineas.all { it.cantidad in 0..100000 && it.detalleId in ids }) { "Preparación no válida" }
                    val registradas = lineas.filter { it.cantidad > 0 }
                    require(registradas.map { it.detalleId to it.posicionId }.distinct().size == registradas.size) {
                        "No repitas un mismo producto y estante"
                    }
                    val porDetalle = registradas.groupBy { it.detalleId }
                    detalles.forEach { d ->
                        val total = porDetalle[d.id].orEmpty().sumOf { it.cantidad }
                        require(total <= d.cantidadEsperada) { "La preparación excede la orden" }
                        if (confirmar) require(total == d.cantidadEsperada) {
                            "Completa todas las unidades de ${d.productoId} antes de despachar"
                        }
                    }
                    registradas.forEach { fila ->
                        require(dao.posicionBloqueada(fila.posicionId) == 0 && dao.posicionCongeladaPorCampania(fila.posicionId) == 0) {
                            "Este estante está congelado hasta finalizar la campaña mensual"
                        }
                        require(dao.posicionPorId(fila.posicionId)?.bodegaId == bodega) {
                            "Una posición no corresponde a la bodega"
                        }
                    }
                    // validacion del stock reservado
                    val agrupadas = registradas.groupBy { ids.getValue(it.detalleId).productoId to it.posicionId }
                    agrupadas.forEach { (clave, filas) ->
                        val (producto, posicion) = clave
                        val stock = dao.existencia(producto, posicion)?.cantidad ?: 0
                        val reservadoOtros = dao.stockReservadoCajas(producto, posicion, id)
                        require(stock - reservadoOtros >= filas.sumOf { it.cantidad }) {
                            "Stock insuficiente: hay unidades preparadas para otra orden"
                        }
                    }
                    dao.borrarPreparacionesCaja(id)
                    registradas.forEach { fila ->
                        dao.guardarPreparacionCaja(PreparacionCaja(cajaId = id,
                            productoId = ids.getValue(fila.detalleId).productoId,
                            posicionId = fila.posicionId, cantidad = fila.cantidad))
                    }
                    detalles.forEach { d ->
                        val asignadas = porDetalle[d.id].orEmpty()
                        dao.actualizarDetalleCaja(d.copy(cantidadVerificada = asignadas.sumOf { it.cantidad },
                            posicionId = asignadas.firstOrNull()?.posicionId))
                    }
                    if (confirmar) {
                        // queda reservado hasta la revision del jefe
                        dao.actualizarCaja(caja.copy(estado = "PENDIENTE_REVISION", preparadoPor = usuario.id,
                            revisorId = null))
                        dao.guardarEventoCaja(EventoCaja(cajaId = id, usuarioId = usuario.id,
                            accion = "PREPARACION_TERMINADA", observacion = "Pendiente de revisión de jefatura"))
                    } else {
                        if (caja.estado != "ORDEN_ASIGNADA") dao.actualizarCaja(caja.copy(estado = "ORDEN_ASIGNADA"))
                        dao.guardarEventoCaja(EventoCaja(cajaId = id, usuarioId = usuario.id,
                            accion = "AVANCE_PREPARACION"))
                    }
                }
                resultado(true, if (confirmar) "Preparación enviada a revisión de jefatura" else "Avance guardado")
            } catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo preparar la salida")) }
        }
    }

    // Control comun de sesion y resultado.
    private fun ejecutar(tarea: suspend (Long, Long) -> Unit, resultado: (Boolean, String) -> Unit) {
        val user = sesion ?: return resultado(false, "No has iniciado sesión")
        val bid = bodegaActiva?.id ?: return resultado(false, "Elige una bodega")
        viewModelScope.launch {
            try { tarea(user.id, bid); resultado(true, "Guardado correctamente") }
            catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "Error al guardar")) }
        }
    }
    // Entrada de la solicitud de traslado.
    fun trasladar(producto: Long, origen: Long, destino: Long, cantidad: Int, resultado: (Boolean, String) -> Unit) =
        ejecutar({ uid, bid -> registrarTraslado(uid, bid, producto, origen, destino, cantidad) }, resultado)

    private fun hash(clave: String, sal: ByteArray): String = hashClave(clave, sal)

    private suspend fun inicializar() {
        // Primera transacción: acceso garantizado aunque la demo de inventario falle.
        transacciones.ejecutar {
            if (dao.numeroUsuarios() == 0) {
                asegurarAccesoBasicoTrasFalloInicial(dao, ::hash)
            }
        }
        // Segunda transacción: catálogo y operaciones. Reintentable en próximas aperturas
        // SOLO cuando el catálogo demo sigue vacío, sin sobrescribir operaciones existentes.
        transacciones.ejecutar {
            cargarDatosIniciales(dao, db.preciosVentaDao(), db.abastecimientoExternoDao(),
                db.operacionesTiendaDao(), db.informesGerenciaDao(), ::hash)
        }
    }

    // estantes verificados vacíos, asociados a la tarea del operador.
    fun estantesVaciosInventario(periodoId: Long): Flow<List<VerificacionEstanteVacio>> =
        dao.estantesVacios("BODEGA", periodoId)

    fun confirmarEstanteVacioInventario(periodoId: Long, posicionId: Long,
                                        resultado: (Boolean, String) -> Unit) {
        val usuario = sesion ?: return resultado(false, "Inicia sesión")
        val bodega = bodegaActiva ?: return resultado(false, "Selecciona una bodega")
        if (usuario.rol != "OPERADOR_BODEGA") return resultado(false, "Solo el operador puede confirmar estantes")
        viewModelScope.launch {
            try {
                transacciones.ejecutar {
                    validarInventario(usuario.id, bodega.id, periodoId, emptyList(), permitirVacio = true)
                    require(posicionId in dao.zonasPeriodoActuales(periodoId)) { "Estante no asignado" }
                    val general = dao.periodoPorId(periodoId)?.inventarioBodegaId ?: error("Inventario no disponible")
                    dao.borrarBorradorEstante(periodoId, posicionId)
                    dao.referenciasInventario(general).filter { it.posicionId == posicionId }
                        .forEach { ref ->
                            dao.guardarFilaBorrador(BorradorInventario(periodoId = periodoId,
                                productoId = ref.productoId, posicionId = posicionId, cantidad = 0))
                        }
                    dao.guardarEstanteVacio(VerificacionEstanteVacio("BODEGA", periodoId,
                        posicionId, usuario.id))
                    dao.guardarEventoAdministrativo(EventoAdministrativo(sucursalId = bodega.sucursalId,
                        usuarioId = usuario.id, accion = "ESTANTE_VACIO_BODEGA",
                        detalle = "Inventario $general; tarea $periodoId; estante $posicionId; revisión física sin productos"))
                }
                resultado(true, "Estante vacío confirmado. Jefatura revisará las diferencias")
            } catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo confirmar el estante")) }
        }
    }

    fun reabrirEstanteVacioInventario(periodoId: Long, posicionId: Long,
                                      resultado: (Boolean, String) -> Unit) {
        val usuario = sesion ?: return resultado(false, "Inicia sesión")
        val bodega = bodegaActiva ?: return resultado(false, "Selecciona una bodega")
        if (usuario.rol != "OPERADOR_BODEGA") return resultado(false, "Acceso de operador requerido")
        viewModelScope.launch {
            try {
                transacciones.ejecutar {
                    validarInventario(usuario.id, bodega.id, periodoId, emptyList(), permitirVacio = true)
                    require(dao.quitarEstanteVacio("BODEGA", periodoId, posicionId) == 1) { "El estante no estaba marcado vacío" }
                    dao.guardarEventoAdministrativo(EventoAdministrativo(sucursalId = bodega.sucursalId,
                        usuarioId = usuario.id, accion = "REABRIR_ESTANTE_BODEGA",
                        detalle = "Tarea $periodoId; estante $posicionId; se vuelve al conteo manual"))
                }
                resultado(true, "Puedes volver a registrar productos en este estante")
            } catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo reabrir el estante")) }
        }
    }

    // registro del inventario
    data class RegistroInventario(val productoId: Long, val posicionId: Long, val cantidad: Int)

    fun guardarBorradorInventario(periodoId: Long, lineas: List<RegistroInventario>,
                                resultado: (Boolean, String) -> Unit) {
        val usuario = sesion ?: return resultado(false, "Inicia sesión")
        val bodega = bodegaActiva?.id ?: return resultado(false, "Selecciona una bodega")
        viewModelScope.launch {
            try {
                transacciones.ejecutar {
                    validarInventario(usuario.id, bodega, periodoId, lineas, permitirVacio = true)
                    val vacios = dao.estantesVaciosActuales("BODEGA", periodoId).map { it.posicionId }.toSet()
                    require(lineas.none { it.posicionId in vacios && it.cantidad != 0 }) {
                        "Un estante confirmado vacío no puede contener cantidades positivas"
                    }
                    dao.borrarBorradorInventario(periodoId)
                    lineas.forEach { l ->
                        dao.guardarFilaBorrador(BorradorInventario(periodoId = periodoId,
                            productoId = l.productoId, posicionId = l.posicionId, cantidad = l.cantidad))
                    }
                }
                resultado(true, "Borrador guardado correctamente")
            } catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo guardar borrador")) }
        }
    }

    private suspend fun validarInventario(uid: Long, bid: Long, periodoId: Long,
                                          lineas: List<RegistroInventario>, permitirVacio: Boolean) {
        require(dao.autorizado(uid, bid) > 0) { "Bodega no autorizada" }
        val periodo = dao.periodoPorId(periodoId) ?: error("Inventario no encontrado")
        require(periodo.estado == "ABIERTO" && periodo.bodegaId == bid && periodo.asignadoA == uid) {
            "No hay un inventario mensual abierto para ti"
        }
        val general = periodo.inventarioBodegaId ?: error("Inventario anterior: solicita a jefatura abrir uno nuevo por zonas")
        require(dao.inventarioBodegaPorId(general)?.estado == "ABIERTO") { "El inventario no está abierto" }
        val zonas = dao.zonasPeriodoActuales(periodoId).toSet()
        require(zonas.isNotEmpty()) { "No hay estanterías asignadas" }
        require(lineas.all { it.posicionId in zonas }) { "El conteo incluye una estantería sin asignación" }
        if (!permitirVacio) {
            val referencia = dao.referenciasInventario(general).filter { it.posicionId in zonas }
            val registradas = lineas.map { it.productoId to it.posicionId }.toSet()
            require(referencia.all { (it.productoId to it.posicionId) in registradas }) {
                "Faltan productos del stock inicial. Regístralos, incluso si físicamente encontraste cero"
            }
        }
        require(lineas.distinctBy { it.productoId to it.posicionId }.size == lineas.size) {
            "Hay productos y posiciones repetidos"
        }
        lineas.forEach { l ->
            require(l.cantidad in 0..100000) { "Cantidad de inventario fuera de rango" }
            require(dao.productoPorId(l.productoId) != null) { "Producto no registrado" }
            require(dao.posicionPorId(l.posicionId)?.bodegaId == bid) {
                "Selecciona una posición válida para cada producto"
            }
        }
    }

    fun guardarInventarioMensual(periodoId: Long, lineas: List<RegistroInventario>, revisionFisica: Boolean,
                                resultado: (Boolean, String) -> Unit) {
        val usuario = sesion ?: return resultado(false, "Inicia sesión")
        val bodega = bodegaActiva?.id ?: return resultado(false, "Selecciona una bodega")
        viewModelScope.launch {
            try {
                transacciones.ejecutar {
                    validarInventario(usuario.id, bodega, periodoId, lineas, permitirVacio = false)
                    val zonas = dao.zonasPeriodoActuales(periodoId).toSet()
                    val vacios = dao.estantesVaciosActuales("BODEGA", periodoId).map { it.posicionId }.toSet()
                    require(vacios.all { it in zonas }) { "Hay verificaciones fuera de la tarea" }
                    require(lineas.none { it.posicionId in vacios && it.cantidad != 0 }) {
                        "Hay unidades positivas en un estante confirmado vacío"
                    }
                    require(zonas.all { z -> z in vacios || lineas.any { it.posicionId == z } }) {
                        "Marca los estantes sin productos como vacíos o registra sus conteos"
                    }
                    require(revisionFisica) { "Confirme que comprobó físicamente los estantes asignados" }
                    require(dao.guardarVerificacionFisica(periodoId, usuario.id, bodega,
                        System.currentTimeMillis()) == 1) { "No se pudo registrar la verificación física" }
                    require(dao.entregarPeriodo(periodoId, usuario.id, bodega) == 1) { "Este inventario ya fue entregado" }
                    lineas.forEach { linea ->
                        val saldoAlEntregar = dao.referenciasInventario(
                            dao.periodoPorId(periodoId)!!.inventarioBodegaId!!)
                            .firstOrNull { it.productoId == linea.productoId && it.posicionId == linea.posicionId }?.cantidad ?: 0
                        require((dao.existencia(linea.productoId, linea.posicionId)?.cantidad ?: 0) == saldoAlEntregar) {
                            "El stock cambió desde la apertura: informa al jefe y repite el conteo"
                        }
                        dao.guardarLineaInventario(LineaInventario(periodoId = periodoId,
                            productoId = linea.productoId, posicionId = linea.posicionId,
                            cantidadContada = linea.cantidad, stockAlEntregar = saldoAlEntregar))
                    }
                    dao.borrarBorradorInventario(periodoId)
                    val general = dao.periodoPorId(periodoId)!!.inventarioBodegaId!!
                    if (dao.tareasSinEntregar(general) == 0) dao.marcarInventarioParaRevision(general)
                }
                resultado(true, "Conteo entregado a jefatura")
            } catch (e: Exception) { resultado(false, mensajeErrorUsuario(e, "No se pudo guardar el inventario")) }
        }
    }

    // Reglas y cambios del traslado.
    private suspend fun registrarTraslado(usuario: Long, bodega: Long, producto: Long, origen: Long, destino: Long, cantidad: Int) = transacciones.ejecutar {
        require(cantidad > 0) { "La cantidad debe ser mayor a cero" }
        require(origen != destino) { "Selecciona una posición de destino diferente" }
        require(dao.autorizado(usuario, bodega) > 0) { "Acceso no autorizado a esta bodega" }
        require(dao.posicionPorId(origen)?.bodegaId == bodega && dao.posicionPorId(destino)?.bodegaId == bodega) {
            "El traslado debe ocurrir dentro de la bodega seleccionada"
        }
        require(dao.posicionBloqueada(origen) == 0 && dao.posicionBloqueada(destino) == 0 &&
            dao.posicionCongeladaPorCampania(origen) == 0 && dao.posicionCongeladaPorCampania(destino) == 0) {
            "Origen o destino bloqueado por inventario mensual"
        }
        val productoActual = dao.productoPorId(producto) ?: error("Producto no registrado")
        val estanteDestino = dao.posicionPorId(destino) ?: error("Estante de destino inexistente")
        require(posicionCompatibleBodega(dao, estanteDestino, productoActual.categoria)) {
            "Destino de categoría incorrecta: elige un estante de ${productoActual.categoria} o Reserva"
        }
        val actual = dao.existencia(producto, origen) ?: error("No hay stock de ese producto en el origen")
        val reservado = dao.stockReservadoCajas(producto, origen, 0)
        require(actual.cantidad - reservado >= cantidad) { "Hay unidades reservadas en preparaciones pendientes" }
        // Comprueba que pueda descontarse el stock.
        require(dao.restarSiAlcanza(actual.id, cantidad) == 1) { "Stock insuficiente" }
        val destinoActual = dao.existencia(producto, destino)
        if (destinoActual == null) dao.guardarExistencia(Existencia(productoId = producto, posicionId = destino, cantidad = cantidad))
        else dao.sumar(destinoActual.id, cantidad)
        // Registro del movimiento realizado.
        dao.guardarMovimiento(Movimiento(usuarioId = usuario, bodegaId = bodega, productoId = producto,
            posicionOrigen = origen, posicionDestino = destino, cantidad = cantidad))
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = OperadorViewModel(app) as T
    }
}
