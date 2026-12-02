package com.example.boxview.ui.view

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.Bodega
import com.example.boxview.remoto.*
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel
import retrofit2.HttpException

private fun etiquetaSolicitud(s: String) = when (s) {
    "PENDIENTE_ADMIN" -> "Pendiente de cotización"
    "EN_GERENCIA" -> "En revisión de gerencia"
    "APROBADA" -> "Aprobada"
    "RECHAZADA" -> "Rechazada"
    "ENTREGA_PROGRAMADA" -> "Entrega programada"
    "RECIBIDA" -> "Recibida"
    "CON_DIFERENCIA" -> "Recibida con diferencias"
    else -> s
}
private data class FilaPedidoServidor(val clave: Int, val producto: Long? = null, val nuevo: Boolean = false,
    val nombre: String = "", val categoria: String = "", val minimo: String = "5", val cantidad: String = "", val precio: String = "")

/** Flujo compartido con los otros usuarios y dispositivos, sin modificar el inventario local. */
@Composable
fun PantallaAbastecimientoServidor(base: OperadorViewModel, bodegas: List<Bodega> = emptyList(), soloRecepcion: Boolean = false) {
    val rol = base.sesion?.rol ?: return
    val sid = base.sucursalSesion
    val gerencia = rol == "GERENCIA"
    val admin = rol == "ADMIN_SUCURSAL"
    val jefe = rol == "JEFE_BODEGA"
    val operador = rol == "OPERADOR_BODEGA"
    if (!gerencia && sid == null) return
    val consulta = recordarConsultaServidor(Triple(sid, rol, base.bodegaActiva?.id)) { base.solicitudesServidor(sid) }
    val catalogo = recordarConsultaServidor(sid to rol) { base.catalogoServidor() }
    val avisar = recordarAvisoOperacion()
    var ocupado by remember { mutableStateOf(false) }
    fun ejecutar(operacion: suspend SesionServidorRepository.() -> Unit, terminado: () -> Unit = {}) {
        if (ocupado) return
        ocupado = true
        base.ejecutarOperacionServidor(operacion) { ok, msg ->
            ocupado = false; avisar(ok, msg)
            if (ok) { terminado(); consulta.actualizar(); catalogo.actualizar() }
        }
    }
    val pedidos = consulta.datos.orEmpty().filter {
        (admin || gerencia || it.bodegaId == base.bodegaActiva?.id) &&
            (!soloRecepcion || it.estado == "ENTREGA_PROGRAMADA")
    }
    ColumnaOperador {
        TituloSeccion(if (gerencia) "GERENCIA" else if (admin) "ADMINISTRACIÓN" else "BODEGA",
            if (soloRecepcion) "Ingresos pendientes" else "Abastecimiento externo", "Solicitudes y entregas compartidas")
        EstadoConsultaServidor(consulta)
        if (!soloRecepcion && (admin || jefe)) {
            FormularioPedidoServidor(admin, sid!!, if (admin) bodegas.filter { it.activa } else listOfNotNull(base.bodegaActiva),
                catalogo, ocupado, enviar = { datos, limpiar -> ejecutar({ crearSolicitud(datos) }, limpiar) })
        }
        Text(if (gerencia) "Solicitudes de todas las sucursales (${pedidos.size})" else "Solicitudes (${pedidos.size})", fontWeight = FontWeight.Bold)
        if (consulta.datos != null && pedidos.isEmpty()) Text("No hay solicitudes para mostrar.")
        pedidos.forEach { s -> key(s.id) {
            TarjetaPanel {
                Text("Solicitud #${s.id}", fontWeight = FontWeight.Bold)
                EtiquetaEstado(etiquetaSolicitud(s.estado), warning = s.estado == "RECHAZADA" || s.estado == "CON_DIFERENCIA", success = s.estado == "RECIBIDA")
                Text("Sucursal ${s.sucursalId} · Bodega ${s.bodegaId}", style = MaterialTheme.typography.bodySmall)
                Text(s.motivo)
                val detalles = recordarConsultaServidor(s.id to consulta.revision) { base.productosSolicitudServidor(s.id) }
                val fichas = detalles.datos.orEmpty()
                if (detalles.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (detalles.error.isNotBlank()) { Text(detalles.error, color = MaterialTheme.colorScheme.error); BotonAccion("Reintentar detalle", outlined = true, onClick = { detalles.actualizar() }) }
                s.lineas.forEach { l ->
                    val p = fichas.firstOrNull { it.id == l.productoId }
                    Text("${p?.codigo ?: "#${l.productoId}"} · ${p?.nombre ?: "Producto"} · ${l.cantidad} uds.")
                    if ((admin || gerencia) && l.precioUnitarioCotizado != null) Text("$${l.precioUnitarioCotizado} CLP / unidad", style = MaterialTheme.typography.bodySmall)
                }
                if (admin || gerencia) {
                    s.proveedorCotizado?.let { Text("Proveedor: $it") }
                    if (s.lineas.all { it.precioUnitarioCotizado != null }) Text("Total: $${s.lineas.sumOf { it.cantidad.toLong() * (it.precioUnitarioCotizado ?: 0L) }} CLP", fontWeight = FontWeight.SemiBold)
                }
                s.observacion?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (admin && s.estado == "PENDIENTE_ADMIN") FormularioCotizacion(s, fichas, ocupado) { datos -> ejecutar({ cotizar(s.id, datos) }) }
                if (gerencia && s.estado == "EN_GERENCIA") {
                    var observacion by remember { mutableStateOf("") }
                    CampoFormulario("Observación", observacion, { observacion = it.take(300) }, enabled = !ocupado)
                    BotonAccion("Aprobar solicitud", cargando = ocupado, onClick = { ejecutar({ decidir(s.id, DecisionAlta("APROBAR", observacion)) }) })
                    BotonAccion("Rechazar solicitud", outlined = true, enabled = !ocupado && observacion.trim().length >= 5,
                        onClick = { ejecutar({ decidir(s.id, DecisionAlta("RECHAZAR", observacion)) }) })
                }
                if (admin && s.estado == "APROBADA") BotonAccion("Programar entrega", cargando = ocupado, onClick = { ejecutar({ programar(s.id) }) })
                if (s.estado == "ENTREGA_PROGRAMADA") {
                    val codigo = "BV-ENTREGA-${s.id}"
                    Text("Etiqueta de entrega: $codigo", fontWeight = FontWeight.SemiBold)
                    CodigoQrCaja(codigo)
                    if (jefe || operador) {
                        val estadoLlegada = recordarConsultaServidor(s.id to consulta.revision) {
                            try { base.recepcionServidor(s.id) } catch (e: HttpException) { if (e.code() == 404) null else throw e }
                        }
                        if (estadoLlegada.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else if (estadoLlegada.error.isNotBlank()) { Text(estadoLlegada.error, color = MaterialTheme.colorScheme.error); BotonAccion("Reintentar recepción", outlined = true, onClick = { estadoLlegada.actualizar() }) }
                        else if (estadoLlegada.datos == null) {
                            var qr by remember { mutableStateOf("") }
                            var camara by remember { mutableStateOf(false) }
                            if (camara) ModalEscaner("Escanear etiqueta de entrega", cerrar = { camara = false }) { leido -> qr = leido; camara = false }
                            CampoFormulario("QR de la entrega", qr, { qr = it }, enabled = !ocupado)
                            BotonAccion("Escanear entrega", outlined = true, enabled = !ocupado, onClick = { camara = true })
                            BotonAccion("Registrar llegada física", cargando = ocupado, enabled = qr.trim() == codigo, onClick = { ejecutar({ llegada(s.id) }) })
                        } else if (estadoLlegada.datos?.etapa == "LLEGADA_REGISTRADA") {
                            EtiquetaEstado("Llegada registrada", success = true)
                            if (jefe && detalles.datos != null) FormularioRecepcionServidor(s, fichas, ocupado,
                                vincular = { pid, qr -> ejecutar({ vincular(s.id, pid, qr) }) },
                                confirmar = { datos -> ejecutar({ confirmar(s.id, datos) }) })
                            else if (operador) Text("Jefatura de bodega debe confirmar las cantidades físicas.")
                        }
                    }
                }
            }
        } }
    }
}

@Composable
private fun FormularioPedidoServidor(admin: Boolean, sid: Long, bodegas: List<Bodega>, catalogo: ConsultaServidor<List<ProductoServidorResponse>>, ocupado: Boolean,
    enviar: (SolicitudAlta, () -> Unit) -> Unit) {
    var mostrar by remember { mutableStateOf(false) }
    var bodega by remember { mutableStateOf<Long?>(null) }
    var motivo by remember { mutableStateOf("") }
    var proveedor by remember { mutableStateOf("") }
    var filas by remember { mutableStateOf(listOf(FilaPedidoServidor(0))) }
    var secuencia by remember { mutableIntStateOf(1) }
    BotonAccion(if (mostrar) "Ocultar nueva solicitud" else "Nueva solicitud", outlined = true, enabled = !ocupado, onClick = { mostrar = !mostrar })
    androidx.compose.animation.AnimatedVisibility(mostrar) {
        TarjetaPanel {
            SelectorSimple("Bodega de destino", bodegas.map { it.id to it.nombre }, bodega ?: bodegas.singleOrNull()?.id) { bodega = it }
            CampoFormulario("Motivo de reposición", motivo, { motivo = it.take(300) }, enabled = !ocupado)
            if (admin) CampoFormulario("Proveedor cotizado", proveedor, { proveedor = it.take(100) }, enabled = !ocupado)
            if (catalogo.error.isNotBlank()) { Text(catalogo.error, color = MaterialTheme.colorScheme.error); BotonAccion("Reintentar catálogo", outlined = true, onClick = { catalogo.actualizar() }) }
            if (catalogo.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            filas.forEachIndexed { i, f -> key(f.clave) {
                fun cambiar(n: FilaPedidoServidor) { filas = filas.map { if (it.clave == n.clave) n else it } }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Producto ${i+1}", fontWeight = FontWeight.SemiBold)
                    if (filas.size > 1) TextButton(enabled = !ocupado, onClick = { filas = filas.filterNot { it.clave == f.clave } }) { Text("Quitar") }
                }
                if (admin) Row { Checkbox(checked = f.nuevo, enabled = !ocupado, onCheckedChange = { cambiar(f.copy(nuevo = it, producto = null)) }); Text("Nuevo producto", modifier = Modifier.padding(top = 14.dp)) }
                if (f.nuevo) {
                    CampoFormulario("Nombre", f.nombre, { cambiar(f.copy(nombre = it.take(160))) }, enabled = !ocupado)
                    CampoFormulario("Categoría", f.categoria, { cambiar(f.copy(categoria = it.take(100))) }, enabled = !ocupado)
                    CampoFormulario("Stock mínimo", f.minimo, { cambiar(f.copy(minimo = it.filter(Char::isDigit).take(6))) }, keyboardType = KeyboardType.Number, enabled = !ocupado)
                } else SelectorSimple("Producto", catalogo.datos.orEmpty().filter { p -> p.activo && filas.none { it.clave != f.clave && it.producto == p.id } }.map { it.id to "${it.codigo} · ${it.nombre}" }, f.producto) { cambiar(f.copy(producto = it)) }
                CampoFormulario("Cantidad", f.cantidad, { cambiar(f.copy(cantidad = it.filter(Char::isDigit).take(6))) }, keyboardType = KeyboardType.Number, enabled = !ocupado)
                if (admin) CampoFormulario("Precio unitario CLP", f.precio, { cambiar(f.copy(precio = it.filter(Char::isDigit).take(10))) }, keyboardType = KeyboardType.Number, enabled = !ocupado)
                HorizontalDivider()
            } }
            BotonAccion("Añadir producto", outlined = true, enabled = !ocupado && filas.size < 50, onClick = { filas = filas + FilaPedidoServidor(secuencia++) })
            val destino = bodega ?: bodegas.singleOrNull()?.id
            val valido = destino != null && bodegas.any { it.id == destino } && motivo.trim().length >= 5 && (!admin || proveedor.trim().length >= 3) && filas.all { f ->
                (f.cantidad.toIntOrNull() ?: 0) in 1..100000 && (!admin || (f.precio.toLongOrNull() ?: 0L) > 0L) &&
                    (if (f.nuevo) admin && f.nombre.trim().length >= 3 && f.categoria.trim().length >= 2 && (f.minimo.toIntOrNull() ?: -1) in 0..100000 else catalogo.datos.orEmpty().any { it.id == f.producto && it.activo })
            }
            BotonAccion(if (admin) "Enviar a gerencia" else "Enviar a administración", cargando = ocupado, enabled = valido, onClick = {
                val datos = SolicitudAlta(sid, destino!!, if (admin) "ADMINISTRACION" else "BODEGA", motivo.trim(), proveedor.trim().takeIf { admin }, filas.map { f ->
                    LineaAlta(f.producto.takeUnless { f.nuevo }, if (f.nuevo) NuevoProductoAlta(f.nombre.trim(), f.categoria.trim(), f.minimo.toInt()) else null, f.cantidad.toInt(), f.precio.toLongOrNull().takeIf { admin })
                })
                enviar(datos) { filas = listOf(FilaPedidoServidor(secuencia++)); motivo = ""; proveedor = ""; mostrar = false }
            })
        }
    }
}

@Composable
private fun FormularioCotizacion(s: SolicitudServidor, fichas: List<ProductoSolicitudServidor>, ocupado: Boolean, cotizar: (CotizacionAlta) -> Unit) {
    var proveedor by remember { mutableStateOf("") }
    val precios = remember(s.id) { mutableStateMapOf<Long, String>() }
    CampoFormulario("Proveedor cotizado", proveedor, { proveedor = it.take(100) }, enabled = !ocupado)
    s.lineas.forEach { l -> key(l.id) {
        CampoFormulario("Precio CLP · ${fichas.firstOrNull { it.id == l.productoId }?.codigo ?: l.productoId}", precios[l.id].orEmpty(), { precios[l.id] = it.filter(Char::isDigit).take(10) }, keyboardType = KeyboardType.Number, enabled = !ocupado)
    } }
    BotonAccion("Enviar cotización a gerencia", cargando = ocupado, enabled = proveedor.trim().length >= 3 && s.lineas.all { (precios[it.id]?.toLongOrNull() ?: 0L) > 0L }, onClick = {
        cotizar(CotizacionAlta(proveedor.trim(), s.lineas.map { PrecioAlta(it.id, precios.getValue(it.id).toLong()) }))
    })
}

@Composable
private fun FormularioRecepcionServidor(s: SolicitudServidor, fichas: List<ProductoSolicitudServidor>, ocupado: Boolean, vincular: (Long, String) -> Unit, confirmar: (ConfirmacionAlta) -> Unit) {
    val cantidades = remember(s.id) { mutableStateMapOf<Long, String>() }
    val qrs = remember(s.id) { mutableStateMapOf<Long, String>() }
    var escanear by remember { mutableStateOf<Long?>(null) }
    var observacion by remember { mutableStateOf("") }
    escanear?.let { pid -> ModalEscaner("Escanear QR del producto", cerrar = { escanear = null }) { leido -> qrs[pid] = leido; escanear = null } }
    Text("Comprobación física", fontWeight = FontWeight.Bold)
    s.lineas.forEach { l -> key(l.id) {
        val p = fichas.firstOrNull { it.id == l.productoId }
        if (p?.pendienteCatalogo == true && p.qrVinculado.isNullOrBlank()) {
            CampoFormulario("QR de ${p.codigo}", qrs[p.id].orEmpty(), { qrs[p.id] = it.take(128) }, enabled = !ocupado)
            BotonAccion("Escanear producto nuevo", outlined = true, enabled = !ocupado, onClick = { escanear = p.id })
            BotonAccion("Vincular QR", cargando = ocupado, enabled = qrs[p.id].orEmpty().trim().length in 3..128, onClick = { vincular(p.id, qrs.getValue(p.id).trim()) })
        }
        CampoFormulario("Recibidas · ${p?.codigo ?: l.productoId} (máx. ${l.cantidad})", cantidades[l.id].orEmpty(), { cantidades[l.id] = it.filter(Char::isDigit).take(6) }, keyboardType = KeyboardType.Number, enabled = !ocupado)
    } }
    CampoFormulario("Observación de recepción", observacion, { observacion = it.take(300) }, enabled = !ocupado)
    val valido = s.lineas.all { l -> val n = cantidades[l.id]?.toIntOrNull(); val p = fichas.firstOrNull { it.id == l.productoId }; n != null && n in 0..l.cantidad && p != null && (n == 0 || !p.pendienteCatalogo || !p.qrVinculado.isNullOrBlank()) } && s.lineas.any { (cantidades[it.id]?.toIntOrNull() ?: 0) > 0 }
    BotonAccion("Confirmar recepción y actualizar stock", cargando = ocupado, enabled = valido, onClick = { confirmar(ConfirmacionAlta(s.lineas.map { LineaConfirmacion(it.id, cantidades.getValue(it.id).toInt()) }, observacion)) })
}
