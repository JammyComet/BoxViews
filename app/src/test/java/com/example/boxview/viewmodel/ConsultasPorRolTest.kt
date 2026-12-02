package com.example.boxview.viewmodel

import android.app.Application
import com.example.boxview.modelo.*
import io.mockk.*
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** Verifica que las consultas de cada pantalla conserven los filtros y el flujo del DAO correspondiente. */
class ConsultasPorRolTest {
    private val app=mockk<Application>(relaxed=true)
    private val db=mockk<AppDatabase>()
    private val usuarios=mockk<UsuariosDao>()
    private val productos=mockk<ProductosDao>()
    private val cajas=mockk<CajasDao>()
    private val inventarios=mockk<InventariosDao>()
    private val tiendas=mockk<TiendasDao>()
    private val admin=mockk<AdministracionDao>()
    private val externo=mockk<AbastecimientoExternoDao>()
    private val precios=mockk<PreciosVentaDao>()
    private val operaciones=mockk<OperacionesTiendaDao>()
    private val campanias=mockk<CampaniasMensualesDao>()
    private val informes=mockk<InformesGerenciaDao>()
    private val tx=object:TransaccionesRoom {
        override suspend fun <T> ejecutar(bloque:suspend () -> T):T=bloque()
    }
    @Before fun preparar() {
        every { db.inventarioDao() } returns InventarioDao(usuarios,productos,cajas,inventarios,tiendas,admin)
        every { db.usuariosDao() } returns usuarios
        every { db.productosDao() } returns productos
        every { db.cajasDao() } returns cajas
        every { db.inventariosDao() } returns inventarios
        every { db.tiendasDao() } returns tiendas
        every { db.administracionDao() } returns admin
        every { db.abastecimientoExternoDao() } returns externo
        every { db.preciosVentaDao() } returns precios
        every { db.operacionesTiendaDao() } returns operaciones
        every { db.campaniasMensualesDao() } returns campanias
        every { db.informesGerenciaDao() } returns informes
    }
    @Test fun consultasAdministrador() {
        val vm=AdministradorViewModel(app,db,tx)
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { admin.sucursalesAdministradas(41L) } returns flujo
            assertSame(flujo,vm.sucursales(41L))
            verify(exactly=1) { admin.sucursalesAdministradas(41L) }
        }
        run {
            val flujo=flowOf(1)
            every { admin.observarAdministrador(41L, 42L) } returns flujo
            assertSame(flujo,vm.permiso(41L, 42L))
            verify(exactly=1) { admin.observarAdministrador(41L, 42L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { admin.bodegasAdministradas(41L) } returns flujo
            assertSame(flujo,vm.bodegas(41L))
            verify(exactly=1) { admin.bodegasAdministradas(41L) }
        }
        run {
            val flujo=flowOf(null)
            every { admin.configuracionSucursal(41L) } returns flujo
            assertSame(flujo,vm.configuracion(41L))
            verify(exactly=1) { admin.configuracionSucursal(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { admin.empleadosSucursal(41L) } returns flujo
            assertSame(flujo,vm.personal(41L))
            verify(exactly=1) { admin.empleadosSucursal(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { admin.minimosSucursal(41L) } returns flujo
            assertSame(flujo,vm.minimos(41L))
            verify(exactly=1) { admin.minimosSucursal(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { admin.historialAdministrativo(41L) } returns flujo
            assertSame(flujo,vm.historial(41L))
            verify(exactly=1) { admin.historialAdministrativo(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.productosSucursal(41L) } returns flujo
            assertSame(flujo,vm.productos(41L))
            verify(exactly=1) { productos.productosSucursal(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { precios.preciosSucursal(41L) } returns flujo
            assertSame(flujo,vm.preciosVenta(41L))
            verify(exactly=1) { precios.preciosSucursal(41L) }
        }
    }
    @Test fun consultasJefeBodega() {
        val vm=JefeBodegaViewModel(app,db,tx)
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { usuarios.operadoresDeBodega(41L) } returns flujo
            assertSame(flujo,vm.operadores(41L))
            verify(exactly=1) { usuarios.operadoresDeBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.ordenesJefatura(41L) } returns flujo
            assertSame(flujo,vm.ordenes(41L))
            verify(exactly=1) { cajas.ordenesJefatura(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.compromisosSalida(41L) } returns flujo
            assertSame(flujo,vm.compromisos(41L))
            verify(exactly=1) { cajas.compromisosSalida(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { inventarios.periodosJefatura(41L) } returns flujo
            assertSame(flujo,vm.periodos(41L))
            verify(exactly=1) { inventarios.periodosJefatura(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.incidenciasDeBodega(41L) } returns flujo
            assertSame(flujo,vm.incidencias(41L))
            verify(exactly=1) { cajas.incidenciasDeBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.cajasDeDestino(41L) } returns flujo
            assertSame(flujo,vm.cajasDestino(41L))
            verify(exactly=1) { cajas.cajasDeDestino(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.tiendasAbastecidas(41L) } returns flujo
            assertSame(flujo,vm.tiendasAbastecidas(41L))
            verify(exactly=1) { tiendas.tiendasAbastecidas(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.stockTienda(41L) } returns flujo
            assertSame(flujo,vm.stockTienda(41L))
            verify(exactly=1) { tiendas.stockTienda(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.observarDetallesCaja(41L) } returns flujo
            assertSame(flujo,vm.detalles(41L))
            verify(exactly=1) { cajas.observarDetallesCaja(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.observarPreparacionesCaja(41L) } returns flujo
            assertSame(flujo,vm.preparaciones(41L))
            verify(exactly=1) { cajas.observarPreparacionesCaja(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { inventarios.lineasInventario(41L) } returns flujo
            assertSame(flujo,vm.lineas(41L))
            verify(exactly=1) { inventarios.lineasInventario(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { inventarios.ajustesInventario(41L) } returns flujo
            assertSame(flujo,vm.ajustes(41L))
            verify(exactly=1) { inventarios.ajustesInventario(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { inventarios.inventariosBodega(41L) } returns flujo
            assertSame(flujo,vm.inventariosGenerales(41L))
            verify(exactly=1) { inventarios.inventariosBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { campanias.listarPorUbicacion("BODEGA", 41L) } returns flujo
            assertSame(flujo,vm.campaniasMensuales(41L))
            verify(exactly=1) { campanias.listarPorUbicacion("BODEGA", 41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { campanias.observarZonas(41L) } returns flujo
            assertSame(flujo,vm.zonasCampania(41L))
            verify(exactly=1) { campanias.observarZonas(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { inventarios.zonasInventario(41L) } returns flujo
            assertSame(flujo,vm.zonasGeneral(41L))
            verify(exactly=1) { inventarios.zonasInventario(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { inventarios.tareasInventarioBodega(41L) } returns flujo
            assertSame(flujo,vm.tareasGeneral(41L))
            verify(exactly=1) { inventarios.tareasInventarioBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.revisionesCaja(41L) } returns flujo
            assertSame(flujo,vm.revisionesCaja(41L))
            verify(exactly=1) { cajas.revisionesCaja(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.productosSucursal(41L) } returns flujo
            assertSame(flujo,vm.catalogoProductos(41L))
            verify(exactly=1) { productos.productosSucursal(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.productosPendientesEntregaBodega(41L) } returns flujo
            assertSame(flujo,vm.productosPendientesEntrega(41L))
            verify(exactly=1) { productos.productosPendientesEntregaBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { usuarios.operadoresDeSucursalDisponibles(41L) } returns flujo
            assertSame(flujo,vm.todosOperadores(41L))
            verify(exactly=1) { usuarios.operadoresDeSucursalDisponibles(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.solicitudesDeBodega(41L) } returns flujo
            assertSame(flujo,vm.solicitudesDeReposicion(41L))
            verify(exactly=1) { tiendas.solicitudesDeBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.posiciones(41L) } returns flujo
            assertSame(flujo,vm.ubicaciones(41L))
            verify(exactly=1) { productos.posiciones(41L) }
        }
    }
    @Test fun consultasJefeTienda() {
        val vm=JefeTiendaViewModel(app,db,tx)
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.solicitudesDeTienda(41L) } returns flujo
            assertSame(flujo,vm.solicitudes(41L))
            verify(exactly=1) { tiendas.solicitudesDeTienda(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.productosEnReposicion(41L) } returns flujo
            assertSame(flujo,vm.productosEnReposicion(41L))
            verify(exactly=1) { tiendas.productosEnReposicion(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.bodegasDeTienda(41L) } returns flujo
            assertSame(flujo,vm.bodegas(41L))
            verify(exactly=1) { tiendas.bodegasDeTienda(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.trabajadoresDeTienda(41L) } returns flujo
            assertSame(flujo,vm.equipo(41L))
            verify(exactly=1) { tiendas.trabajadoresDeTienda(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.trabajadoresSinAsignacion() } returns flujo
            assertSame(flujo,vm.trabajadores())
            verify(exactly=1) { tiendas.trabajadoresSinAsignacion() }
        }
    }
    @Test fun consultasTrabajadorTienda() {
        val vm=TrabajadorTiendaViewModel(app,db,tx)
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.tiendasAutorizadas(41L) } returns flujo
            assertSame(flujo,vm.tiendasAsignadas(41L))
            verify(exactly=1) { tiendas.tiendasAutorizadas(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.cajasPendientesTienda(-1L) } returns flujo
            assertSame(flujo,vm.pendientes())
            verify(exactly=1) { tiendas.cajasPendientesTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.cajasRecibidasTienda(-1L) } returns flujo
            assertSame(flujo,vm.recibidas())
            verify(exactly=1) { tiendas.cajasRecibidasTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.stockTienda(-1L) } returns flujo
            assertSame(flujo,vm.existencias())
            verify(exactly=1) { tiendas.stockTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.diferenciasStockTienda(-1L) } returns flujo
            assertSame(flujo,vm.diferenciasStock())
            verify(exactly=1) { tiendas.diferenciasStockTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.posicionesTienda(-1L) } returns flujo
            assertSame(flujo,vm.posiciones())
            verify(exactly=1) { tiendas.posicionesTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.posicionesTiendaTodas(-1L) } returns flujo
            assertSame(flujo,vm.todasLasPosiciones())
            verify(exactly=1) { tiendas.posicionesTiendaTodas(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.stockUbicacionesTienda(-1L) } returns flujo
            assertSame(flujo,vm.stockPorUbicacion())
            verify(exactly=1) { tiendas.stockUbicacionesTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.movimientosUbicacionTienda(-1L) } returns flujo
            assertSame(flujo,vm.movimientosUbicaciones())
            verify(exactly=1) { tiendas.movimientosUbicacionTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.movimientosDeTienda(-1L) } returns flujo
            assertSame(flujo,vm.movimientos())
            verify(exactly=1) { tiendas.movimientosDeTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.incidenciasDeTienda(-1L) } returns flujo
            assertSame(flujo,vm.incidencias())
            verify(exactly=1) { tiendas.incidenciasDeTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.eventosRecepcionTienda(-1L) } returns flujo
            assertSame(flujo,vm.eventosRecepcion())
            verify(exactly=1) { tiendas.eventosRecepcionTienda(-1L) }
        }
        run {
            val flujo=flowOf(null)
            every { cajas.observarCaja(-1L) } returns flujo
            assertSame(flujo,vm.observarCaja())
            verify(exactly=1) { cajas.observarCaja(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.observarDetallesCaja(-1L) } returns flujo
            assertSame(flujo,vm.detallesCaja())
            verify(exactly=1) { cajas.observarDetallesCaja(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { operaciones.salidas(-1L) } returns flujo
            assertSame(flujo,vm.salidas())
            verify(exactly=1) { operaciones.salidas(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { precios.preciosSucursal(-1L) } returns flujo
            assertSame(flujo,vm.preciosVentaTienda())
            verify(exactly=1) { precios.preciosSucursal(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { operaciones.inventarios(-1L) } returns flujo
            assertSame(flujo,vm.inventariosTienda())
            verify(exactly=1) { operaciones.inventarios(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { campanias.listarPorUbicacion("TIENDA", -1L) } returns flujo
            assertSame(flujo,vm.campaniasMensualesTienda())
            verify(exactly=1) { campanias.listarPorUbicacion("TIENDA", -1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { campanias.observarZonas(41L) } returns flujo
            assertSame(flujo,vm.zonasCampania(41L))
            verify(exactly=1) { campanias.observarZonas(41L) }
        }
        run {
            val flujo=flowOf(null)
            every { operaciones.inventarioAbiertoFlujo(-1L) } returns flujo
            assertSame(flujo,vm.inventarioTiendaAbierto())
            verify(exactly=1) { operaciones.inventarioAbiertoFlujo(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { operaciones.lineasFlujo(41L) } returns flujo
            assertSame(flujo,vm.lineasConteoTienda(41L))
            verify(exactly=1) { operaciones.lineasFlujo(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { operaciones.zonasInventarioTienda(41L) } returns flujo
            assertSame(flujo,vm.zonasConteoTienda(41L))
            verify(exactly=1) { operaciones.zonasInventarioTienda(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { tiendas.trabajadoresDeTienda(-1L) } returns flujo
            assertSame(flujo,vm.trabajadoresParaInventario())
            verify(exactly=1) { tiendas.trabajadoresDeTienda(-1L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { inventarios.estantesVacios("TIENDA", 41L) } returns flujo
            assertSame(flujo,vm.estantesVaciosTienda(41L))
            verify(exactly=1) { inventarios.estantesVacios("TIENDA", 41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { operaciones.eventosConteo(41L) } returns flujo
            assertSame(flujo,vm.eventosConteoTienda(41L))
            verify(exactly=1) { operaciones.eventosConteo(41L) }
        }
    }
    @Test fun consultasAbastecimientoExterno() {
        val vm=AbastecimientoExternoViewModel(app,db,tx)
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.solicitudesDeBodega(41L) } returns flujo
            assertSame(flujo,vm.solicitudesBodega(41L))
            verify(exactly=1) { externo.solicitudesDeBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.solicitudesDeSucursal(41L) } returns flujo
            assertSame(flujo,vm.solicitudesSucursal(41L))
            verify(exactly=1) { externo.solicitudesDeSucursal(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.todasSolicitudes() } returns flujo
            assertSame(flujo,vm.solicitudesGerencia())
            verify(exactly=1) { externo.todasSolicitudes() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.observarLineas(41L) } returns flujo
            assertSame(flujo,vm.lineas(41L))
            verify(exactly=1) { externo.observarLineas(41L) }
        }
        run {
            val flujo=flowOf(null)
            every { externo.cajaEntrega(41L) } returns flujo
            assertSame(flujo,vm.entrega(41L))
            verify(exactly=1) { externo.cajaEntrega(41L) }
        }
        run {
            val flujo=flowOf(1)
            every { externo.gerenteActivo(41L) } returns flujo
            assertSame(flujo,vm.permisoGerencia(41L))
            verify(exactly=1) { externo.gerenteActivo(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.resumenFinanciero(41L) } returns flujo
            assertSame(flujo,vm.resumenFinanciero(41L))
            verify(exactly=1) { externo.resumenFinanciero(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { precios.resumenVentasGerencia(41L) } returns flujo
            assertSame(flujo,vm.resumenVentas(41L))
            verify(exactly=1) { precios.resumenVentasGerencia(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { cajas.observarDetallesCaja(41L) } returns flujo
            assertSame(flujo,vm.detallesCaja(41L))
            verify(exactly=1) { cajas.observarDetallesCaja(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.indicadoresGlobales() } returns flujo
            assertSame(flujo,vm.indicadores())
            verify(exactly=1) { externo.indicadoresGlobales() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.faltantesGlobales() } returns flujo
            assertSame(flujo,vm.alertas())
            verify(exactly=1) { externo.faltantesGlobales() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.eventosGlobales() } returns flujo
            assertSame(flujo,vm.historial())
            verify(exactly=1) { externo.eventosGlobales() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.movimientosGlobalesBodega() } returns flujo
            assertSame(flujo,vm.movimientosBodega())
            verify(exactly=1) { externo.movimientosGlobalesBodega() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.movimientosGlobalesTienda() } returns flujo
            assertSame(flujo,vm.movimientosTienda())
            verify(exactly=1) { externo.movimientosGlobalesTienda() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { externo.operadoresRecepcion(41L) } returns flujo
            assertSame(flujo,vm.operadores(41L))
            verify(exactly=1) { externo.operadoresRecepcion(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.productosPendientesEntregaBodega(41L) } returns flujo
            assertSame(flujo,vm.pendientesDeBodega(41L))
            verify(exactly=1) { productos.productosPendientesEntregaBodega(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.productos() } returns flujo
            assertSame(flujo,vm.productos())
            verify(exactly=1) { productos.productos() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.productosSucursal(41L) } returns flujo
            assertSame(flujo,vm.productosSucursal(41L))
            verify(exactly=1) { productos.productosSucursal(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.productosDeSolicitud(41L) } returns flujo
            assertSame(flujo,vm.productosDeSolicitud(41L))
            verify(exactly=1) { productos.productosDeSolicitud(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.sucursales() } returns flujo
            assertSame(flujo,vm.sucursales())
            verify(exactly=1) { productos.sucursales() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { productos.todasBodegas() } returns flujo
            assertSame(flujo,vm.bodegas())
            verify(exactly=1) { productos.todasBodegas() }
        }
    }
    @Test fun consultasInformeGerencia() {
        val vm=InformeGerenciaViewModel(app,db,tx)
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { informes.informes() } returns flujo
            assertSame(flujo,vm.informes())
            verify(exactly=1) { informes.informes() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { campanias.finalizadas() } returns flujo
            assertSame(flujo,vm.campaniasFinalizadas())
            verify(exactly=1) { campanias.finalizadas() }
        }
        run {
            val flujo=flowOf(1)
            every { campanias.pendientesGerencia() } returns flujo
            assertSame(flujo,vm.informesConsolidadosNuevos())
            verify(exactly=1) { campanias.pendientesGerencia() }
        }
        run {
            val flujo=flowOf(1)
            every { informes.nuevos() } returns flujo
            assertSame(flujo,vm.nuevos())
            verify(exactly=1) { informes.nuevos() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { informes.detalles(41L) } returns flujo
            assertSame(flujo,vm.detalles(41L))
            verify(exactly=1) { informes.detalles(41L) }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { informes.informesTienda() } returns flujo
            assertSame(flujo,vm.informesTienda())
            verify(exactly=1) { informes.informesTienda() }
        }
        run {
            val flujo=flowOf(1)
            every { informes.nuevosTienda() } returns flujo
            assertSame(flujo,vm.nuevosTienda())
            verify(exactly=1) { informes.nuevosTienda() }
        }
        run {
            val flujo=flowOf(emptyList<Nothing>())
            every { informes.detalleTienda(41L) } returns flujo
            assertSame(flujo,vm.detalleTienda(41L))
            verify(exactly=1) { informes.detalleTienda(41L) }
        }
    }
}
