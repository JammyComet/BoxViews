package com.example.boxview.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.boxview.mensajeErrorUsuario
import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.*
import com.example.boxview.repository.InventarioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class InformeGerenciaViewModel(app: Application) : AndroidViewModel(app) {
    private val api = RetrofitService.api
    private val token = SesionDatabase.getDatabase(app).tokenDao()
    private val inventario = InventarioRepository(api, token)

    fun campaniasFinalizadas() = DatosRemotos.observar(emptyList<CampaniaMensual>()) {
        inventario.campanias().map { it.comoCampania() }
    }

    private fun resumir(c: CampaniaResponse) = resumirProductosInventario(c.detalles.map { d ->
        FilaResumenInventario(d.codigo, d.producto, d.cantidadSistema, d.cantidadContada)
    })

    suspend fun datosCampaniasParaExportar(gerente: Usuario): Pair<List<CampaniaMensual>, Map<Long, List<ResumenProductoInventario>>> {
        require(gerente.rol == "GERENTE") { "Exportación reservada a gerencia" }
        val datos = inventario.campanias()
        return datos.map { it.comoCampania() } to datos.associate { it.id to resumir(it) }
    }

    fun informesConsolidadosNuevos() = DatosRemotos.observar(0) {
        inventario.campanias().count { it.revisadaPor == null }
    }

    fun resumenCampania(id: Long) = DatosRemotos.observar(emptyList<ResumenProductoInventario>()) {
        inventario.campanias().firstOrNull { it.id == id }?.let(::resumir).orEmpty()
    }

    fun revisarCampania(gerente: Usuario, id: Long, respuesta: (Boolean, String) -> Unit) = revisar(id, respuesta)

    fun revisarAdmin(
        admin: Usuario,
        sucursalId: Long,
        tipo: String,
        informeId: Long,
        respuesta: (Boolean, String) -> Unit
    ) =
        revisar(informeId, respuesta)

    fun informes() = DatosRemotos.observar(emptyList<InformeInventario>()) {
        informesBodega(inventario.campanias(), api.sucursales(token.autorizacion()))
    }

    fun nuevos() = DatosRemotos.observar(0) {
        inventario.campanias().count { it.tipo == "BODEGA" && it.revisadaPor == null }
    }

    fun detalles(id: Long) = DatosRemotos.observar(emptyList<DetalleInformeInventario>()) {
        inventario.campanias().firstOrNull { it.id == id }?.detalleBodega().orEmpty()
    }

    fun informesTienda() = DatosRemotos.observar(emptyList<InventarioTienda>()) {
        inventario.campanias().filter { it.tipo == "TIENDA" }.map { it.comoInventarioTienda() }
    }

    fun nuevosTienda() = DatosRemotos.observar(0) {
        inventario.campanias().count { it.tipo == "TIENDA" && it.revisadaPor == null }
    }

    fun detalleTienda(id: Long) = DatosRemotos.observar(emptyList<LineaInventarioTienda>()) {
        inventario.campanias().firstOrNull { it.id == id }?.detalleTienda().orEmpty()
    }

    fun revisarTienda(gerente: Usuario, id: Long, respuesta: (Boolean, String) -> Unit) = revisar(id, respuesta)

    fun marcarRevisado(gerente: Usuario, id: Long, respuesta: (Boolean, String) -> Unit) = revisar(id, respuesta)

    private fun revisar(id: Long, respuesta: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                inventario.actualizarCampania(id, ActualizacionCampaniaRequest("REVISADA"))
                DatosRemotos.actualizar()
                AvisosOperacion.confirmar("Informe revisado")
                respuesta(true, "Informe revisado")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { respuesta(false, mensajeErrorUsuario(e, "No se pudo revisar el informe")) }
        }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            InformeGerenciaViewModel(app) as T
    }
}

internal fun CampaniaResponse.comoCampania() = CampaniaMensual(
    id,
    tipo,
    ubicacionId,
    sucursalId,
    mes,
    estado,
    fechaInicio,
    fechaFinal,
    if (revisadaPor == null) "NUEVO" else "REVISADO",
    revisadaPor,
    fechaRevision
)

internal fun CampaniaResponse.comoInventarioTienda() = InventarioTienda(
    id = id,
    sucursalId = sucursalId,
    nombre = mes,
    estado = if (estado == "FINALIZADA") "CERRADO" else "ABIERTO",
    fechaApertura = fechaInicio,
    fechaCierre = fechaFinal,
    estadoRevision = if (revisadaPor == null) "NUEVO" else "REVISADO",
    revisadoPor = revisadaPor,
    fechaRevision = fechaRevision,
    campaniaId = id
)

internal fun CampaniaResponse.detalleTienda() = detalles.mapIndexed { index, d ->
    LineaInventarioTienda(
        id = index.toLong() + 1,
        inventarioId = id,
        productoId = d.productoId,
        posicionId = d.posicionId,
        stockInicio = d.cantidadSistema,
        cantidadContada = d.cantidadContada,
        codigoProductoCierre = d.codigo,
        nombreProductoCierre = d.producto,
        rutaUbicacionCierre = zonas.firstOrNull { it.posicionId == d.posicionId }?.ruta
    )
}

internal fun CampaniaResponse.detalleBodega() = detalles.mapIndexed { index, d ->
    DetalleInformeInventario(
        index.toLong() + 1,
        id,
        d.productoId,
        d.codigo,
        d.producto,
        zonas.firstOrNull { it.posicionId == d.posicionId }?.ruta.orEmpty(),
        d.cantidadSistema,
        d.cantidadContada,
        d.ajusteAplicado
    )
}

internal fun informesBodega(
    campanias: List<CampaniaResponse>,
    sucursales: List<Sucursal>,
    bodegas: List<Bodega> = emptyList()
): List<InformeInventario> = campanias.filter { it.tipo == "BODEGA" }.map { c ->
    InformeInventario(
        id = c.id,
        inventarioId = c.id,
        sucursalId = c.sucursalId,
        bodegaId = c.ubicacionId,
        sucursalNombre = sucursales.firstOrNull { it.id == c.sucursalId }?.nombre.orEmpty(),
        bodegaNombre = bodegas.firstOrNull { it.id == c.ubicacionId }?.nombre ?: "Bodega ${c.ubicacionId}",
        nombre = c.mes,
        estadoCierre = c.estado,
        fechaApertura = c.fechaInicio,
        fechaCierre = c.fechaFinal ?: c.fechaInicio,
        cerradoPor = c.zonas.mapNotNull { it.asignadoA }.firstOrNull() ?: 0L,
        posiciones = c.zonas.size,
        productosContados = c.detalles.count { it.cantidadContada != null },
        productosSinContar = c.detalles.count { it.cantidadContada == null },
        lineasConDiferencia = c.detalles.count { it.cantidadContada != null && it.cantidadContada != it.cantidadSistema },
        unidadesSistema = c.detalles.sumOf { it.cantidadSistema },
        unidadesContadas = c.detalles.sumOf { it.cantidadContada ?: 0 },
        ajustesAplicados = c.detalles.count { it.ajusteAplicado },
        estadoRevision = if (c.revisadaPor == null) "NUEVO" else "REVISADO",
        revisadoPor = c.revisadaPor,
        fechaRevision = c.fechaRevision
    )
}
