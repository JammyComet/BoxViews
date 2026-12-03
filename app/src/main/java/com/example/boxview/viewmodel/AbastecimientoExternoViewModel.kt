package com.example.boxview.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.mensajeErrorUsuario
import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.*
import com.example.boxview.repository.*
import java.math.BigDecimal
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class AbastecimientoExternoViewModel(app: Application) : AndroidViewModel(app) {
    private val api = RetrofitService.api
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    private val compras = AbastecimientoRepository(api, token)
    private val catalogo = ProductoRepository(api, token)
    private val personas = PersonalRepository(api, token)
    private val inventario = InventarioRepository(api, token)
    private val cajas = CajaRepository(api, token)

    data class LineaPedido(val productoId: Long, val cantidad: Int)

    data class NuevoProductoSolicitado(val nombre: String, val categoria: String, val minimo: Int)

    fun solicitudesBodega(id: Long) = DatosRemotos.observar(emptyList<SolicitudExterna>()) {
        compras.solicitudes(bodegaId = id).map { it.solicitud }
    }

    fun solicitudesSucursal(id: Long) = DatosRemotos.observar(emptyList<SolicitudExterna>()) {
        compras.solicitudes(sucursalId = id).map { it.solicitud }
    }

    fun solicitudesGerencia() = DatosRemotos.observar(emptyList<SolicitudExterna>()) {
        compras.solicitudes().map { it.solicitud }
    }

    fun lineas(id: Long) = DatosRemotos.observar(emptyList<LineaSolicitudExterna>()) { buscar(id)?.lineas.orEmpty() }

    fun entrega(id: Long) = DatosRemotos.observar(null as Caja?) { buscar(id)?.entrega }

    fun permisoGerencia(id: Long) = DatosRemotos.observar(-1) {
        if (api.perfil(token.autorizacion()).let { it.id == id && it.rol == "GERENTE" }) 1 else 0
    }

    fun detallesCaja(id: Long) = DatosRemotos.observar(emptyList<DetalleCaja>()) {
        compras.solicitudes().firstOrNull { it.entrega?.id == id }?.detalles.orEmpty()
    }

    fun operadores(bodega: Long) = DatosRemotos.observar(emptyList<Usuario>()) {
        val sid = listarBodegas().firstOrNull { it.id == bodega }?.sucursalId ?: return@observar emptyList()
        personas.listar(sid).filter { bodega in it.bodegas && it.usuario.activo && it.usuario.rol == "OPERADOR_BODEGA" }
            .map { it.usuario.comoUsuario() }
    }

    fun pendientesDeBodega(bodega: Long) = DatosRemotos.observar(emptyList<Producto>()) {
        compras.solicitudes(bodegaId = bodega).filter { it.entrega?.estado == "EN_REVISION" }
            .flatMap { it.productos }.filter { it.pendienteCatalogo }.distinctBy { it.id }
    }

    fun productos() = DatosRemotos.observar(emptyList<Producto>()) {
        listarSucursales().flatMap { catalogo.listarProductos(it.id) }.distinctBy { it.id }
    }

    fun productosSucursal(sid: Long) = DatosRemotos.observar(emptyList()) { catalogo.listarProductos(sid) }

    fun productosDeSolicitud(id: Long) = DatosRemotos.observar(emptyList<Producto>()) { buscar(id)?.productos.orEmpty() }

    fun sucursales() = DatosRemotos.observar(emptyList()) { listarSucursales() }

    fun bodegas() = DatosRemotos.observar(emptyList()) { listarBodegas() }

    fun historial() = DatosRemotos.observar(emptyList<EventoSolicitudExterna>()) {
        compras.solicitudes().flatMap { it.eventos }.sortedByDescending { it.fecha }
    }

    fun movimientosBodega() = DatosRemotos.observar(emptyList<Movimiento>()) {
        listarBodegas().flatMap { inventario.stockBodega(it.id, historialCompleto = true).movimientos }.sortedByDescending { it.fecha }
    }

    fun movimientosTienda() = DatosRemotos.observar(emptyList<MovimientoTienda>()) {
        listarSucursales().flatMap { movimientosTienda(it.id, cajas.listarTienda(it.id)) }.sortedByDescending { it.fecha }
    }

    fun indicadores() = DatosRemotos.observar(emptyList<IndicadorSucursal>()) {
        listarSucursales().map { s ->
            val bodegas = api.bodegas(token.autorizacion(), s.id).filter { it.activa }
            val incidenciasBodega = bodegas.sumOf { b -> cajas.listar(b.id).filter { it.caja.tipo == "INGRESO" }
                .sumOf { respuesta -> respuesta.incidencias.count { it.estado == "PENDIENTE" } } }
            val incidenciasTienda = cajas.listarTienda(s.id).sumOf { respuesta ->
                respuesta.incidencias.count { it.estado == "PENDIENTE" }
            }
            IndicadorSucursal(
                s.id,
                s.nombre,
                bodegas.size,
                bodegas.sumOf { b -> inventario.stockBodega(b.id).existencias.sumOf { it.cantidad.toLong() } },
                inventario.stockTienda(s.id).sumOf { it.cantidad.toLong() },
                incidenciasBodega + incidenciasTienda
            )
        }
    }

    fun alertas() = DatosRemotos.observar(emptyList<ProductoBajoMinimo>()) {
        listarSucursales().flatMap { s ->
            val bodegas = api.bodegas(token.autorizacion(), s.id).filter { it.activa }
            val saldo = bodegas.flatMap { inventario.stockBodega(it.id).existencias }
                .groupingBy { it.productoId }.fold(0) { suma, e -> suma + e.cantidad }
            val tienda = inventario.stockTienda(s.id).associate { it.productoId to it.cantidad }
            catalogo.listarProductos(s.id).mapNotNull { p ->
                val cantidad = (saldo[p.id] ?: 0) + (tienda[p.id] ?: 0)
                val minimo = p.minimoSucursal ?: p.minimo
                if (cantidad <= minimo) ProductoBajoMinimo(s.id, s.nombre, p.codigo, p.nombre, cantidad, minimo) else null
            }
        }
    }

    fun resumenFinanciero(gerenteId: Long) = DatosRemotos.observar(emptyList<ResumenFinancieroSucursal>()) {
        val pedidos = compras.solicitudes().groupBy { it.solicitud.sucursalId }
        listarSucursales().map { s ->
            val lote = pedidos[s.id].orEmpty()
            val aprobadas = lote.filter { it.solicitud.estado in setOf("APROBADA", "ENTREGA_PROGRAMADA", "RECIBIDA", "CON_DIFERENCIA") }
            val completadas = lote.filter { it.solicitud.estado in setOf("RECIBIDA", "CON_DIFERENCIA") }
            fun total(respuesta: SolicitudExternaResponse) =
                respuesta.lineas.sumOf { it.cantidad * (it.precioUnitarioCotizado ?: 0L) }
            val recibido = completadas.sumOf { r ->
                val precios = r.lineas.associate { it.productoId to (it.precioUnitarioCotizado ?: 0L) }
                r.detalles.sumOf { it.cantidadRecibida * precios.getOrDefault(it.productoId, 0L) }
            }
            val pendientes = lote.filter { it.solicitud.estado in setOf("PENDIENTE_ADMIN", "EN_GERENCIA") }
            ResumenFinancieroSucursal(
                s.id,
                s.nombre,
                aprobadas.sumOf { total(it) },
                recibido,
                aprobadas.filter { it !in completadas }.sumOf { total(it) },
                pendientes.size,
                completadas.size,
                pendientes.count { it.solicitud.estado == "PENDIENTE_ADMIN" }
            )
        }
    }

    fun resumenVentas(gerenteId: Long) = DatosRemotos.observar(emptyList<ResumenVentasSucursal>()) {
        listarSucursales().map { s ->
            val ventas = inventario.detalleTienda(s.id, historialCompleto = true).salidas.filter { it.tipo == "VENTA" }
            ResumenVentasSucursal(
                s.id,
                s.nombre,
                ventas.sumOf { it.cantidad.toLong() },
                ventas.count { it.totalVentaClp != null }.toLong(),
                ventas.sumOf { it.totalVentaClp ?: 0L },
                ventas.count { it.totalVentaClp == null }.toLong()
            )
        }
    }

    suspend fun ventasParaExportar(gerente: Usuario): List<SalidaTienda> {
        require(gerente.rol == "GERENTE") { "Acceso reservado a gerencia" }
        return listarSucursales().flatMap { inventario.detalleTienda(it.id, historialCompleto = true).salidas }
            .filter { it.tipo == "VENTA" && it.totalVentaClp != null }
    }

    suspend fun datosFinancierosExportacion(gerente: Usuario): Pair<List<SolicitudExterna>, List<LineaSolicitudExterna>> {
        require(gerente.rol == "GERENTE") { "Acceso reservado a gerencia" }
        val solicitudes = compras.solicitudes()
        return solicitudes.map { it.solicitud } to solicitudes.flatMap { it.lineas }
    }

    data class HistoricoCompleto(
        val eventos: List<EventoSolicitudExterna>,
        val bodega: List<Movimiento>,
        val tienda: List<MovimientoTienda>,
        val salidas: List<SalidaTienda>,
        val informesBodega: List<InformeInventario>,
        val detallesBodega: List<DetalleInformeInventario>,
        val inventariosTienda: List<InventarioTienda>,
        val detallesTienda: List<LineaInventarioTienda>,
        val cajas: List<Caja>,
        val detallesCaja: List<DetalleCaja>,
        val eventosCaja: List<EventoCaja>,
        val incidencias: List<IncidenciaCaja>,
        val eventosConteoTienda: List<EventoConteoTienda>,
        val eventosAdministracion: List<EventoAdministrativo>
    )

    suspend fun historialCompleto(gerente: Usuario): HistoricoCompleto {
        require(gerente.rol == "GERENTE") { "Acceso reservado a gerencia" }
        val sucursales = listarSucursales()
        val bodegas = listarBodegas()
        val cajasBodega = bodegas.flatMap { cajas.listar(it.id) }
        val cajasTienda = sucursales.associate { it.id to cajas.listarTienda(it.id) }
        val todas = (cajasBodega + cajasTienda.values.flatten()).distinctBy { it.caja.id }
        val campanias = inventario.campanias()
        val bodega = campanias.filter { it.tipo == "BODEGA" }
        val tienda = campanias.filter { it.tipo == "TIENDA" }
        return HistoricoCompleto(
            compras.solicitudes().flatMap { it.eventos },
            bodegas.flatMap { inventario.stockBodega(it.id, historialCompleto = true).movimientos },
            cajasTienda.flatMap { (sid, lote) -> movimientosTienda(sid, lote) },
            sucursales.flatMap { inventario.detalleTienda(it.id, historialCompleto = true).salidas },
            informesBodega(bodega, sucursales, bodegas),
            bodega.flatMap { it.detalleBodega() },
            tienda.map { it.comoInventarioTienda() },
            tienda.flatMap { it.detalleTienda() },
            todas.map { it.caja },
            todas.flatMap { it.detalles },
            todas.flatMap { it.eventos },
            todas.flatMap { it.incidencias },
            emptyList(),
            sucursales.flatMap { it.historial.orEmpty() }
        )
    }

    fun solicitarDesdeAdmin(
        admin: Usuario,
        sid: Long,
        bid: Long,
        productoExistenteId: Long?,
        nuevo: NuevoProductoSolicitado?,
        cantidad: Int,
        motivo: String,
        proveedorCotizado: String,
        precioUnitario: Long?,
        moneda: String = "CLP",
        tipoCambio: BigDecimal? = null,
        precioMoneda: BigDecimal? = null,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        val linea = LineaSolicitudRequest(
            productoExistenteId,
            cantidad,
            precioUnitario,
            nuevo?.let { ProductoRequest(it.nombre, it.categoria, it.minimo) },
            precioMoneda
        )
        compras.solicitar(SolicitudExternaRequest(bid, motivo, listOf(linea), proveedorCotizado, moneda, tipoCambio))
        "Solicitud cotizada y enviada a Gerencia"
    }

    fun editarProductoPendienteAdmin(
        admin: Usuario,
        sid: Long,
        solicitudId: Long,
        productoId: Long,
        nombre: String,
        categoria: String,
        minimo: Int,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        require(buscar(solicitudId)?.productos?.any { it.id == productoId && it.pendienteCatalogo } == true) {
            "Producto pendiente no disponible"
        }
        catalogo.actualizarProducto(productoId, sid, ProductoRequest(nombre, categoria, minimo))
        "Ficha actualizada"
    }

    fun vincularQrNuevoEnEntrega(
        jefe: Usuario,
        bodega: Bodega,
        productoId: Long,
        lectura: String,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        catalogo.vincularQr(productoId, bodega.id, validarContenidoQr(lectura))
        "QR vinculado. El producto quedará disponible después de recibirlo."
    }

    fun solicitar(
        jefe: Usuario,
        bodega: Bodega,
        motivo: String,
        lineas: List<LineaPedido>,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        compras.solicitar(SolicitudExternaRequest(
            bodega.id,
            motivo,
            lineas.map { LineaSolicitudRequest(it.productoId, it.cantidad) }
        ))
        "Solicitud enviada a Administración"
    }

    fun enviar(
        admin: Usuario,
        sucursalId: Long,
        id: Long,
        observacion: String,
        proveedorCotizado: String,
        precios: Map<Long, Long>,
        moneda: String = "CLP",
        tipoCambio: BigDecimal? = null,
        preciosMoneda: Map<Long, BigDecimal>? = null,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        api.actualizarEstadoSolicitud(
            token.autorizacion(),
            id,
            EstadoSolicitudRequest(
                "EN_GERENCIA",
                observacion,
                proveedorCotizado,
                precios,
                moneda = moneda,
                tipoCambioClp = tipoCambio,
                preciosMoneda = preciosMoneda
            )
        )
        "Cotización enviada a Gerencia"
    }

    fun decidir(
        gerente: Usuario,
        id: Long,
        aprobar: Boolean,
        motivo: String,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        compras.decidir(id, aprobar, motivo)
        if (aprobar) "Solicitud aprobada" else "Solicitud rechazada"
    }

    fun programar(
        admin: Usuario,
        sid: Long,
        id: Long,
        operadorId: Long,
        respuesta: (Boolean, String) -> Unit
    ) = accion(respuesta) {
        compras.programar(id, operadorId)
        "Entrega programada"
    }

    private suspend fun buscar(id: Long) = compras.solicitudes().firstOrNull { it.solicitud.id == id }

    private suspend fun listarSucursales() = api.sucursales(token.autorizacion())

    private suspend fun listarBodegas() = listarSucursales().flatMap { api.bodegas(token.autorizacion(), it.id) }

    private fun movimientosTienda(sid: Long, lista: List<CajaResponse>) = lista.flatMap { respuesta ->
        val evento = respuesta.eventos.firstOrNull {
            it.accion in setOf("RECEPCION_TIENDA_CONFIRMADA", "RECEPCION_TIENDA_CON_DIFERENCIA")
        }
        if (evento == null) emptyList() else respuesta.detalles.filter { it.cantidadRecibida > 0 }.map {
            MovimientoTienda(it.id, evento.usuarioId, sid, respuesta.caja.id, it.productoId, it.cantidadRecibida, evento.fecha)
        }
    }

    private fun accion(respuesta: (Boolean, String) -> Unit, tarea: suspend () -> String) {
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

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AbastecimientoExternoViewModel(app) as T
    }
}
