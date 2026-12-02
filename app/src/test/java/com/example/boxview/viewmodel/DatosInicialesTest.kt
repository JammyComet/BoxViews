package com.example.boxview.viewmodel

import android.util.Base64
import com.example.boxview.modelo.*
import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Assert.*
import org.junit.Test

class DatosInicialesTest {
    private val usuarios = mockk<UsuariosDao>(relaxed = true)
    private val productos = mockk<ProductosDao>(relaxed = true)
    private val cajas = mockk<CajasDao>(relaxed = true)
    private val inventarios = mockk<InventariosDao>(relaxed = true)
    private val tiendas = mockk<TiendasDao>(relaxed = true)
    private val admin = mockk<AdministracionDao>(relaxed = true)
    private val dao = InventarioDao(usuarios, productos, cajas, inventarios, tiendas, admin)
    private val precios = mockk<PreciosVentaDao>(relaxed = true)
    private val externo = mockk<AbastecimientoExternoDao>(relaxed = true)
    private val operaciones = mockk<OperacionesTiendaDao>(relaxed = true)
    private val informes = mockk<InformesGerenciaDao>(relaxed = true)
    private val cuentas = mutableMapOf<String, Usuario>()
    private val sucursales = mutableMapOf<Long, Sucursal>()
    private val bodegas = mutableMapOf<Long, Bodega>()
    private val catalogo = mutableMapOf<Long, Producto>()
    private val stock = mutableMapOf<Pair<Long,Long>, Existencia>()
    private val stockTienda = mutableMapOf<Pair<Long,Long>, ExistenciaTienda>()
    private val ubicaciones = mutableMapOf<Long, Posicion>()
    private val ubicacionesTienda = mutableMapOf<Long, PosicionTienda>()
    private val stockUbicado = mutableMapOf<Triple<Long,Long,Long>, ExistenciaUbicacionTienda>()
    private val cajasPorCodigo = mutableMapOf<String,Caja>()
    private val detalles = mutableListOf<DetalleCaja>()
    private val preciosGuardados = mutableMapOf<Pair<Long,Long>,PrecioVentaSucursal>()
    private val ventas = mutableListOf<SalidaTienda>()
    private val solicitudes = mutableListOf<SolicitudExterna>()
    private val permisosTienda = mutableSetOf<UsuarioSucursal>()
    private var secuencia = 100L
    private val hash: (String,ByteArray) -> String = { clave,sal -> clave + ":" + java.util.Base64.getEncoder().encodeToString(sal) }

    @Before fun preparar() {
        mockkStatic(Base64::class)
        every { Base64.encodeToString(any<ByteArray>(), Base64.NO_WRAP) } answers { java.util.Base64.getEncoder().encodeToString(firstArg()) }
        coEvery { usuarios.numeroUsuarios() } answers { cuentas.size }
        coEvery { usuarios.usuarioPorCorreo(any()) } answers { cuentas[firstArg<String>()] }
        coEvery { usuarios.siguienteIdUsuario() } answers { (cuentas.values.maxOfOrNull { it.id } ?: 0L)+1 }
        coEvery { usuarios.guardarUsuario(any()) } answers { val u=firstArg<Usuario>(); check(u.correo !in cuentas); cuentas[u.correo]=u }
        coEvery { productos.guardarSucursal(any()) } answers { val s=firstArg<Sucursal>(); sucursales[s.id]=s }
        coEvery { productos.guardarBodega(any()) } answers { val b=firstArg<Bodega>(); bodegas[b.id]=b }
        coEvery { productos.existeBodega(any()) } answers { if(bodegas.containsKey(firstArg<Long>())) 1 else 0 }
        coEvery { tiendas.existeSucursal(any()) } answers { if(sucursales.containsKey(firstArg<Long>())) 1 else 0 }
        coEvery { productos.sucursalesActuales() } answers { sucursales.values.toList() }
        coEvery { tiendas.numeroTiendasUsuario(any()) } answers { permisosTienda.count { it.usuarioId==firstArg<Long>() } }
        coEvery { tiendas.asignarUsuarioTienda(any()) } answers { permisosTienda.add(firstArg()); 1L }
        coEvery { tiendas.abasteceSucursal(any(),any()) } answers { if(firstArg<Long>()==secondArg<Long>()) 1 else 0 }
        coEvery { admin.administradorAutorizado(any(),any()) } answers { if(UsuarioSucursal(firstArg(),secondArg()) in permisosTienda) 1 else 0 }
        coEvery { productos.numeroProductos() } answers { catalogo.size }
        coEvery { productos.guardarProducto(any()) } answers { val p=firstArg<Producto>(); catalogo[p.id]=p }
        coEvery { productos.productoPorId(any()) } answers { catalogo[firstArg<Long>()] }
        coEvery { productos.posicionesActuales(any()) } answers { ubicaciones.values.filter { it.bodegaId==firstArg<Long>() } }
        coEvery { productos.guardarPosicionSiFalta(any()) } answers { val p=firstArg<Posicion>(); ubicaciones.putIfAbsent(p.id,p); p.id }
        coEvery { productos.guardarExistencia(any()) } answers { val e=firstArg<Existencia>().copy(id=++secuencia); stock[e.productoId to e.posicionId]=e; e.id }
        coEvery { productos.existencia(any(),any()) } answers { stock[firstArg<Long>() to secondArg<Long>()] }
        coEvery { productos.restarSiAlcanza(any(),any()) } answers {
            val e=stock.values.first { it.id==firstArg<Long>() }; val q=secondArg<Int>()
            if(e.cantidad<q) 0 else { stock[e.productoId to e.posicionId]=e.copy(cantidad=e.cantidad-q); 1 }
        }
        coEvery { productos.sumar(any(),any()) } answers { val e=stock.values.first { it.id==firstArg<Long>() }; stock[e.productoId to e.posicionId]=e.copy(cantidad=e.cantidad+secondArg<Int>()) }
        coEvery { tiendas.guardarExistenciaTienda(any()) } answers { val e=firstArg<ExistenciaTienda>().copy(id=++secuencia); stockTienda[e.sucursalId to e.productoId]=e; e.id }
        coEvery { tiendas.stockTiendaActual(any()) } answers { stockTienda.values.filter { it.sucursalId==firstArg<Long>() } }
        coEvery { tiendas.posicionesTiendaActuales(any()) } answers { ubicacionesTienda.values.filter { it.sucursalId==firstArg<Long>() } }
        coEvery { tiendas.guardarPosicionTienda(any()) } answers { val p=firstArg<PosicionTienda>().copy(id=++secuencia); ubicacionesTienda[p.id]=p; p.id }
        coEvery { tiendas.totalUbicadoTienda(any(),any()) } answers { stockUbicado.values.filter { it.sucursalId==firstArg<Long>() && it.productoId==secondArg<Long>() }.sumOf { it.cantidad } }
        coEvery { tiendas.guardarStockUbicacionTienda(any()) } answers { val e=firstArg<ExistenciaUbicacionTienda>().copy(id=++secuencia); stockUbicado[Triple(e.sucursalId,e.productoId,e.posicionId)]=e; e.id }
        coEvery { tiendas.stockUbicacionTienda(any(),any(),any()) } answers { stockUbicado[Triple(firstArg<Long>(),secondArg<Long>(),thirdArg<Long>())] }
        coEvery { tiendas.restarStockUbicacionTienda(any(),any()) } answers {
            val e=stockUbicado.values.first { it.id==firstArg<Long>() }; val q=secondArg<Int>()
            if(e.cantidad<q) 0 else { stockUbicado[Triple(e.sucursalId,e.productoId,e.posicionId)]=e.copy(cantidad=e.cantidad-q); 1 }
        }
        coEvery { operaciones.descontarTotal(any(),any(),any()) } answers {
            val k=firstArg<Long>() to secondArg<Long>(); val e=stockTienda.getValue(k); val q=thirdArg<Int>()
            if(e.cantidad<q) 0 else { stockTienda[k]=e.copy(cantidad=e.cantidad-q); 1 }
        }
        coEvery { precios.guardarPrecioSiFalta(any()) } answers { val p=firstArg<PrecioVentaSucursal>(); preciosGuardados.putIfAbsent(p.sucursalId to p.productoId,p); ++secuencia }
        coEvery { precios.precioActual(any(),any()) } answers { preciosGuardados[firstArg<Long>() to secondArg<Long>()] }
        coEvery { operaciones.registrarSalida(any()) } answers { ventas.add(firstArg()); ++secuencia }
        coEvery { operaciones.numeroSalidas() } answers { ventas.size }
        coEvery { operaciones.abrirInventario(any()) } answers { ++secuencia }
        coEvery { informes.guardarInforme(any()) } answers { ++secuencia }
        coEvery { cajas.numeroCajas() } answers { cajasPorCodigo.size }
        coEvery { cajas.cajaPorCodigo(any()) } answers { cajasPorCodigo[firstArg<String>()] }
        coEvery { cajas.guardarCaja(any()) } answers { val c=firstArg<Caja>(); check(c.codigo !in cajasPorCodigo); cajasPorCodigo[c.codigo]=c }
        coEvery { cajas.actualizarCaja(any()) } answers { val c=firstArg<Caja>(); cajasPorCodigo[c.codigo]=c }
        coEvery { cajas.guardarDetalleCaja(any()) } answers { detalles.add(firstArg<DetalleCaja>().copy(id=++secuencia)); secuencia }
        coEvery { cajas.detallesCaja(any()) } answers { detalles.filter { it.cajaId==firstArg<Long>() } }
        coEvery { externo.nuevaSolicitud(any()) } answers { solicitudes.add(firstArg()); ++secuencia }
        coEvery { externo.numeroSolicitudes() } answers { solicitudes.size }
    }
    @After fun limpiar() { unmockkStatic(Base64::class) }
    private suspend fun cargar() = cargarDatosIniciales(dao,precios,externo,operaciones,informes,hash)
    private fun comprobarEscenario() {
        assertEquals(11, cuentas.size)
        assertEquals(6, cuentas.values.map { it.rol }.toSet().size)
        assertEquals(cuentas.size, cuentas.values.map { it.id }.toSet().size)
        assertEquals(10,catalogo.size)
        assertEquals(20,preciosGuardados.size)
        assertEquals(11,ventas.size)
        assertEquals(9,cajasPorCodigo.size)
        assertEquals(6,solicitudes.size)
        assertEquals("EN_TRANSITO",cajasPorCodigo.getValue("CAJ-TRA-001").estado)
        assertEquals("CON_DIFERENCIA",cajasPorCodigo.getValue("CAJ-ING-HIST-002").estado)
        assertTrue(stock.values.all { it.cantidad>=0 })
        assertTrue(stockUbicado.values.all { it.cantidad>=0 })
        for(e in stockTienda.values) assertEquals(e.cantidad,stockUbicado.values.filter { it.sucursalId==e.sucursalId && it.productoId==e.productoId }.sumOf { it.cantidad })
        for(v in ventas) if(v.tipo=="VENTA") assertEquals(v.precioUnitarioVentaClp!!*v.cantidad,v.totalVentaClp) else assertNull(v.totalVentaClp)
        coVerify(exactly=1) { cajas.guardarIncidenciaCaja(match { it.esperado==7 && it.contado==5 }) }
    }
    @Test fun instalacionInicialConservaStockYNoDuplicaOperaciones() = runBlocking {
        cargar(); comprobarEscenario()
        val antes=stock.toMap(); val antesTienda=stockTienda.toMap(); val usuariosAntes=cuentas.toMap()
        cargar()
        assertEquals(antes,stock); assertEquals(antesTienda,stockTienda); assertEquals(usuariosAntes,cuentas)
        comprobarEscenario()
    }
    @Test fun recuperacionDeAccesoSinBorrarOperaciones() = runBlocking {
        asegurarAccesoBasicoTrasFalloInicial(dao,hash)
        assertEquals(11,cuentas.size); assertTrue(catalogo.isEmpty()); assertTrue(ventas.isEmpty())
        assertTrue(runCatching { asegurarAccesoBasicoTrasFalloInicial(dao,hash) }.isFailure)
        cargar(); comprobarEscenario()
    }
    @Test fun saldoHistoricoSinUbicacionVaARecepcion() = runBlocking {
        sucursales[1]=Sucursal(1,"Alameda")
        catalogo[3]=Producto(3,"P-003","Polera","Poleras")
        ubicacionesTienda[11]=PosicionTienda(11,1,"REC","RECEPCION","General",tipo="RECEPCION")
        ubicacionesTienda[12]=PosicionTienda(12,1,"A1","VENTAS","Poleras")
        stockTienda[1L to 3L]=ExistenciaTienda(10,1,3,9)
        asegurarUbicacionesTienda(dao,1)
        assertEquals(9,stockUbicado.getValue(Triple(1L,3L,11L)).cantidad)
        assertEquals(1,stockUbicado.size)
        asegurarUbicacionesTienda(dao,1)
        assertEquals(1,stockUbicado.size)
    }
}
