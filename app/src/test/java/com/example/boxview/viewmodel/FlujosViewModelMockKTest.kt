package com.example.boxview.viewmodel

import android.app.Application
import com.example.boxview.modelo.*
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FlujosViewModelMockKTest {
    private val app = mockk<Application>(relaxed = true)
    private val db = mockk<AppDatabase>()
    private val dao = mockk<InventarioDao>(relaxed = true)
    private val externo = mockk<AbastecimientoExternoDao>(relaxed = true)
    private val productos = mockk<ProductosDao>(relaxed = true)
    private val cajas = mockk<CajasDao>(relaxed = true)
    private val administracion = mockk<AdministracionDao>(relaxed = true)
    private val operaciones = mockk<OperacionesTiendaDao>(relaxed = true)
    private val precios = mockk<PreciosVentaDao>(relaxed = true)
    private val informes = mockk<InformesGerenciaDao>(relaxed = true)
    private val campanias = mockk<CampaniasMensualesDao>(relaxed = true)
    private val inventarios = mockk<InventariosDao>(relaxed = true)
    // Ejecuta la lógica dentro de la transacción; la atomicidad real pertenece a las pruebas Room.
    private val tx = object : TransaccionesRoom {
        override suspend fun <T> ejecutar(bloque: suspend () -> T): T = bloque()
    }
    private fun usuario(rol: String) = Usuario(7, "Usuario", "usuario@boxview.cl", "hash", "sal", rol)
    private val admin = usuario("ADMIN_SUCURSAL")
    private val jefe = usuario("JEFE_BODEGA")
    private val jefeTienda = usuario("JEFE_TIENDA")
    private val trabajador = usuario("TRABAJADOR_TIENDA")
    private val gerente = usuario("GERENTE")
    private val tienda = Sucursal(1, "Alameda")
    private val bodega = Bodega(2, 1, "Bodega Alameda")
    private val producto = Producto(3, "ROP-003", "Polera", "Vestuario", sucursalRegistroId = 1)

    @Before fun configurar() {
        Dispatchers.setMain(StandardTestDispatcher())
        every { db.inventarioDao() } returns dao
        every { db.abastecimientoExternoDao() } returns externo
        every { db.productosDao() } returns productos
        every { db.cajasDao() } returns cajas
        every { db.administracionDao() } returns administracion
        every { db.operacionesTiendaDao() } returns operaciones
        every { db.preciosVentaDao() } returns precios
        every { db.informesGerenciaDao() } returns informes
        every { db.campaniasMensualesDao() } returns campanias
        every { db.inventariosDao() } returns inventarios
    }
    @After fun finalizar() { Dispatchers.resetMain() }

    private fun TestScope.respuesta(esperada: Boolean, texto: String = "", operacion: ((Boolean, String) -> Unit) -> Unit) {
        val respuestas = mutableListOf<Pair<Boolean, String>>()
        operacion { ok, mensaje -> respuestas.add(ok to mensaje) }
        runCurrent()
        assertEquals("La operación debe responder una sola vez", 1, respuestas.size)
        assertEquals(respuestas.single().second, esperada, respuestas.single().first)
        assertTrue("Se esperaba el texto '$texto'; respuesta: ${respuestas.single().second}", respuestas.single().second.contains(texto))
    }
    private fun adminVM() = AdministradorViewModel(app, db, tx)
    private fun jefeVM() = JefeBodegaViewModel(app, db, tx)
    private fun tiendaVM() = TrabajadorTiendaViewModel(app, db, tx)
    private fun jefeTiendaVM() = JefeTiendaViewModel(app, db, tx)
    private fun externoVM() = AbastecimientoExternoViewModel(app, db, tx)
    private fun informeVM() = InformeGerenciaViewModel(app, db, tx)

    @Test fun ordenConservaDatosEnMismaBodegaYReiniciaAlCambiar() {
        val vm = jefeVM()
        vm.prepararOrden(2); vm.elegirDestinoOrden(1); vm.elegirOperadorOrden(7)
        vm.elegirProductoOrden(1, 3); vm.cambiarCantidadOrden(1, "12a34567")
        vm.anadirProductoOrden(); vm.elegirProductoOrden(2, 4); vm.cambiarCantidadOrden(2, "8")
        vm.prepararOrden(2)
        assertEquals(listOf(FilaOrdenNueva(1, 3, "123456"), FilaOrdenNueva(2, 4, "8")), vm.formularioOrden.value.filas)
        assertEquals(1L, vm.formularioOrden.value.destino)
        assertEquals(7L, vm.formularioOrden.value.operador)
        vm.quitarProductoOrden(1); vm.quitarProductoOrden(2)
        assertEquals(listOf(FilaOrdenNueva(2, 4, "8")), vm.formularioOrden.value.filas)
        vm.reiniciarOrden(); assertEquals(FormularioOrdenModel(bodegaId = 2), vm.formularioOrden.value)
        vm.prepararOrden(4); assertEquals(FormularioOrdenModel(bodegaId = 4), vm.formularioOrden.value)
    }
    @Test fun formularioOperadorEliminaCredencialesAlCerrarSesion() {
        val vm = jefeVM()
        vm.cambiarNombreOperador("Camila"); vm.cambiarCorreoOperador("c@boxview.cl")
        vm.cambiarRutOperador("12345678-5"); vm.cambiarClaveOperador("claveDemo")
        assertEquals(FormularioOperadorModel("Camila", "c@boxview.cl", "12345678-5", "claveDemo"), vm.formularioOperador.value)
        vm.prepararOrden(2); vm.cerrarSesion()
        assertEquals(FormularioOperadorModel(), vm.formularioOperador.value)
        assertEquals(FormularioOrdenModel(), vm.formularioOrden.value)
    }
    @Test fun reposicionRechazaDuplicadosYCantidadesInvalidas() {
        val vm = jefeTiendaVM()
        vm.cambiarBodega(2); vm.cambiarProducto(3); vm.cambiarCantidad("12")
        vm.cambiarCantidad("-3"); vm.cambiarCantidad("1234567")
        assertEquals("12", vm.reposicion.value.cantidad)
        vm.agregarLineaReposicion(3, 12); vm.agregarLineaReposicion(3, 99); vm.agregarLineaReposicion(4, 0)
        vm.cargarSugerencias(listOf(3L to 8, 5L to 4, 6L to 100001))
        vm.cambiarCantidadLinea(5, "x"); vm.cambiarCantidadLinea(5, "6")
        assertEquals(listOf(LineaReposicionTiendaModel(3, "12"), LineaReposicionTiendaModel(5, "6")), vm.reposicion.value.lineas)
        vm.quitarLineaReposicion(3); assertEquals(listOf(LineaReposicionTiendaModel(5, "6")), vm.reposicion.value.lineas)
        vm.cambiarCantidad(""); assertEquals("", vm.reposicion.value.cantidad)
        vm.reiniciarReposicion(); assertEquals(FormularioReposicionTiendaModel(), vm.reposicion.value)
    }
    @Test fun formularioTrabajadorSeLimpiaAlCerrarSesion() {
        val vm = jefeTiendaVM()
        vm.cambiarNombre("Ana"); vm.cambiarCorreo("ana@boxview.cl"); vm.cambiarRut("12345678-5"); vm.cambiarClave("claveDemo")
        assertEquals(FormularioTrabajadorTiendaModel("Ana", "ana@boxview.cl", "12345678-5", "claveDemo"), vm.trabajador.value)
        vm.agregarLineaReposicion(3, 4); vm.cerrarSesion()
        assertEquals(FormularioTrabajadorTiendaModel(), vm.trabajador.value)
        assertEquals(FormularioReposicionTiendaModel(), vm.reposicion.value)
    }
    @Test fun trasladoReiniciaUbicacionesAlCambiarProducto() {
        val vm = tiendaVM()
        vm.elegirProductoTraslado(3); vm.elegirOrigenTraslado(11); vm.elegirDestinoTraslado(12)
        vm.cambiarCantidadTraslado("5"); vm.cambiarCantidadTraslado("-1"); vm.cambiarCantidadTraslado("1234567")
        assertEquals(FormularioTrasladoModel(3, 11, 12, "5"), vm.formularioTraslado.value)
        vm.elegirProductoTraslado(4); assertEquals(FormularioTrasladoModel(productoId = 4), vm.formularioTraslado.value)
        vm.limpiarFormularioTraslado(); assertEquals(FormularioTrasladoModel(), vm.formularioTraslado.value)
    }
    @Test fun recepcionLimitaDistribucionYAnulaComprobacionAlEditar() {
        val vm = tiendaVM()
        vm.prepararRecepcion(9); vm.agregarUbicacionRecepcion(1)
        vm.cambiarCantidadRecepcion(1, "4", 5); vm.cambiarPosicionRecepcion(1, 11, 5)
        vm.marcarRecepcionComprobada(true); vm.sumarUnidadRecepcion(1, 5); vm.sumarUnidadRecepcion(1, 5)
        val estado = vm.formularioRecepcion.value
        assertEquals("6", estado.cantidades[1L]); assertEquals("5", estado.ubicaciones.single().cantidad)
        assertFalse(estado.comprobado)
        vm.cambiarCantidadRecepcion(1, "no", 5); assertEquals(estado, vm.formularioRecepcion.value)
        vm.cambiarUnidadesUbicacion(1, "2"); vm.agregarUbicacionRecepcion(1)
        vm.cambiarPosicionRecepcion(2, 12, 5)
        assertEquals(listOf("2", "3"), vm.formularioRecepcion.value.ubicaciones.map { it.cantidad })
        vm.cambiarUnidadesUbicacion(2, "-1"); assertEquals("3", vm.formularioRecepcion.value.ubicaciones.last().cantidad)
        vm.quitarUbicacionRecepcion(1); assertEquals(1, vm.formularioRecepcion.value.ubicaciones.size)
        vm.ubicarTodoEnRecepcion(1, 13, 5); assertEquals(13L, vm.formularioRecepcion.value.ubicaciones.single().posicionId)
        vm.ubicarTodoEnRecepcion(1, 13, 0); assertTrue(vm.formularioRecepcion.value.ubicaciones.isEmpty())
        vm.cambiarObservacionRecepcion("x".repeat(350)); assertEquals(300, vm.formularioRecepcion.value.observacion.length)
        vm.prepararRecepcion(9); assertEquals("6", vm.formularioRecepcion.value.cantidades[1L])
        vm.prepararRecepcion(10); assertEquals(FormularioRecepcionModel(cajaId = 10), vm.formularioRecepcion.value)
        vm.cerrarSesion(); assertEquals(FormularioRecepcionModel(), vm.formularioRecepcion.value)
    }
    @Test fun administradorSeleccionaSoloSucursalAutorizada() = runTest {
        val vm = adminVM()
        coEvery { dao.administradorAutorizado(7, 1) } returns 1
        respuesta(true) { vm.elegirSucursal(admin, tienda, it) }
        respuesta(false, "Sucursal no autorizada") { vm.elegirSucursal(admin, Sucursal(2,"Otra"), it) }
        assertEquals(tienda, vm.sucursalActiva); vm.cerrarSesion(); assertNull(vm.sucursalActiva)
    }
    @Test fun minimoGuardaValorYPermiteRestaurarGeneral() = runTest {
        val vm = adminVM()
        coEvery { dao.administradorAutorizado(7, 1) } returns 1
        coEvery { dao.productoPorId(3) } returns producto
        respuesta(true) { vm.guardarMinimo(admin, 1, 3, 0, it) }
        coVerify { dao.guardarMinimoSucursal(MinimoSucursal(1, 3, 0)) }
        respuesta(true) { vm.guardarMinimo(admin, 1, 3, null, it) }
        coVerify { dao.borrarMinimoSucursal(1, 3) }
        respuesta(false, "mínimo") { vm.guardarMinimo(admin, 1, 3, -1, it) }
        respuesta(false, "mínimo") { vm.guardarMinimo(admin, 1, 3, 100001, it) }
        coVerify(exactly = 1) { dao.guardarMinimoSucursal(any()) }
    }
    @Test fun minimoNoPermiteOtraSucursalNiOtroRol() = runTest {
        val vm = adminVM()
        respuesta(false, "permisos") { vm.guardarMinimo(admin, 2, 3, 4, it) }
        respuesta(false, "permisos") { vm.guardarMinimo(jefe, 1, 3, 4, it) }
        coVerify(exactly = 0) { dao.guardarMinimoSucursal(any()) }
    }
    @Test fun editarCatalogoNormalizaYRespetaStock() = runTest {
        val vm = adminVM()
        coEvery { dao.administradorAutorizado(7, 1) } returns 1
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.actualizarDetallesProducto(3, "Polera nueva", "Vestuario", 8) } returns 1
        respuesta(true) { vm.editarProductoCatalogo(admin, 1, 3, "  Polera   nueva ", "Vestuario", 8, it) }
        coVerify { dao.actualizarDetallesProducto(3, "Polera nueva", "Vestuario", 8) }
        coEvery { dao.ubicacionesConStockProducto(3) } returns 1
        respuesta(false, "stock") { vm.editarProductoCatalogo(admin, 1, 3, "Polera nueva", "Otra", 8, it) }
        coVerify(exactly = 1) { dao.actualizarDetallesProducto(any(), any(), any(), any()) }
    }
    @Test fun crearBodegaValidaNombreYAsignaPrincipal() = runTest {
        val vm = adminVM()
        coEvery { dao.administradorAutorizado(7, 1) } returns 1
        coEvery { dao.siguienteIdBodega() } returns 2L
        coEvery { dao.siguienteIdPosicion() } returns 11L
        coEvery { dao.configuracionSucursalActual(1) } returns null
        respuesta(false, "Nombre") { vm.crearBodega(admin, 1, "x", it) }
        coEvery { dao.nombreBodegaExiste(1, "Bodega Alameda") } returns 1
        respuesta(false, "existe") { vm.crearBodega(admin, 1, "Bodega Alameda", it) }
        coEvery { dao.nombreBodegaExiste(1, "Bodega Alameda") } returns 0
        respuesta(true) { vm.crearBodega(admin, 1, " Bodega Alameda ", it) }
        coVerify(exactly = 1) { dao.guardarBodega(bodega) }
        coVerify { dao.guardarAbastecimiento(BodegaSucursal(2,1)); dao.guardarPrincipal(1,2) }
    }
    @Test fun qrNoModificaProductoSiRolEsIncorrecto() = runTest {
        respuesta(false, "Solo jefatura") { jefeVM().vincularQr(admin, 2, 3, "QR-123", it) }
        coVerify(exactly = 0) { dao.vincularQrProducto(any(), any()) }
    }
    @Test fun qrVinculaUnaVezYRechazaDuplicados() = runTest {
        val vm = jefeVM()
        coEvery { dao.autorizadoJefe(7, 2) } returns 1
        coEvery { dao.bodegaAdministradaPorId(2) } returns bodega
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.productoPorCodigo(any()) } returns null
        coEvery { dao.productoPorQr(any()) } returns null
        coEvery { dao.vincularQrProducto(3, "QR-123") } returns 1
        respuesta(false, "caja") { vm.vincularQr(jefe, 2, 3, "CAJ-123", it) }
        respuesta(true, "QR vinculado") { vm.vincularQr(jefe, 2, 3, " QR-123 ", it) }
        coEvery { dao.productoPorId(3) } returns producto.copy(qrVinculado = "QR-123")
        respuesta(true, "ya tiene") { vm.vincularQr(jefe, 2, 3, "QR-123", it) }
        coEvery { dao.productoPorQr("QR-456") } returns producto.copy(id = 4)
        respuesta(false, "ya está vinculado") { vm.vincularQr(jefe, 2, 3, "QR-456", it) }
        coVerify(exactly = 1) { dao.vincularQrProducto(any(), any()) }
    }
    @Test fun pedidoInternoValidaYGuardaLoteCompartido() = runTest {
        val vm = jefeTiendaVM()
        coEvery { dao.jefeAutorizadoTienda(7, 1) } returns 1
        coEvery { dao.abasteceSucursal(2, 1) } returns 1
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.productoPorId(4) } returns producto.copy(id = 4)
        respuesta(false, "Selecciona") { vm.solicitarPedido(jefeTienda, 1, 2, emptyList(), it) }
        respuesta(false, "repetidos") { vm.solicitarPedido(jefeTienda, 1, 2, listOf(LineaReposicionTiendaModel(3,"1"), LineaReposicionTiendaModel(3,"2")), it) }
        respuesta(false, "cantidades") { vm.solicitarReposicion(jefeTienda, 1, 2, 3, 0, it) }
        val pedidos = mutableListOf<SolicitudReposicion>()
        coEvery { dao.guardarSolicitud(capture(pedidos)) } returns 1L
        respuesta(true, "Pedido registrado") { vm.solicitarPedido(jefeTienda, 1, 2, listOf(LineaReposicionTiendaModel(3,"2"),LineaReposicionTiendaModel(4,"5")), it) }
        assertEquals(listOf(2,5), pedidos.map { it.cantidad })
        assertNotNull(pedidos.first().loteId); assertEquals(pedidos.first().loteId, pedidos.last().loteId)
        assertTrue(pedidos.all { it.sucursalId == 1L && it.bodegaId == 2L })
    }
    @Test fun reposicionPendienteImpideNuevaSolicitud() = runTest {
        val vm = jefeTiendaVM()
        coEvery { dao.jefeAutorizadoTienda(7,1) } returns 1
        coEvery { dao.abasteceSucursal(2,1) } returns 1
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.solicitudPendiente(1,3) } returns 1
        respuesta(false,"en curso") { vm.solicitarReposicion(jefeTienda,1,2,3,5,it) }
        coVerify(exactly = 0) { dao.guardarSolicitud(any()) }
    }
    @Test fun tiendaRechazaAccesoYRecepcionSinSesion() = runTest {
        val vm = tiendaVM()
        respuesta(false,"personal de tienda") { vm.seleccionarTienda(admin,tienda,it) }
        respuesta(false,"no autorizado") { vm.seleccionarTienda(trabajador,tienda,it) }
        respuesta(false,"Selecciona") { vm.abrirCaja(trabajador,"CAJ-1",it) }
        respuesta(false,"Selecciona") { vm.confirmarRecepcion(trabajador,emptyMap(),emptyList(),"",it) }
        assertNull(vm.tiendaActiva)
    }
    @Test fun llegadaCajaVerificaDestinoYRegistraEvento() = runTest {
        val vm = tiendaVM()
        coEvery { dao.trabajadorAutorizadoTienda(7,1) } returns 1
        coEvery { dao.sucursalesActuales() } returns emptyList()
        respuesta(true) { vm.seleccionarTienda(trabajador,tienda,it) }
        val caja = Caja(9,"CAJ-1","SALIDA","Bodega",2,0,"Jefe",7,"EN_TRANSITO",sucursalDestinoId=1)
        coEvery { dao.cajaPorCodigo("CAJ-1") } returns caja.copy(sucursalDestinoId=2)
        respuesta(false,"dirigida") { vm.abrirCaja(trabajador,"CAJ-1",it) }
        coEvery { dao.cajaPorCodigo("CAJ-1") } returns caja
        coEvery { dao.detallesCaja(9) } returns listOf(DetalleCaja(cajaId=9,productoId=3,cantidadEsperada=4))
        coEvery { dao.registrarLlegadaTienda(9,1) } returns 1
        respuesta(true) { vm.abrirCaja(trabajador," CAJ-1 ",it) }
        assertEquals(9L, vm.cajaActivaId)
        coVerify(exactly=1) { dao.guardarEventoCaja(match { it.accion=="LLEGADA_TIENDA" && it.cajaId==9L }) }
        vm.salirDetalle(); assertNull(vm.cajaActivaId)
        vm.cerrarSesion(); assertNull(vm.tiendaActiva)
    }
    @Test fun solicitudExternaValidaYRegistraCompra() = runTest {
        val vm = externoVM()
        coEvery { externo.jefeAutorizadoExterno(7,2) } returns 1
        coEvery { externo.bodegaDeSucursal(2,1) } returns bodega
        coEvery { productos.productoPorId(3) } returns producto
        val linea = AbastecimientoExternoViewModel.LineaPedido(3,4)
        respuesta(false,"motivo") { vm.solicitar(jefe,bodega,"x",listOf(linea),it) }
        respuesta(false,"productos") { vm.solicitar(jefe,bodega,"Necesidad real",emptyList(),it) }
        respuesta(false,"repetidos") { vm.solicitar(jefe,bodega,"Necesidad real",listOf(linea,linea),it) }
        coEvery { externo.nuevaSolicitud(any()) } returns 9L
        respuesta(true,"Solicitud #9") { vm.solicitar(jefe,bodega," Necesidad real ",listOf(linea),it) }
        coVerify(exactly=1) { externo.nuevaLinea(LineaSolicitudExterna(solicitudId=9,productoId=3,cantidad=4)) }
        coVerify { externo.nuevoEvento(match { it.accion=="CREADA" && it.solicitudId==9L }) }
    }
    @Test fun gerenciaExigeCotizacionAntesDeAprobar() = runTest {
        val vm = externoVM()
        coEvery { externo.gerenteAutorizado(7) } returns 1
        val solicitud = SolicitudExterna(id=9,sucursalId=1,bodegaId=2,solicitanteId=7,motivo="Compra",estado="EN_GERENCIA")
        coEvery { externo.solicitudPorId(9) } returns solicitud
        coEvery { externo.lineasActuales(9) } returns emptyList()
        respuesta(false,"cotización") { vm.decidir(gerente,9,true,"",it) }
        respuesta(false,"motivo") { vm.decidir(gerente,9,false,"x",it) }
        coEvery { externo.solicitudPorId(9) } returns solicitud.copy(proveedorCotizado="Proveedor")
        coEvery { externo.lineasActuales(9) } returns listOf(LineaSolicitudExterna(solicitudId=9,productoId=3,cantidad=4,precioUnitarioCotizado=1000))
        coEvery { externo.decidir(9,7,"APROBADA",any(),"") } returns 1
        respuesta(true,"APROBADA") { vm.decidir(gerente,9,true,"",it) }
        coVerify(exactly=1) { externo.decidir(any(),any(),any(),any(),any()) }
    }
    @Test fun informeGerenciaControlaPermisosYRevisionDuplicada() = runTest {
        val vm = informeVM()
        respuesta(false,"gerencia") { vm.marcarRevisado(gerente,9,it) }
        coEvery { informes.gerenteValido(7) } returns 1
        coEvery { informes.marcarRevisado(9,7,any()) } returns 1
        respuesta(true,"revisado") { vm.marcarRevisado(gerente,9,it) }
        coEvery { informes.marcarRevisado(9,7,any()) } returns 0
        respuesta(false,"ya fue revisado") { vm.marcarRevisado(gerente,9,it) }
        coEvery { informes.revisarTienda(9,7,any()) } returns 1
        respuesta(true,"revisado") { vm.revisarTienda(gerente,9,it) }
        coEvery { informes.revisarTienda(9,7,any()) } returns 0
        respuesta(false,"ya revisado") { vm.revisarTienda(gerente,9,it) }
    }
    @Test fun informeAdminNoPuedeRevisarOtraSucursal() = runTest {
        val vm = informeVM()
        coEvery { externo.adminAutorizadoExterno(7,1) } returns 1
        coEvery { informes.sucursalInformeBodega(9) } returns 2L
        respuesta(false,"Fuera de sucursal") { vm.revisarAdmin(admin,1,"BODEGA",9,it) }
        respuesta(false,"desconocido") { vm.revisarAdmin(admin,1,"OTRO",9,it) }
        coEvery { informes.sucursalInformeBodega(9) } returns 1L
        coEvery { informes.marcarRevisado(9,7,any()) } returns 1
        respuesta(true,"Informe revisado") { vm.revisarAdmin(admin,1,"BODEGA",9,it) }
        coVerify(exactly=1) { informes.marcarRevisado(any(),any(),any()) }
    }
    @Test fun consultasAdministracionConservanFlujoDeSucursal() {
        val flujo = flowOf(listOf(producto))
        every { dao.productosSucursal(1) } returns flujo
        assertSame(flujo, adminVM().productos(1))
        verify(exactly=1) { dao.productosSucursal(1) }
    }
    @Test fun ordenBodegaNoComprometeStockReservado() = runTest {
        val vm = jefeVM()
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        coEvery { dao.existeSucursal(1) } returns 1
        coEvery { dao.abasteceSucursal(2,1) } returns 1
        coEvery { dao.autorizado(8,2) } returns 1
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.posicionesActuales(2) } returns listOf(Posicion(11,2,"P1"))
        coEvery { dao.existenciasActuales(2) } returns listOf(Existencia(productoId=3,posicionId=11,cantidad=10))
        coEvery { dao.stockReservadoCajas(3,11,0) } returns 8
        val linea = JefeBodegaViewModel.LineaOrden(3,4)
        respuesta(false,"suficientes") { vm.crearOrden(jefe,bodega,1,8,listOf(linea),it) }
        coEvery { dao.stockReservadoCajas(3,11,0) } returns 2
        coEvery { dao.siguienteIdCaja() } returns 9L
        respuesta(true,"CAJ-JEF-00009") { vm.crearOrden(jefe,bodega,1,8,listOf(linea),it) }
        coVerify(exactly=1) { dao.guardarCaja(match { it.estado=="ORDEN_ASIGNADA" && it.sucursalDestinoId==1L && it.asignadoA==8L }) }
        coVerify(exactly=1) { dao.guardarDetalleCaja(DetalleCaja(cajaId=9,productoId=3,cantidadEsperada=4)) }
    }
    @Test fun ubicacionBodegaRespetaJerarquiaYCampania() = runTest {
        val vm = jefeVM()
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        coEvery { dao.posicionesActuales(2) } returns listOf(Posicion(11,2,"P1","Pasillo", "SECCION"))
        coEvery { dao.siguienteIdPosicion() } returns 12L
        coEvery { campanias.campañaActiva("BODEGA",2) } returns 1
        respuesta(false,"campaña mensual") { vm.crearUbicacionBodega(jefe,2,"Estante","ESTANTERIA",11,it) }
        coEvery { campanias.campañaActiva("BODEGA",2) } returns 0
        respuesta(false,"superior") { vm.crearUbicacionBodega(jefe,2,"Estante","ESTANTERIA",null,it) }
        respuesta(true,"creada") { vm.crearUbicacionBodega(jefe,2," Estante ","ESTANTERIA",11,it) }
        coVerify(exactly=1) { dao.guardarPosicion(Posicion(12,2,"UB-12","Estante","ESTANTERIA",11)) }
    }
    @Test fun trasladoTiendaRespetaCongelamientoYStock() = runTest {
        val vm = tiendaVM()
        coEvery { dao.trabajadorAutorizadoTienda(7,1) } returns 1
        coEvery { dao.sucursalesActuales() } returns emptyList()
        respuesta(true) { vm.seleccionarTienda(trabajador,tienda,it) }
        coEvery { campanias.campañaActiva("TIENDA",1) } returns 1
        respuesta(false,"congelados") { vm.trasladarEnTienda(trabajador,3,11,12,4,it) }
        coEvery { campanias.campañaActiva("TIENDA",1) } returns 0
        respuesta(false,"diferentes") { vm.trasladarEnTienda(trabajador,3,11,11,4,it) }
        coEvery { dao.posicionTiendaPorId(11) } returns PosicionTienda(11,1,"P1","VENTAS","Vestuario")
        coEvery { dao.posicionTiendaPorId(12) } returns PosicionTienda(12,1,"P2","ALMACEN","Vestuario")
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.stockUbicacionTienda(1,3,11) } returns ExistenciaUbicacionTienda(9,1,3,11,8)
        coEvery { dao.stockUbicacionTienda(1,3,12) } returns null
        coEvery { dao.restarStockUbicacionTienda(9,4) } returns 0
        respuesta(false,"suficientes") { vm.trasladarEnTienda(trabajador,3,11,12,4,it) }
        coEvery { dao.restarStockUbicacionTienda(9,4) } returns 1
        respuesta(true,"trasladados") { vm.trasladarEnTienda(trabajador,3,11,12,4,it) }
        coVerify(exactly=1) { dao.guardarStockUbicacionTienda(ExistenciaUbicacionTienda(sucursalId=1,productoId=3,posicionId=12,cantidad=4)) }
        coVerify(exactly=1) { dao.guardarMovimientoUbicacionTienda(match { it.tipo=="TRASLADO_TIENDA" && it.cantidad==4 }) }
    }
    @Test fun compraDirectaAdminRechazaProductoAmbiguoYCotizacionInvalida() = runTest {
        val vm = externoVM()
        coEvery { externo.adminAutorizadoExterno(7,1) } returns 1
        coEvery { externo.bodegaDeSucursal(2,1) } returns bodega
        val nuevo = AbastecimientoExternoViewModel.NuevoProductoSolicitado("Polera", "Vestuario", 4)
        respuesta(false,"Selecciona") { vm.solicitarDesdeAdmin(admin,1,2,3,nuevo,5,"Reposición","Proveedor",1000,it) }
        respuesta(false,"Precio") { vm.solicitarDesdeAdmin(admin,1,2,3,null,5,"Reposición","Proveedor",0,it) }
        coEvery { productos.productoPorId(3) } returns producto
        coEvery { externo.nuevaSolicitud(any()) } returns 9L
        coEvery { externo.guardarProveedorCotizado(9,1,"Proveedor") } returns 1
        coEvery { externo.guardarPrecioCotizado(9,3,1000) } returns 1
        coEvery { externo.enviarAGerencia(9,1,7,any(),"") } returns 1
        respuesta(true,"enviada a Gerencia") { vm.solicitarDesdeAdmin(admin,1,2,3,null,5,"Reposición","Proveedor",1000,it) }
        coVerify(exactly=1) { externo.nuevaLinea(LineaSolicitudExterna(solicitudId=9,productoId=3,cantidad=5)) }
        coVerify(exactly=1) { administracion.guardarEventoAdministrativo(match { it.accion=="SOLICITUD_ABASTECIMIENTO" }) }
    }
    @Test fun excepcionDePersistenciaNoSePresentaComoExito() = runTest {
        val vm = adminVM()
        coEvery { dao.administradorAutorizado(7,1) } returns 1
        coEvery { dao.productoPorId(3) } throws IllegalStateException("SQLite constraint")
        respuesta(false,"No se pudo completar") { vm.guardarMinimo(admin,1,3,4,it) }
        coVerify(exactly=0) { dao.guardarMinimoSucursal(any()) }
    }
    private fun operadorVM(servidor: com.example.boxview.remoto.SesionServidorRepository): OperadorViewModel {
        coEvery { dao.numeroUsuarios() } returns 1
        coEvery { dao.numeroProductos() } returns 1
        coEvery { dao.usuarioPorCorreo(any()) } returns admin
        coEvery { dao.sucursalesActuales() } returns emptyList()
        coEvery { dao.productoPorId(any()) } returns null
        coEvery { dao.cajaPorCodigo(any()) } returns null
        every { dao.todasBodegas() } returns flowOf(listOf(bodega))
        every { dao.sucursales() } returns flowOf(listOf(tienda))
        every { dao.productos() } returns flowOf(listOf(producto))
        coEvery { servidor.cerrar() } returns true
        return OperadorViewModel(app, db, tx, servidor)
    }
    @Test fun loginServidorRechazaPerfilLocalIncompatible() = runTest {
        val servidor = mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm = operadorVM(servidor)
        runCurrent(); assertTrue(vm.preparado); assertEquals("",vm.errorInicio)
        coEvery { servidor.iniciar(admin.correo,"claveDemo") } returns com.example.boxview.remoto.UsuarioServidorResponse(70,admin.correo,"ADMIN_SUCURSAL",2)
        every { dao.sucursalesAdministradas(7) } returns flowOf(listOf(tienda))
        respuesta(false,"no coincide") { vm.ingresar(admin.correo,"claveDemo",it) }
        assertNull(vm.sesion); assertNull(vm.sucursalSesion)
        coVerify(exactly=1) { servidor.cerrar() }
    }
    @Test fun loginSinConexionNoAutorizaCuentaLocal() = runTest {
        val servidor = mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm = operadorVM(servidor)
        runCurrent(); assertTrue(vm.preparado)
        coEvery { servidor.iniciar(any(),any()) } throws java.io.IOException("sin red")
        respuesta(false,"No hay conexión") { vm.ingresar(admin.correo,"claveDemo",it) }
        assertNull(vm.sesion)
        coVerify(exactly=1) { servidor.cerrar() }
    }
    @Test fun catalogoServidorDeduplicaOrdenaYConservaSesion() = runTest {
        val servidor = mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm = operadorVM(servidor)
        runCurrent()
        coEvery { servidor.iniciar(admin.correo,"claveDemo") } returns com.example.boxview.remoto.UsuarioServidorResponse(70,admin.correo,"ADMIN_SUCURSAL",1)
        every { dao.sucursalesAdministradas(7) } returns flowOf(listOf(tienda))
        respuesta(true) { vm.ingresar(admin.correo,"claveDemo",it) }
        try {
            val p = com.example.boxview.remoto.ProductoServidorResponse(3,"ROP-003","Polera","Vestuario",4,null,1,true)
            val anterior = p.copy(id=2,codigo="ROP-002")
            coEvery { servidor.catalogoAdministracion() } returns listOf(p,anterior)
            coEvery { servidor.catalogo() } returns listOf(p)
            respuesta(true,"Catálogo actualizado") { vm.cargarCatalogoAdmin(it) }
            assertEquals(listOf(anterior,p),vm.catalogoAdmin.productos)
            assertFalse(vm.catalogoAdmin.cargando)
            respuesta(false,"no editable") { vm.editarCatalogoAdmin(p.copy(sucursalRegistroId=2),"Polera","Vestuario",4,it) }
            coVerify(exactly=0) { servidor.editarProducto(any(),any()) }
            coEvery { servidor.editarProducto(3,com.example.boxview.remoto.EditarProductoServidorRequest("Polera nueva","Vestuario",6)) } returns p.copy(nombre="Polera nueva",minimo=6)
            respuesta(true,"Cambios guardados") { vm.editarCatalogoAdmin(p," Polera  nueva ","Vestuario",6,it) }
            coVerify(exactly=1) { servidor.editarProducto(3,com.example.boxview.remoto.EditarProductoServidorRequest("Polera nueva","Vestuario",6)) }
        } finally { vm.cerrarSesion(); runCurrent() }
        assertNull(vm.sesion); assertEquals(CatalogoAdminEstado(),vm.catalogoAdmin)
        coVerify(exactly=1) { servidor.cerrar() }
    }
    @Test fun cuentaNoPuedeCambiarClaveSinSesion() = runTest {
        val servidor = mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm = operadorVM(servidor)
        runCurrent()
        respuesta(false,"Inicia sesión") { vm.cambiarClaveCuenta("anterior","Nueva123",it) }
        respuesta(false,"Inicia sesión") { vm.abrirCaja("CAJ-1","INGRESO",it) }
        respuesta(false,"No has iniciado sesión") { vm.trasladar(3,11,12,4,it) }
        coVerify(exactly=0) { servidor.cambiarClave(any(),any()) }
    }
    @Test fun bodegaNoSeDesactivaConStockOComoPrincipal() = runTest {
        val vm=adminVM()
        coEvery { dao.administradorAutorizado(7,1) } returns 1
        coEvery { dao.bodegaAdministradaPorId(2) } returns bodega
        coEvery { dao.configuracionSucursalActual(1) } returns ConfiguracionSucursal(1,2)
        respuesta(false,"principal") { vm.cambiarEstadoBodega(admin,1,2,false,it) }
        coEvery { dao.configuracionSucursalActual(1) } returns ConfiguracionSucursal(1,4)
        coEvery { dao.stockTotalBodega(2) } returns 1L
        respuesta(false,"stock") { vm.cambiarEstadoBodega(admin,1,2,false,it) }
        coEvery { dao.stockTotalBodega(2) } returns 0L
        coEvery { dao.personalActivoBodega(2) } returns 1
        respuesta(false,"personal activo") { vm.cambiarEstadoBodega(admin,1,2,false,it) }
        coEvery { dao.personalActivoBodega(2) } returns 0
        coEvery { dao.estadoBodegaAdmin(2,1,false) } returns 1
        respuesta(true,"desactivada") { vm.cambiarEstadoBodega(admin,1,2,false,it) }
        coVerify(exactly=1) { dao.estadoBodegaAdmin(2,1,false) }
    }
    @Test fun editarEmpleadoConservaIdentificadorDeAcceso() = runTest {
        val vm=adminVM()
        coEvery { dao.administradorAutorizado(7,1) } returns 1
        coEvery { dao.sucursalResponsableEmpleado(8,1) } returns 1
        coEvery { dao.usuarioPorId(8) } returns trabajador.copy(id=8,correo="trabajador@boxview.cl")
        respuesta(false,"no se puede modificar") { vm.editarEmpleado(admin,1,8,"Nombre Nuevo","otro@boxview.cl",it) }
        respuesta(true,"actualizados") { vm.editarEmpleado(admin,1,8," Nombre Nuevo "," TRABAJADOR@BOXVIEW.CL ",it) }
        coVerify(exactly=1) { dao.editarDatosEmpleado(8,"Nombre Nuevo","trabajador@boxview.cl") }
    }
    @Test fun despachoRequiereRevisorDistintoYDescuentaUnaVez() = runTest {
        val vm=jefeVM()
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        val caja=Caja(9,"CAJ-1","SALIDA","Bodega",2,0,"Jefe",8,"PENDIENTE_REVISION",preparadoPor=7,sucursalDestinoId=1)
        coEvery { dao.cajaPorId(9) } returns caja
        respuesta(false,"propia preparación") { vm.revisarDespacho(jefe,2,9,it) }
        coEvery { dao.cajaPorId(9) } returns caja.copy(preparadoPor=8)
        coEvery { dao.abasteceSucursal(2,1) } returns 1
        coEvery { dao.detallesCaja(9) } returns listOf(DetalleCaja(cajaId=9,productoId=3,cantidadEsperada=4))
        coEvery { dao.preparacionesCaja(9) } returns listOf(PreparacionCaja(cajaId=9,productoId=3,posicionId=11,cantidad=3))
        respuesta(false,"no coincide") { vm.revisarDespacho(jefe,2,9,it) }
        coEvery { dao.preparacionesCaja(9) } returns listOf(PreparacionCaja(cajaId=9,productoId=3,posicionId=11,cantidad=4))
        coEvery { dao.posicionPorId(11) } returns Posicion(11,2,"P1")
        coEvery { dao.existencia(3,11) } returns Existencia(id=20,productoId=3,posicionId=11,cantidad=10)
        coEvery { dao.restarSiAlcanza(20,4) } returns 1
        respuesta(true,"en tránsito") { vm.revisarDespacho(jefe,2,9,it) }
        coVerify(exactly=1) { dao.restarSiAlcanza(20,4) }
        coVerify(exactly=1) { dao.actualizarCaja(match { it.estado=="EN_TRANSITO" && it.revisorId==7L }) }
    }
    @Test fun cancelarOrdenConAvanceEsRechazado() = runTest {
        val vm=jefeVM()
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        val caja=Caja(9,"CAJ-1","SALIDA","Bodega",2,0,"Jefe",8,"ORDEN_ASIGNADA",sucursalDestinoId=1)
        coEvery { dao.cajaPorId(9) } returns caja
        coEvery { dao.avancesDeCaja(9) } returns 1
        respuesta(false,"ya preparó") { vm.cancelarOrden(jefe,2,9,it) }
        coEvery { dao.avancesDeCaja(9) } returns 0
        coEvery { dao.cancelarOrden(9) } returns 1
        respuesta(true,"cancelada") { vm.cancelarOrden(jefe,2,9,it) }
        coVerify(exactly=1) { dao.cancelarOrden(9); dao.reabrirSolicitudCaja(9) }
    }
    @Test fun entregaExternaSoloSeProgramaTrasAprobacion() = runTest {
        val vm=externoVM()
        coEvery { externo.adminAutorizadoExterno(7,1) } returns 1
        val sol=SolicitudExterna(id=9,sucursalId=1,bodegaId=2,solicitanteId=7,motivo="Compra",estado="EN_GERENCIA")
        coEvery { externo.solicitudPorId(9) } returns sol
        respuesta(false,"aprobación") { vm.programar(admin,1,9,8,"Proveedor",it) }
        coEvery { externo.solicitudPorId(9) } returns sol.copy(estado="APROBADA")
        coEvery { externo.bodegaDeSucursal(2,1) } returns bodega
        coEvery { externo.operadorActivoDeBodegaParaEntrega(8,2) } returns 1
        coEvery { externo.lineasActuales(9) } returns listOf(LineaSolicitudExterna(solicitudId=9,productoId=3,cantidad=4))
        coEvery { cajas.siguienteIdCaja() } returns 10L
        coEvery { cajas.cajaPorCodigo("EXT-00009") } returns null
        coEvery { externo.programarEntrega(9,1,10) } returns 1
        respuesta(true,"pendiente de recepción") { vm.programar(admin,1,9,8,"Proveedor",it) }
        coVerify(exactly=1) { cajas.guardarCaja(match { it.estado=="ESPERADA" && it.bodegaDestinoId==2L && it.asignadoA==8L }) }
        coVerify(exactly=1) { cajas.guardarDetalleCaja(DetalleCaja(cajaId=10,productoId=3,cantidadEsperada=4)) }
    }

    @Test fun recepcionCompletaYExcedentesSoloIngresanUnidadesAutorizadas() = runTest {
        val vm = tiendaVM()
        coEvery { dao.trabajadorAutorizadoTienda(7,1) } returns 1
        coEvery { dao.sucursalesActuales() } returns emptyList()
        respuesta(true) { vm.seleccionarTienda(trabajador,tienda,it) }
        val caja = Caja(9,"CAJ-1","SALIDA","Bodega",2,0,"Jefe",7,"EN_REVISION",sucursalDestinoId=1)
        val detalle = DetalleCaja(id=21,cajaId=9,productoId=3,cantidadEsperada=4)
        coEvery { dao.cajaPorCodigo("CAJ-1") } returns caja
        coEvery { dao.cajaPorId(9) } returns caja
        coEvery { dao.detallesCaja(9) } returns listOf(detalle)
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { campanias.campañaActiva("TIENDA",1) } returns 0
        coEvery { dao.posicionesTiendaActuales(1) } returns listOf(PosicionTienda(11, 1, "R", "RECEPCION", "General", tipo = "RECEPCION"),PosicionTienda(12,1,"P2","VENTAS","Vestuario"))
        coEvery { dao.existenciaTienda(1,3) } returns null
        coEvery { dao.stockUbicacionTienda(1,3,12) } returns null
        coEvery { dao.marcarRecepcionTienda(9,1,"RECIBIDA") } returns 1
        coEvery { dao.marcarRecepcionTienda(9,1,"CON_DIFERENCIA") } returns 1
        respuesta(true) { vm.abrirCaja(trabajador,"CAJ-1",it) }
        respuesta(false,"comprobar") { vm.confirmarRecepcion(trabajador,emptyMap(),emptyList(),"",it) }
        respuesta(false,"distribuir") { vm.confirmarRecepcion(trabajador,mapOf(21L to 4),listOf(DistribucionRecepcion(21,12,3)),"",it) }
        coVerify(exactly=0) { dao.marcarRecepcionTienda(any(),any(),any()) }
        respuesta(true,"correctamente") { vm.confirmarRecepcion(trabajador,mapOf(21L to 4),listOf(DistribucionRecepcion(21,12,4)),"",it) }
        assertNull(vm.cajaActivaId)
        coEvery { dao.cajaPorCodigo("CAJ-1") } returns caja.copy(estado="RECIBIDA")
        respuesta(false,"procesada") { vm.abrirCaja(trabajador,"CAJ-1",it) }
        coEvery { dao.cajaPorCodigo("CAJ-2") } returns caja.copy(id=10,codigo="CAJ-2")
        coEvery { dao.cajaPorId(10) } returns caja.copy(id=10,codigo="CAJ-2")
        coEvery { dao.detallesCaja(10) } returns listOf(detalle.copy(id=22,cajaId=10))
        coEvery { dao.marcarRecepcionTienda(10,1,"CON_DIFERENCIA") } returns 1
        respuesta(true) { vm.abrirCaja(trabajador,"CAJ-2",it) }
        coEvery { dao.existenciaTienda(1,3) } returns ExistenciaTienda(31,1,3,4)
        coEvery { dao.stockUbicacionTienda(1,3,12) } returns ExistenciaUbicacionTienda(32,1,3,12,4)
        coEvery { dao.sumarStockTienda(31,4) } returns 1
        coEvery { dao.sumarStockUbicacionTienda(32,4) } returns 1
        respuesta(true,"excedentes") { vm.confirmarRecepcion(trabajador,mapOf(22L to 6),listOf(DistribucionRecepcion(22,12,4)),"Excedente",it) }
        coVerify(exactly=1) { dao.guardarExistenciaTienda(match { it.cantidad==4 && it.productoId==3L }) }
        coVerify(exactly=1) { dao.sumarStockTienda(31,4) }
        coVerify(exactly=1) { dao.sumarStockUbicacionTienda(32,4) }
        coVerify(exactly=1) { dao.guardarIncidenciaCaja(match { it.esperado==4 && it.contado==6 }) }
        coVerify(exactly=1) { dao.actualizarDetalleCaja(match { it.cantidadContadaFisica==6 && it.cantidadRecibida==4 }) }
    }

    @Test fun ventaMermaYRetiroControlanPrecioYStock() = runTest {
        val vm=tiendaVM()
        coEvery { dao.trabajadorAutorizadoTienda(7,1) } returns 1
        coEvery { dao.sucursalesActuales() } returns emptyList()
        respuesta(true) { vm.seleccionarTienda(trabajador,tienda,it) }
        coEvery { dao.posicionTiendaPorId(11) } returns PosicionTienda(11,1,"P1","VENTAS","General")
        coEvery { campanias.campañaActiva("TIENDA",1) } returns 0
        coEvery { operaciones.inventarioAbierto(1) } returns 0
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { precios.precioActual(1,3) } returns null
        respuesta(false,"precio de venta") { vm.registrarSalidaTienda(trabajador,3,11,2,"VENTA","Boleta 001",it) }
        respuesta(false,"Tipo") { vm.registrarSalidaTienda(trabajador,3,11,2,"OTRO","Boleta 001",it) }
        coEvery { precios.precioActual(1,3) } returns PrecioVentaSucursal(1,3,12500,7)
        coEvery { dao.stockUbicacionTienda(1,3,11) } returns ExistenciaUbicacionTienda(9,1,3,11,8)
        coEvery { dao.restarStockUbicacionTienda(9,2) } returns 0
        respuesta(false,"insuficiente") { vm.registrarSalidaTienda(trabajador,3,11,2,"VENTA","Boleta 001",it) }
        coEvery { dao.restarStockUbicacionTienda(9,2) } returns 1
        coEvery { operaciones.descontarTotal(1,3,2) } returns 1
        respuesta(true) { vm.registrarSalidaTienda(trabajador,3,11,2,"VENTA","Boleta 001",it) }
        for(tipo in listOf("MERMA","RETIRO")) respuesta(true) { vm.registrarSalidaTienda(trabajador,3,11,2,tipo,"Motivo válido",it) }
        coVerify(exactly=1) { operaciones.registrarSalida(match { it.tipo=="VENTA" && it.precioUnitarioVentaClp==12500L && it.totalVentaClp==25000L }) }
        coVerify(exactly=2) { operaciones.registrarSalida(match { it.tipo!="VENTA" && it.totalVentaClp==null }) }
        coVerify(exactly=3) { operaciones.descontarTotal(1,3,2) }
    }

    @Test fun inventarioTiendaAsignaCuentaConfirmaYReabre() = runTest {
        val vm=tiendaVM()
        coEvery { dao.trabajadorAutorizadoTienda(7,1) } returns 1
        coEvery { dao.jefeAutorizadoTienda(7,1) } returns 1
        coEvery { dao.sucursalesActuales() } returns emptyList()
        respuesta(true) { vm.seleccionarTienda(trabajador,tienda,it) }
        coEvery { operaciones.buscarInventario(9) } returns InventarioTienda(9,1,"Noviembre 2026")
        coEvery { operaciones.asignarZonaTienda(9,11,7) } returns 1
        respuesta(false) { vm.asignarZonaTienda(trabajador,9,11,7,it) }
        respuesta(true,"asignada") { vm.asignarZonaTienda(jefeTienda,9,11,7,it) }
        coEvery { operaciones.zonasTiendaActuales(9) } returns listOf(ZonaConteoTienda(9,11,7))
        val linea=LineaInventarioTienda(21,9,3,11,8)
        coEvery { operaciones.lineasInventario(9) } returns listOf(linea)
        respuesta(false,"zonas") { vm.guardarConteosTienda(trabajador,9,mapOf(99L to 4),it) }
        respuesta(false,"inválidos") { vm.guardarConteosTienda(trabajador,9,mapOf(21L to -1),it) }
        coEvery { operaciones.anotarConteo(21,9,6,7,any()) } returns 1
        respuesta(true,"guardado") { vm.guardarConteosTienda(trabajador,9,mapOf(21L to 6),it) }
        coEvery { operaciones.lineasInventario(9) } returns listOf(linea.copy(cantidadContada=6))
        coEvery { operaciones.anotarConteo(21,9,7,7,any()) } returns 1
        respuesta(true) { vm.guardarConteosTienda(trabajador,9,mapOf(21L to 7),it) }
        coEvery { operaciones.confirmarZonaTienda(9,11,7,any()) } returns 0
        respuesta(false,"sin contar") { vm.confirmarZonaTienda(trabajador,9,11,it) }
        coEvery { operaciones.confirmarZonaTienda(9,11,7,any()) } returns 1
        respuesta(true,"revisada") { vm.confirmarZonaTienda(trabajador,9,11,it) }
        respuesta(false,"motivo") { vm.reabrirZonaTienda(jefeTienda,9,11,"no",it) }
        coEvery { operaciones.reabrirZonaTienda(9,11) } returns 1
        respuesta(true,"reabierta") { vm.reabrirZonaTienda(jefeTienda,9,11,"Verificar diferencia",it) }
        coVerify(exactly=1) { operaciones.registrarEventoConteo(match { it.tipo=="CONTEO" && it.cantidadNueva==6 }) }
        coVerify(exactly=1) { operaciones.registrarEventoConteo(match { it.tipo=="RECONTEO" && it.cantidadAnterior==6 && it.cantidadNueva==7 }) }
        coVerify(exactly=1) { operaciones.reiniciarConteosZonaTienda(9,11) }
    }

    @Test fun bodegasRenombrarReactivarYSeleccionarPrincipal() = runTest {
        val vm=adminVM()
        coEvery { dao.administradorAutorizado(7,1) } returns 1
        coEvery { dao.bodegaAdministradaPorId(2) } returns bodega
        coEvery { dao.nombreBodegaExiste(1,"Bodega nueva") } returns 1
        respuesta(false,"utilizado") { vm.renombrarBodega(admin,1,2,"Bodega nueva",it) }
        coEvery { dao.nombreBodegaExiste(1,"Bodega nueva") } returns 0
        coEvery { dao.renombrarBodegaAdmin(2,1,"Bodega nueva") } returns 1
        respuesta(true,"actualizado") { vm.renombrarBodega(admin,1,2," Bodega nueva ",it) }
        coEvery { dao.estadoBodegaAdmin(2,1,true) } returns 1
        respuesta(true,"activada") { vm.cambiarEstadoBodega(admin,1,2,true,it) }
        coEvery { dao.abasteceSucursal(2,1) } returns 1
        coEvery { dao.configuracionSucursalActual(1) } returns ConfiguracionSucursal(1,bodegaPrincipalId=4)
        coEvery { dao.cajasActivasBodega(4) } returns 1
        respuesta(false,"pendientes") { vm.elegirPrincipal(admin,1,2,it) }
        coEvery { dao.cajasActivasBodega(4) } returns 0
        coEvery { dao.guardarPrincipal(1,2) } returns 1
        respuesta(true,"actualizada") { vm.elegirPrincipal(admin,1,2,it) }
        coVerify(exactly=1) { dao.guardarPrincipal(1,2) }
    }

    @Test fun preciosVentaRechazanRolYRangoIncorrecto() = runTest {
        val vm=adminVM()
        respuesta(false,"Selecciona") { vm.configurarPrecioVenta(admin,3,12000,it) }
        coEvery { dao.administradorAutorizado(7,1) } returns 1
        respuesta(true) { vm.elegirSucursal(admin,tienda,it) }
        respuesta(false,"Administración") { vm.configurarPrecioVenta(trabajador,3,12000,it) }
        coEvery { dao.productoPorId(3) } returns producto
        respuesta(false,"válido") { vm.configurarPrecioVenta(admin,3,0,it) }
        coEvery { precios.precioActual(1,3) } returns PrecioVentaSucursal(1,3,10000,7)
        respuesta(true,"actualizado") { vm.configurarPrecioVenta(admin,3,12000,it) }
        coVerify(exactly=1) { precios.guardarPrecio(match { it.precioClp==12000L && it.productoId==3L && it.sucursalId==1L }) }
        coVerify(exactly=1) { dao.guardarEventoAdministrativo(match { it.accion=="PRECIO_VENTA" && it.detalle.contains("10000 -> 12000") }) }
    }

    @Test fun asignacionesDePersonalNoCruzanSucursales() = runTest {
        val vm=adminVM()
        coEvery { dao.administradorAutorizado(7,1) } returns 1
        coEvery { dao.operadorDeSucursal(8,1) } returns 1
        coEvery { dao.usuarioPorId(8) } returns usuario("OPERADOR_BODEGA").copy(id=8)
        coEvery { dao.bodegaAdministradaPorId(2) } returns bodega.copy(sucursalId=2)
        respuesta(false,"fuera") { vm.asignarOperadorBodega(admin,1,8,2,false,it) }
        coEvery { dao.bodegaAdministradaPorId(2) } returns bodega
        coEvery { dao.abasteceSucursal(2,1) } returns 1
        coEvery { dao.empleadoAsignadoBodega(8,2) } returns 0
        respuesta(true,"actualizado") { vm.asignarOperadorBodega(admin,1,8,2,false,it) }
        coEvery { dao.empleadoAsignadoBodega(8,2) } returns 1
        respuesta(false,"existente") { vm.asignarOperadorBodega(admin,1,8,2,false,it) }
        coVerify(exactly=1) { dao.guardarPermiso(UsuarioBodega(8,2)) }
        coEvery { dao.empleadoExclusivoSucursal(9,1) } returns 1
        coEvery { dao.usuarioPorId(9) } returns jefe.copy(id=9)
        coEvery { dao.abasteceSucursal(4,1) } returns 1
        coEvery { dao.bodegasActualesEmpleado(9) } returns listOf(bodega)
        coEvery { dao.inventariosAbiertosBodega(2) } returns 1
        respuesta(false,"inventarios") { vm.reasignarJefeBodega(admin,1,9,4,it) }
        coEvery { dao.inventariosAbiertosBodega(2) } returns 0
        coEvery { dao.retirarBodegaAdmin(9,2) } returns 1
        respuesta(true,"asignada") { vm.reasignarJefeBodega(admin,1,9,4,it) }
        coVerifyOrder { dao.retirarBodegaAdmin(9,2); dao.guardarPermiso(UsuarioBodega(9,4)) }
    }

    @Test fun cotizacionCompletaYDecisionRechazada() = runTest {
        val vm=externoVM()
        val sol=SolicitudExterna(id=9,sucursalId=1,bodegaId=2,solicitanteId=7,motivo="Compra",estado="PENDIENTE_ADMIN")
        coEvery { externo.adminAutorizadoExterno(7,1) } returns 1
        coEvery { externo.solicitudPorId(9) } returns sol
        coEvery { externo.bodegaDeSucursal(2,1) } returns bodega
        coEvery { externo.lineasActuales(9) } returns listOf(LineaSolicitudExterna(solicitudId=9,productoId=3,cantidad=4))
        respuesta(false,"todas las líneas") { vm.enviar(admin,1,9,"","Proveedor",emptyMap(),it) }
        respuesta(false,"Precio") { vm.enviar(admin,1,9,"","Proveedor",mapOf(3L to 0L),it) }
        coEvery { externo.guardarProveedorCotizado(9,1,"Proveedor") } returns 1
        coEvery { externo.guardarPrecioCotizado(9,3,1200) } returns 1
        coEvery { externo.enviarAGerencia(9,1,7,any(),"Revisar") } returns 1
        respuesta(true,"enviada") { vm.enviar(admin,1,9,"Revisar","Proveedor",mapOf(3L to 1200L),it) }
        coEvery { externo.gerenteAutorizado(7) } returns 1
        coEvery { externo.solicitudPorId(9) } returns sol.copy(estado="EN_GERENCIA")
        respuesta(false,"motivo") { vm.decidir(gerente,9,false,"no",it) }
        coEvery { externo.decidir(9,7,"RECHAZADA",any(),"Sin presupuesto") } returns 1
        respuesta(true,"RECHAZADA") { vm.decidir(gerente,9,false,"Sin presupuesto",it) }
        coVerify(exactly=1) { externo.guardarPrecioCotizado(9,3,1200) }
        coVerify(exactly=1) { externo.nuevoEvento(match { it.accion=="RECHAZADA" }) }
    }

    @Test fun inventarioBodegaAbreAsignaYCancelaSinModificarStock() = runTest {
        val vm=jefeVM()
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        coEvery { dao.posicionesActuales(2) } returns listOf(Posicion(11,2,"P1"),Posicion(12,2,"P2"))
        coEvery { dao.existenciasActuales(2) } returns listOf(Existencia(20,3,11,8))
        coEvery { campanias.buscar("BODEGA",2,"2026-11") } returns null
        coEvery { dao.bodegaAdministradaPorId(2) } returns bodega
        coEvery { dao.operadorActivoDeBodega(8,2) } returns 1
        respuesta(false,"mes y año") { vm.abrirInventario(jefe,2,"Mal",mapOf(11L to 8L),it) }
        respuesta(false,"estantería") { vm.abrirInventario(jefe,2,"Noviembre 2026",mapOf(99L to 8L),it) }
        coEvery { campanias.crearCampania(any()) } returns 17L
        coEvery { dao.siguienteIdInventarioBodega() } returns 19L
        coEvery { dao.siguienteIdPeriodo() } returns 21L
        coEvery { campanias.reservarZona(17,11,19) } returns 1
        coEvery { campanias.reservarZona(17,12,19) } returns 1
        respuesta(true,"abierto") { vm.abrirInventario(jefe,2,"Noviembre 2026",mapOf(11L to 8L,12L to 0L),it) }
        coVerify(exactly=1) { dao.guardarReferenciaInventario(ReferenciaInventario(19,3,11,8)) }
        val inv=InventarioBodega(19,2,"Noviembre 2026",campaniaId=17)
        coEvery { dao.inventarioBodegaPorId(19) } returns inv
        coEvery { dao.tareaDeOperador(19,8) } returns 21L
        coEvery { dao.asignarZonaPendiente(19,12,8,21) } returns 1
        respuesta(true,"asignada") { vm.asignarZonaInventario(jefe,2,19,12,8,it) }
        respuesta(false,"motivo") { vm.cancelarInventarioGeneral(jefe,2,19,"no",it) }
        coEvery { dao.borrarInventarioGeneral(19) } returns 1
        respuesta(true,"cancelado") { vm.cancelarInventarioGeneral(jefe,2,19,"Error de asignación",it) }
        coVerify(exactly=1) { campanias.liberarZonas(17,19) }
        coVerify(exactly=1) { dao.borrarInventarioGeneral(19) }
    }

    @Test fun devolverPreparacionResolverIncidenciaYCerrarPeriodo() = runTest {
        val vm=jefeVM()
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        val caja=Caja(9,"CAJ-1","SALIDA","Bodega",2,2,"Jefe",8,"PENDIENTE_REVISION",preparadoPor=8,sucursalDestinoId=1)
        coEvery { dao.cajaPorId(9) } returns caja
        respuesta(false,"motivo") { vm.devolverPreparacion(jefe,2,9,"no",it) }
        respuesta(true,"devuelta") { vm.devolverPreparacion(jefe,2,9,"Revisar cantidad",it) }
        coVerify(exactly=1) { dao.actualizarCaja(match { it.estado=="ORDEN_ASIGNADA" && it.preparadoPor==null }) }
        coEvery { dao.incidenciaPorId(11) } returns IncidenciaCaja(11,9,3,4,2)
        coEvery { dao.resolverIncidencia(11) } returns 1
        respuesta(true,"sin cambios") { vm.resolverIncidencia(jefe,2,11,"Revisado con operador",it) }
        coEvery { dao.resolverIncidencia(11) } returns 0
        respuesta(false,"ya se resolvió") { vm.resolverIncidencia(jefe,2,11,"Revisado con operador",it) }
        coEvery { dao.periodoPorId(13) } returns PeriodoInventario(13,2,8,"Noviembre",estado="ENTREGADO")
        coEvery { dao.cerrarPeriodo(13) } returns 1
        respuesta(true,"sin cambios") { vm.cerrarInventario(jefe,2,13,it) }
        coVerify(exactly=1) { dao.cerrarPeriodo(13) }
    }

    @Test fun informesMensualesExportanSoloFinalizadosYRevisanPorSucursal() = runTest {
        val vm=informeVM()
        val finalizada=CampaniaMensual(id=17,tipo="TIENDA",ubicacionId=1,sucursalId=1,mes="2026-11",estado="FINALIZADA")
        val detalle=DetalleCampania(campaniaId=17,inventarioId=9,posicionId=11,codigo="ROP-003",producto="Polera",ruta="P1",cantidadSistema=8,cantidadContada=6,ajusteAplicado=false,fechaCierre=100)
        coEvery { informes.gerenteValido(7) } returns 0
        assertTrue(runCatching { vm.datosCampaniasParaExportar(gerente) }.isFailure)
        coEvery { informes.gerenteValido(7) } returns 1
        coEvery { campanias.todasCampanias() } returns listOf(finalizada,finalizada.copy(id=18,estado="ABIERTA"))
        coEvery { campanias.todosDetalles() } returns listOf(detalle,detalle.copy(campaniaId=18))
        val (listado,resumen)=vm.datosCampaniasParaExportar(gerente)
        assertEquals(listOf(finalizada),listado); assertEquals(setOf(17L),resumen.keys)
        assertEquals(-2,resumen.getValue(17).single().diferencia)
        coEvery { campanias.revisar(17,7,any()) } returns 1
        respuesta(true,"revisado") { vm.revisarCampania(gerente,17,it) }
        coEvery { externo.adminAutorizadoExterno(7,1) } returns 1
        coEvery { campanias.buscarId(17) } returns finalizada
        respuesta(true,"revisado") { vm.revisarAdmin(admin,1,"MENSUAL",17,it) }
        respuesta(false,"desconocido") { vm.revisarAdmin(admin,1,"OTRO",17,it) }
        coEvery { informes.sucursalInventarioTienda(9) } returns 1L
        coEvery { informes.revisarTienda(9,7,any()) } returns 1
        respuesta(true,"revisado") { vm.revisarAdmin(admin,1,"TIENDA",9,it) }
        respuesta(true,"revisado") { vm.revisarTienda(gerente,9,it) }
        coVerify(exactly=2) { campanias.revisar(17,7,any()) }
    }

    @Test fun operadorPreparaDespachoSinDescontarHastaRevision() = runTest {
        val servidor=mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm=operadorVM(servidor)
        val operador=usuario("OPERADOR_BODEGA")
        runCurrent()
        coEvery { dao.usuarioPorCorreo(operador.correo) } returns operador
        every { dao.bodegasAutorizadas(7) } returns flowOf(listOf(bodega))
        coEvery { servidor.iniciar(operador.correo,"claveDemo") } returns com.example.boxview.remoto.UsuarioServidorResponse(70,operador.correo,"OPERADOR_BODEGA",1)
        respuesta(true) { vm.ingresar(operador.correo,"claveDemo",it) }
        try {
            coEvery { dao.accesoBodega(7,2) } returns 1
            respuesta(true) { vm.elegirBodega(bodega,it) }
            val caja=Caja(9,"CAJ-1","SALIDA","Bodega",2,0,"Jefe",7,"ORDEN_ASIGNADA",sucursalDestinoId=1)
            coEvery { dao.cajaPorCodigo("CAJ-1") } returns caja
            coEvery { dao.cajaPorId(9) } returns caja
            coEvery { dao.autorizado(7,2) } returns 1
            coEvery { dao.existeSucursal(1) } returns 1
            coEvery { dao.abasteceSucursal(2,1) } returns 1
            coEvery { dao.detallesCaja(9) } returns listOf(DetalleCaja(id=21,cajaId=9,productoId=3,cantidadEsperada=4))
            coEvery { dao.posicionPorId(11) } returns Posicion(11,2,"P1")
            coEvery { dao.existencia(3,11) } returns Existencia(31,3,11,8)
            respuesta(true) { vm.abrirCaja("CAJ-1","SALIDA",it) }
            val fila=OperadorViewModel.RegistroPreparacion(21,11,2)
            respuesta(false,"Completa") { vm.confirmarSalida(listOf(fila),it) }
            respuesta(true,"Avance") { vm.guardarAvanceSalida(listOf(fila),it) }
            coEvery { dao.stockReservadoCajas(3,11,9) } returns 6
            respuesta(false,"insuficiente") { vm.confirmarSalida(listOf(fila.copy(cantidad=4)),it) }
            coEvery { dao.stockReservadoCajas(3,11,9) } returns 2
            respuesta(true,"revisión") { vm.confirmarSalida(listOf(fila.copy(cantidad=4)),it) }
            coVerify(exactly=1) { dao.actualizarCaja(match { it.estado=="PENDIENTE_REVISION" && it.preparadoPor==7L }) }
            coVerify(exactly=0) { dao.restarSiAlcanza(any(),any()) }
            coVerify(exactly=2) { dao.guardarPreparacionCaja(match { it.cajaId==9L && it.posicionId==11L }) }
        } finally { vm.cerrarSesion(); runCurrent() }
    }

    @Test fun operadorTrasladaSinConsumirUnidadesReservadas() = runTest {
        val servidor=mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm=operadorVM(servidor)
        val operador=usuario("OPERADOR_BODEGA")
        runCurrent()
        respuesta(false,"sesión") { vm.trasladar(3,11,12,4,it) }
        coEvery { dao.usuarioPorCorreo(operador.correo) } returns operador
        every { dao.bodegasAutorizadas(7) } returns flowOf(listOf(bodega))
        coEvery { servidor.iniciar(operador.correo,"claveDemo") } returns com.example.boxview.remoto.UsuarioServidorResponse(70,operador.correo,"OPERADOR_BODEGA",1)
        respuesta(true) { vm.ingresar(operador.correo,"claveDemo",it) }
        try {
            coEvery { dao.accesoBodega(7,2) } returns 1
            respuesta(true) { vm.elegirBodega(bodega,it) }
            coEvery { dao.autorizado(7,2) } returns 1
            coEvery { dao.posicionPorId(11) } returns Posicion(11,2,"P1")
            coEvery { dao.posicionPorId(12) } returns Posicion(12,2,"P2")
            coEvery { dao.productoPorId(3) } returns producto
            coEvery { dao.existencia(3,11) } returns Existencia(31,3,11,8)
            coEvery { dao.stockReservadoCajas(3,11,0) } returns 6
            respuesta(false,"reservadas") { vm.trasladar(3,11,12,4,it) }
            coEvery { dao.stockReservadoCajas(3,11,0) } returns 2
            coEvery { dao.restarSiAlcanza(31,4) } returns 1
            coEvery { dao.existencia(3,12) } returns null
            respuesta(true,"Guardado") { vm.trasladar(3,11,12,4,it) }
            coEvery { dao.existencia(3,12) } returns Existencia(32,3,12,4)
            respuesta(true) { vm.trasladar(3,11,12,4,it) }
            coVerify(exactly=1) { dao.guardarExistencia(match { it.productoId==3L && it.posicionId==12L && it.cantidad==4 }) }
            coVerify(exactly=1) { dao.sumar(32,4) }
            coVerify(exactly=2) { dao.guardarMovimiento(match { it.cantidad==4 && it.posicionDestino==12L }) }
        } finally { vm.cerrarSesion(); runCurrent() }
    }

    @Test fun jefeTiendaCancelaLoteYProtegeAsignacionesActivas() = runTest {
        val vm=jefeTiendaVM()
        coEvery { dao.jefeAutorizadoTienda(7,1) } returns 1
        val pedido=SolicitudReposicion(id=9,sucursalId=1,bodegaId=2,productoId=3,cantidad=4,solicitadoPor=7,loteId="lote-1")
        coEvery { dao.solicitudPorId(9) } returns pedido.copy(estado="CANCELADA")
        respuesta(false,"cancelada") { vm.cancelarReposicion(jefeTienda,1,9,it) }
        coEvery { dao.solicitudPorId(9) } returns pedido
        coEvery { dao.cancelarGrupo(1,"lote-1") } returns 2
        respuesta(true,"cancelado") { vm.cancelarReposicion(jefeTienda,1,9,it) }
        coEvery { dao.solicitudPorId(10) } returns pedido.copy(id=10,loteId=null)
        coEvery { dao.cancelarSolicitud(10,1) } returns 1
        respuesta(true) { vm.cancelarReposicion(jefeTienda,1,10,it) }
        coEvery { dao.usuarioPorId(8) } returns trabajador.copy(id=8)
        coEvery { dao.numeroTiendasUsuario(8) } returns 0
        respuesta(true,"asignado") { vm.asignarTrabajador(jefeTienda,1,8,it) }
        coEvery { dao.numeroTiendasUsuario(8) } returns 1
        respuesta(false,"asignada") { vm.asignarTrabajador(jefeTienda,1,8,it) }
        coEvery { dao.tieneAsignacionTienda(8,1) } returns 1
        coEvery { operaciones.zonasTiendaAsignadasAbiertas(1,8) } returns 1
        respuesta(false,"zonas") { vm.quitarTrabajador(jefeTienda,1,8,it) }
        coEvery { operaciones.zonasTiendaAsignadasAbiertas(1,8) } returns 0
        coEvery { operaciones.inventarioAbierto(1) } returns 0
        coEvery { dao.guardarResponsableTrabajadorTienda(8,1) } returns 1
        coEvery { dao.retirarAsignacionTienda(8,1) } returns 1
        respuesta(true,"retirado") { vm.quitarTrabajador(jefeTienda,1,8,it) }
        coVerify(exactly=1) { dao.cancelarGrupo(1,"lote-1") }
        coVerify(exactly=1) { dao.asignarUsuarioTienda(UsuarioSucursal(8,1)) }
        coVerify(exactly=1) { dao.retirarAsignacionTienda(8,1) }
    }

    @Test fun ingresoProductoNuevoRequiereQrYConfirmaStockYCatalogo() = runTest {
        val servidor=mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm=operadorVM(servidor)
        val operador=usuario("OPERADOR_BODEGA")
        runCurrent()
        coEvery { dao.usuarioPorCorreo(operador.correo) } returns operador
        every { dao.bodegasAutorizadas(7) } returns flowOf(listOf(bodega))
        coEvery { servidor.iniciar(operador.correo,"claveDemo") } returns com.example.boxview.remoto.UsuarioServidorResponse(70,operador.correo,"OPERADOR_BODEGA",1)
        respuesta(true) { vm.ingresar(operador.correo,"claveDemo",it) }
        try {
            coEvery { dao.accesoBodega(7,2) } returns 1
            respuesta(true) { vm.elegirBodega(bodega,it) }
            val caja=Caja(9,"CAJ-1","INGRESO","Proveedor",0,2,"Admin",7,"EN_REVISION")
            coEvery { dao.cajaPorCodigo("CAJ-1") } returns caja
            coEvery { dao.cajaPorId(9) } returns caja
            coEvery { dao.autorizado(7,2) } returns 1
            coEvery { dao.detallesCaja(9) } returns listOf(DetalleCaja(id=21,cajaId=9,productoId=3,cantidadEsperada=4))
            coEvery { dao.posicionPorId(11) } returns Posicion(11,2,"P1")
            coEvery { dao.bodegaAdministradaPorId(2) } returns bodega
            coEvery { dao.productoPorId(3) } returns producto.copy(pendienteCatalogo=true,qrVinculado=null)
            respuesta(true) { vm.abrirCaja("CAJ-1","INGRESO",it) }
            val posiciones=mapOf(21L to 11L)
            respuesta(false,"todas las líneas") { vm.confirmarCaja(emptyMap(),posiciones,it) }
            respuesta(false,"vincular el QR") { vm.confirmarCaja(mapOf(21L to 4),posiciones,it) }
            coEvery { dao.productoPorId(3) } returns producto.copy(pendienteCatalogo=true,qrVinculado="QR-003")
            respuesta(false,"ninguna unidad") { vm.confirmarCaja(mapOf(21L to 0),posiciones,it) }
            respuesta(true,"Avance") { vm.guardarAvanceCaja(mapOf(21L to 2),posiciones,it) }
            coVerify(exactly=0) { dao.activarProductoRecibido(any()) }
            coVerify(exactly=0) { dao.guardarExistencia(any()) }
            coEvery { dao.existencia(3,11) } returns null
            coEvery { dao.activarProductoRecibido(3) } returns 1
            val sol=SolicitudExterna(id=15,sucursalId=1,bodegaId=2,solicitanteId=7,motivo="Compra")
            coEvery { externo.solicitudPorCaja(9) } returns sol
            coEvery { externo.completarEntrega(9,"CON_DIFERENCIA") } returns 1
            respuesta(true,"Recepción registrada") { vm.confirmarCaja(mapOf(21L to 6),posiciones,it) }
            coVerify(exactly=1) { dao.guardarExistencia(match { it.cantidad==4 && it.posicionId==11L }) }
            coVerify(exactly=1) { dao.activarProductoRecibido(3) }
            coVerify(exactly=1) { dao.guardarIncidenciaCaja(match { it.contado==6 && it.esperado==4 }) }
            coVerify(exactly=1) { externo.completarEntrega(9,"CON_DIFERENCIA") }
        } finally { vm.cerrarSesion(); runCurrent() }
    }

    @Test fun conteoOperadorDistingueEstanteVacioDeConteoPendiente() = runTest {
        val servidor=mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm=operadorVM(servidor)
        val operador=usuario("OPERADOR_BODEGA")
        runCurrent()
        coEvery { dao.usuarioPorCorreo(operador.correo) } returns operador
        every { dao.bodegasAutorizadas(7) } returns flowOf(listOf(bodega))
        coEvery { servidor.iniciar(operador.correo,"claveDemo") } returns com.example.boxview.remoto.UsuarioServidorResponse(70,operador.correo,"OPERADOR_BODEGA",1)
        respuesta(true) { vm.ingresar(operador.correo,"claveDemo",it) }
        try {
            coEvery { dao.accesoBodega(7,2) } returns 1
            respuesta(true) { vm.elegirBodega(bodega,it) }
            coEvery { dao.autorizado(7,2) } returns 1
            coEvery { dao.periodoPorId(13) } returns PeriodoInventario(13,2,7,"Noviembre 2026",inventarioBodegaId=19)
            coEvery { dao.inventarioBodegaPorId(19) } returns InventarioBodega(19,2,"Noviembre 2026")
            coEvery { dao.zonasPeriodoActuales(13) } returns listOf(11L)
            coEvery { dao.referenciasInventario(19) } returns listOf(ReferenciaInventario(19,3,11,8))
            coEvery { dao.productoPorId(3) } returns producto
            coEvery { dao.posicionPorId(11) } returns Posicion(11,2,"P1")
            val linea=OperadorViewModel.RegistroInventario(3,11,6)
            respuesta(false,"Faltan productos") { vm.guardarInventarioMensual(13,emptyList(),true,it) }
            respuesta(false,"sin asignación") { vm.guardarBorradorInventario(13,listOf(linea.copy(posicionId=12)),it) }
            respuesta(true,"vacío confirmado") { vm.confirmarEstanteVacioInventario(13,11,it) }
            coEvery { dao.estantesVaciosActuales("BODEGA",13) } returns listOf(VerificacionEstanteVacio("BODEGA",13,11,7))
            respuesta(false,"cantidades positivas") { vm.guardarBorradorInventario(13,listOf(linea),it) }
            coEvery { dao.quitarEstanteVacio("BODEGA",13,11) } returns 1
            respuesta(true,"volver") { vm.reabrirEstanteVacioInventario(13,11,it) }
            coEvery { dao.estantesVaciosActuales("BODEGA",13) } returns emptyList()
            respuesta(true,"Borrador") { vm.guardarBorradorInventario(13,listOf(linea),it) }
            respuesta(false,"físicamente") { vm.guardarInventarioMensual(13,listOf(linea),false,it) }
            coEvery { dao.guardarVerificacionFisica(13,7,2,any()) } returns 1
            coEvery { dao.entregarPeriodo(13,7,2) } returns 1
            coEvery { dao.existencia(3,11) } returns Existencia(31,3,11,8)
            coEvery { dao.tareasSinEntregar(19) } returns 0
            respuesta(true,"entregado") { vm.guardarInventarioMensual(13,listOf(linea),true,it) }
            coVerify(exactly=1) { dao.guardarFilaBorrador(match { it.cantidad==0 && it.productoId==3L }) }
            coVerify(exactly=1) { dao.guardarLineaInventario(match { it.cantidadContada==6 && it.stockAlEntregar==8 }) }
            coVerify(exactly=1) { dao.marcarInventarioParaRevision(19) }
        } finally { vm.cerrarSesion(); runCurrent() }
    }

    @Test fun conciliarInventarioBodegaRespetaReservasYGeneraInforme() = runTest {
        val vm=jefeVM()
        val inv=InventarioBodega(19,2,"Noviembre 2026","PENDIENTE_REVISION")
        val tarea=PeriodoInventario(13,2,7,"Noviembre 2026",estado="ENTREGADO",inventarioBodegaId=19)
        val linea=LineaInventario(periodoId=13,productoId=3,posicionId=11,cantidadContada=6,stockAlEntregar=8)
        val saldo=Existencia(31,3,11,8)
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        coEvery { dao.inventarioBodegaPorId(19) } returns inv
        coEvery { dao.tareasInventarioActuales(19) } returns listOf(tarea)
        coEvery { dao.lineasInventarioActuales(13) } returns listOf(linea)
        coEvery { dao.referenciasInventario(19) } returns listOf(ReferenciaInventario(19,3,11,8))
        coEvery { dao.zonasInventarioActuales(19) } returns listOf(ZonaInventario(19,11,7,13))
        coEvery { dao.ajustesInventarioActuales(13) } returns emptyList()
        coEvery { dao.existenciasActuales(2) } returns listOf(saldo)
        coEvery { dao.existencia(3,11) } returns saldo
        coEvery { dao.posicionPorId(11) } returns Posicion(11,2,"P1")
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.bodegaAdministradaPorId(2) } returns bodega
        coEvery { dao.sucursalesActuales() } returns listOf(tienda)
        coEvery { dao.stockReservadoCajas(3,11,0) } returns 7
        respuesta(false,"preparadas") { vm.aprobarInventarioGeneral(jefe,2,19,it) }
        coVerify(exactly=0) { dao.ajustarExistenciaSiCoincide(any(),any(),any()) }
        coEvery { dao.stockReservadoCajas(3,11,0) } returns 2
        coEvery { dao.ajustarExistenciaSiCoincide(31,8,6) } returns 1
        coEvery { dao.finalizarInventarioBodega(19,"CONCILIADO",7) } returns 1
        coEvery { informes.guardarInforme(any()) } returns 52L
        respuesta(true,"conciliado") { vm.aprobarInventarioGeneral(jefe,2,19,it) }
        coVerify(exactly=1) { dao.ajustarExistenciaSiCoincide(31,8,6) }
        coVerify(exactly=1) { dao.guardarAjusteInventario(match { it.stockAnterior==8 && it.stockNuevo==6 }) }
        coVerify(exactly=1) { informes.guardarInforme(match { it.estadoCierre=="CONCILIADO" && it.unidadesSistema==8 && it.unidadesContadas==6 && it.lineasConDiferencia==1 }) }
        coVerify(exactly=1) { informes.guardarDetalleInforme(match { it.informeId==52L && it.productoId==3L && it.cantidadContada==6 }) }
        coEvery { dao.finalizarInventarioBodega(19,"CERRADO",7) } returns 1
        respuesta(false,"Indica") { vm.cerrarInventarioGeneral(jefe,2,19,"no",it) }
        respuesta(true,"cerrado") { vm.cerrarInventarioGeneral(jefe,2,19,"Revisado sin ajuste",it) }
        coVerify(exactly=1) { dao.ajustarExistenciaSiCoincide(31,8,6) }
    }

    @Test fun aprobarPeriodoHistoricoRechazaSaldoCambiadoYAplicaDiferencia() = runTest {
        val vm=jefeVM()
        val periodo=PeriodoInventario(13,2,7,"Noviembre 2026",estado="ENTREGADO")
        val linea=LineaInventario(periodoId=13,productoId=3,posicionId=11,cantidadContada=9,stockAlEntregar=8)
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        coEvery { dao.periodoPorId(13) } returns periodo
        coEvery { dao.lineasInventarioActuales(13) } returns listOf(linea)
        coEvery { dao.posicionPorId(11) } returns Posicion(11,2,"P1")
        coEvery { dao.existenciasActuales(2) } returns listOf(Existencia(31,3,11,8))
        coEvery { dao.existencia(3,11) } returns Existencia(31,3,11,7)
        respuesta(false,"Cambió el stock") { vm.aprobarInventario(jefe,2,13,it) }
        coEvery { dao.existencia(3,11) } returns Existencia(31,3,11,8)
        coEvery { dao.ajustarExistenciaSiCoincide(31,8,9) } returns 1
        coEvery { dao.conciliarPeriodo(13) } returns 1
        respuesta(true,"1 diferencias") { vm.aprobarInventario(jefe,2,13,it) }
        coVerify(exactly=1) { dao.guardarMovimiento(match { it.tipo=="AJUSTE_INVENTARIO_ENTRADA" && it.cantidad==1 }) }
    }

    @Test fun inventarioTiendaConciliaHallazgoYMermaSinPerderHistorial() = runTest {
        val vm=tiendaVM()
        coEvery { dao.trabajadorAutorizadoTienda(7,1) } returns 1
        coEvery { dao.jefeAutorizadoTienda(7,1) } returns 1
        coEvery { dao.sucursalesActuales() } returns emptyList()
        respuesta(true) { vm.seleccionarTienda(trabajador,tienda,it) }
        val pos=PosicionTienda(11,1,"P1","VENTAS","Vestuario")
        coEvery { operaciones.buscarInventario(9) } returns InventarioTienda(9,1,"Noviembre 2026")
        coEvery { operaciones.zonasTiendaActuales(9) } returns listOf(ZonaConteoTienda(9,11,7))
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.productoPorId(4) } returns producto.copy(id=4,codigo="ROP-004")
        coEvery { dao.posicionTiendaPorId(11) } returns pos
        coEvery { dao.posicionesTiendaActuales(1) } returns listOf(pos)
        coEvery { dao.stockUbicacionTienda(1,4,11) } returns null
        coEvery { operaciones.agregarLineaInventario(any()) } returns 22L
        respuesta(false,"Cantidad") { vm.registrarHallazgoTienda(trabajador,9,4,11,0,it) }
        respuesta(true,"Hallazgo") { vm.registrarHallazgoTienda(trabajador,9,4,11,2,it) }
        coVerify(exactly=1) { operaciones.registrarEventoConteo(match { it.tipo=="HALLAZGO" && it.cantidadNueva==2 }) }
        val lineas=listOf(LineaInventarioTienda(21,9,3,11,8,cantidadContada=6),LineaInventarioTienda(22,9,4,11,0,cantidadContada=2))
        coEvery { operaciones.lineasInventario(9) } returns lineas
        coEvery { dao.stockUbicacionTienda(1,3,11) } returns ExistenciaUbicacionTienda(31,1,3,11,8)
        coEvery { dao.existenciaTienda(1,3) } returns ExistenciaTienda(41,1,3,8)
        coEvery { dao.existenciaTienda(1,4) } returns null
        coEvery { operaciones.establecerUbicacion(31,6) } returns 1
        coEvery { operaciones.ajustarTotal(1,3,-2) } returns 1
        coEvery { operaciones.guardarInstantanea(any(),9,any(),any(),any()) } returns 1
        coEvery { operaciones.cerrarInventario(9,1,7,any(),any()) } returns 1
        respuesta(false,"justificación") { vm.cerrarInventarioTienda(jefeTienda,9,"no",it) }
        respuesta(true,"cerrado") { vm.cerrarInventarioTienda(jefeTienda,9,"Ajuste físico verificado",it) }
        coVerify(exactly=1) { operaciones.ajustarTotal(1,3,-2) }
        coVerify(exactly=1) { dao.guardarExistenciaTienda(match { it.productoId==4L && it.cantidad==2 }) }
        coVerify(exactly=1) { dao.guardarStockUbicacionTienda(match { it.productoId==4L && it.cantidad==2 }) }
        coVerify(exactly=2) { operaciones.guardarInstantanea(any(),9,any(),any(),any()) }
    }

    @Test fun pedidoInternoGeneraOrdenSinDescontarStock() = runTest {
        val vm=jefeVM()
        val solicitud=SolicitudReposicion(id=9,sucursalId=1,bodegaId=2,productoId=3,cantidad=4,solicitadoPor=8)
        coEvery { dao.autorizadoJefe(7,2) } returns 1
        coEvery { dao.solicitudPorId(9) } returns solicitud
        coEvery { dao.solicitudesPendientesGrupo(9,solicitud.loteId) } returns listOf(solicitud)
        coEvery { dao.abasteceSucursal(2,1) } returns 1
        coEvery { dao.autorizado(8,2) } returns 1
        coEvery { dao.productoPorId(3) } returns producto
        coEvery { dao.posicionesActuales(2) } returns listOf(Posicion(11,2,"P1"))
        coEvery { dao.existenciasActuales(2) } returns listOf(Existencia(31,3,11,6))
        coEvery { dao.unidadesPendientes(3,2) } returns 3
        respuesta(false,"Stock insuficiente") { vm.atenderSolicitud(jefe,bodega,9,8,it) }
        coEvery { dao.unidadesPendientes(3,2) } returns 0
        coEvery { dao.siguienteIdCaja() } returns 51L
        coEvery { dao.atenderSolicitud(9,2,51) } returns 1
        respuesta(true,"generada") { vm.atenderSolicitud(jefe,bodega,9,8,it) }
        coVerify(exactly=1) { dao.guardarCaja(match { it.id==51L && it.sucursalDestinoId==1L && it.estado=="ORDEN_ASIGNADA" }) }
        coVerify(exactly=1) { dao.guardarDetalleCaja(match { it.cajaId==51L && it.cantidadEsperada==4 }) }
        coVerify(exactly=0) { dao.restarSiAlcanza(any(),any()) }
    }

    @Test fun productoNuevoReservaCodigoYPermaneceFueraDelCatalogo() = runTest {
        val vm=externoVM()
        coEvery { externo.adminAutorizadoExterno(7,1) } returns 1
        coEvery { externo.bodegaDeSucursal(2,1) } returns bodega
        coEvery { productos.siguienteIdProducto() } returns 13L
        coEvery { productos.productoPorCodigo(any()) } returns null
        coEvery { productos.productoPorQr(any()) } returns null
        coEvery { productos.productoPorId(13) } returns Producto(13,"ROP-013","Polera nueva","Vestuario",4,pendienteCatalogo=true,sucursalRegistroId=1)
        coEvery { externo.nuevaSolicitud(any()) } returns 9L
        coEvery { externo.guardarProveedorCotizado(9,1,"Proveedor") } returns 1
        coEvery { externo.guardarPrecioCotizado(9,13,1000) } returns 1
        coEvery { externo.enviarAGerencia(9,1,7,any(),"") } returns 1
        val nuevo=AbastecimientoExternoViewModel.NuevoProductoSolicitado("Polera nueva","Vestuario",4)
        respuesta(true,"fuera del catálogo") { vm.solicitarDesdeAdmin(admin,1,2,null,nuevo,5,"Compra nueva","Proveedor",1000,it) }
        coVerify(exactly=1) { productos.guardarProducto(match { it.id==13L && it.pendienteCatalogo && it.qrVinculado==null && it.sucursalRegistroId==1L }) }
        coVerify(exactly=1) { externo.nuevaLinea(match { it.productoId==13L && it.cantidad==5 }) }
        coEvery { externo.solicitudPorId(9) } returns SolicitudExterna(id=9,sucursalId=1,bodegaId=2,solicitanteId=7,motivo="Compra")
        coEvery { externo.lineasActuales(9) } returns listOf(LineaSolicitudExterna(solicitudId=9,productoId=13,cantidad=5))
        coEvery { productos.actualizarDetallesProducto(13,"Polera azul","Vestuario",6) } returns 1
        respuesta(true,"corregido") { vm.editarProductoPendienteAdmin(admin,1,9,13,"Polera azul","Vestuario",6,it) }
        coVerify(exactly=1) { productos.actualizarDetallesProducto(13,"Polera azul","Vestuario",6) }
    }
    @Test fun ubicacionesDeTiendaRespetanJerarquiaYCampaniaActiva() = runTest {
        val vm=jefeTiendaVM()
        coEvery { dao.jefeAutorizadoTienda(7,1) } returns 1
        val padre=PosicionTienda(11,1,"V1","VENTAS","General",tipo="SECCION")
        val hijo=PosicionTienda(12,1,"E1","VENTAS","General",padreId=11)
        coEvery { dao.posicionesTiendaActuales(1) } returns listOf(padre,hijo)
        coEvery { dao.posicionTiendaPorId(11) } returns padre
        coEvery { dao.posicionTiendaPorId(12) } returns hijo
        coEvery { dao.siguienteIdPosicionTienda() } returns 13L
        coEvery { dao.guardarPosicionTienda(any()) } returns 13L
        respuesta(false,"inferiores") { vm.cambiarUbicacion(jefeTienda,1,11,false,it) }
        respuesta(false,"otra zona") { vm.crearUbicacionJerarquica(jefeTienda,1,"Nuevo estante","ESTANTERIA",11,"ALMACEN","General",it) }
        respuesta(true,"creada") { vm.crearUbicacionJerarquica(jefeTienda,1,"Nuevo estante","ESTANTERIA",11,"VENTAS","General",it) }
        coVerify(exactly=1) { dao.guardarPosicionTienda(match { it.padreId==11L && it.zona=="VENTAS" && it.categoria=="General" }) }
        coEvery { dao.renombrarPosicionTienda(12,1,"Estante actualizado") } returns 1
        respuesta(true,"actualizado") { vm.renombrarUbicacionTienda(jefeTienda,1,12,"Estante actualizado",it) }
        coEvery { dao.cambiarEstadoPosicionTienda(12,1,false) } returns 1
        respuesta(true,"desactivada") { vm.cambiarUbicacion(jefeTienda,1,12,false,it) }
        coEvery { campanias.campañaActiva("TIENDA",1) } returns 1
        respuesta(false,"campaña") { vm.crearUbicacion(jefeTienda,1,"A2","VENTAS","General",it) }
        coEvery { campanias.campañaActiva("TIENDA",1) } returns 0
        respuesta(true,"registrada") { vm.crearUbicacion(jefeTienda,1,"A2","VENTAS","General",it) }
        coVerify(exactly=1) { dao.guardarPosicionTienda(match { it.codigo=="A2" }) }
    }

    @Test fun gerenciaExportaSoloConPermisoYConservaDatosFinancieros() = runTest {
        val vm=externoVM()
        val solicitud=SolicitudExterna(id=9,sucursalId=1,bodegaId=2,solicitanteId=7,motivo="Compra")
        val linea=LineaSolicitudExterna(solicitudId=9,productoId=3,cantidad=4,precioUnitarioCotizado=5000)
        val venta=SalidaTienda(sucursalId=1,usuarioId=7,productoId=3,posicionId=11,cantidad=2,tipo="VENTA",motivo="Venta",precioUnitarioVentaClp=8000,totalVentaClp=16000)
        assertTrue(runCatching { vm.ventasParaExportar(admin) }.isFailure)
        coVerify(exactly=0) { precios.ventasValorizadasGerencia(any()) }
        coEvery { externo.gerenteAutorizado(7) } returns 1
        coEvery { precios.ventasValorizadasGerencia(7) } returns listOf(venta)
        coEvery { externo.solicitudesFinancieras() } returns listOf(solicitud)
        coEvery { externo.lineasFinancieras() } returns listOf(linea)
        assertEquals(listOf(venta),vm.ventasParaExportar(gerente))
        assertEquals(listOf(solicitud) to listOf(linea),vm.datosFinancierosExportacion(gerente))
        coEvery { externo.todosEventosExterno() } returns emptyList()
        coEvery { externo.todosMovimientosBodega() } returns emptyList()
        coEvery { externo.todosMovimientosTienda() } returns emptyList()
        coEvery { operaciones.salidasGlobales() } returns listOf(venta)
        coEvery { informes.todosInformesBodega() } returns emptyList()
        coEvery { informes.todosDetallesBodega() } returns emptyList()
        coEvery { informes.todosInventariosTienda() } returns emptyList()
        coEvery { informes.todasLineasTienda() } returns emptyList()
        coEvery { externo.todasLasCajas() } returns emptyList()
        coEvery { externo.todosLosDetallesCaja() } returns emptyList()
        coEvery { externo.todosEventosCaja() } returns emptyList()
        coEvery { externo.todasLasIncidencias() } returns emptyList()
        coEvery { operaciones.todosEventosConteo() } returns emptyList()
        coEvery { externo.todosEventosAdministracion() } returns emptyList()
        assertEquals(listOf(venta),vm.historialCompleto(gerente).salidas)
    }
    @Test fun administradorGestionaCuentasYRevocaSesionAlCambiarClave() = runTest {
        val servidor=mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm=operadorVM(servidor)
        runCurrent()
        val perfil=com.example.boxview.remoto.UsuarioServidorResponse(70,admin.correo,"ADMIN_SUCURSAL",1)
        coEvery { servidor.iniciar(admin.correo,"claveDemo") } returns perfil
        every { dao.sucursalesAdministradas(7) } returns flowOf(listOf(tienda,Sucursal(2,"Providencia")))
        respuesta(true) { vm.ingresar(admin.correo,"claveDemo",it) }
        try {
            coEvery { servidor.registrarEmpleado("nuevo@boxview.cl","ClaveNueva12","TRABAJADOR_TIENDA") } returns Unit
            coEvery { servidor.estadoEmpleado("nuevo@boxview.cl",false) } returns Unit
            assertTrue(runCatching { vm.registrarEmpleadoServidor(2,"nuevo@boxview.cl","ClaveNueva12","TRABAJADOR_TIENDA") }.isFailure)
            assertTrue(runCatching { vm.estadoEmpleadoServidor(2,"nuevo@boxview.cl",false) }.isFailure)
            vm.registrarEmpleadoServidor(1,"nuevo@boxview.cl","ClaveNueva12","TRABAJADOR_TIENDA")
            vm.estadoEmpleadoServidor(1,"nuevo@boxview.cl",false)
            coVerify(exactly=1) { servidor.registrarEmpleado("nuevo@boxview.cl","ClaveNueva12","TRABAJADOR_TIENDA") }
            coVerify(exactly=1) { servidor.estadoEmpleado("nuevo@boxview.cl",false) }
            respuesta(false,"") { vm.cambiarClaveCuenta("claveDemo","corta",it) }
            coVerify(exactly=0) { servidor.cambiarClave(any(),any()) }
            coEvery { servidor.cambiarClave("claveDemo","ClaveNueva12") } returns Unit
            respuesta(true,"Contraseña cambiada") { vm.cambiarClaveCuenta("claveDemo","ClaveNueva12",it) }
            assertNull(vm.sesion)
            assertTrue(vm.avisoSesion.contains("Contraseña cambiada"))
            coVerify(exactly=1) { servidor.cambiarClave("claveDemo","ClaveNueva12") }
        } finally { if(vm.sesion!=null) vm.cerrarSesion(); runCurrent() }
    }
    @Test fun catalogoConfirmaMutacionInclusoSiFallaActualizacion() = runTest {
        val servidor=mockk<com.example.boxview.remoto.SesionServidorRepository>()
        val vm=operadorVM(servidor)
        runCurrent()
        coEvery { servidor.iniciar(admin.correo,"claveDemo") } returns com.example.boxview.remoto.UsuarioServidorResponse(70,admin.correo,"ADMIN_SUCURSAL",1)
        every { dao.sucursalesAdministradas(7) } returns flowOf(listOf(tienda))
        respuesta(true) { vm.ingresar(admin.correo,"claveDemo",it) }
        try {
            val p=com.example.boxview.remoto.ProductoServidorResponse(3,"ROP-003","Polera","Vestuario",4,null,1,true)
            coEvery { servidor.desactivarProducto(3) } returns Unit
            coEvery { servidor.catalogoAdministracion() } throws java.io.IOException("sin red")
            respuesta(true,"Cambio guardado") { vm.cambiarEstadoCatalogoAdmin(p,it) }
            assertFalse(vm.catalogoAdmin.cargando)
            assertTrue(vm.catalogoAdmin.error.contains("Actualizar"))
            coEvery { servidor.catalogoAdministracion() } returns listOf(p.copy(activo=false))
            coEvery { servidor.catalogo() } returns emptyList()
            respuesta(true,"Catálogo actualizado") { vm.cargarCatalogoAdmin(it) }
            assertFalse(vm.catalogoAdmin.productos.single().activo)
            coEvery { servidor.reactivarProducto(3) } returns p
            coEvery { servidor.catalogoAdministracion() } returns listOf(p)
            respuesta(true,"Cambios guardados") { vm.cambiarEstadoCatalogoAdmin(p.copy(activo=false),it) }
            assertTrue(vm.catalogoAdmin.productos.single().activo)
            coVerify(exactly=1) { servidor.desactivarProducto(3) }
            coVerify(exactly=1) { servidor.reactivarProducto(3) }
        } finally { vm.cerrarSesion(); runCurrent() }
    }
}
