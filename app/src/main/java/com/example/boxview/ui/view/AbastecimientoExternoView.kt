package com.example.boxview.ui.view

// Pantallas: Solicitudes y pedidos a proveedores externos.
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.*
import com.example.boxview.modelo.remote.RetrofitIndicadores
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.AbastecimientoExternoViewModel
import com.example.boxview.viewmodel.OperadorViewModel
import com.example.boxview.viewmodel.AdministradorViewModel

// estados de abastecimiento
private fun nombreEstadoExterno(estado: String) = when (estado) {
    "PENDIENTE_ADMIN" -> "Pendiente en administración"
    "EN_GERENCIA" -> "En revisión de gerencia"
    "APROBADA" -> "Aprobada"
    "RECHAZADA" -> "Rechazada"
    "ENTREGA_PROGRAMADA" -> "Entrega esperada"
    "RECIBIDA" -> "Recibida"
    "CON_DIFERENCIA" -> "Recepción con diferencia"
    else -> estado
}

// lineas y estado del pedido
// Componente visual de detalles externos.
@Composable
private fun DetallesExternos(
    pedido: SolicitudExterna,
    vm: AbastecimientoExternoViewModel,
    productos: List<Producto>,
    destino: String
) {
    // Datos observados por esta pantalla.
    val lineas by remember(pedido.id) { vm.lineas(pedido.id) }.collectAsState(initial = emptyList())
    val productosSolicitud by remember(pedido.id) { vm.productosDeSolicitud(pedido.id) }
        .collectAsState(initial = emptyList())
    Text("Solicitud #${pedido.id} · ${nombreEstadoExterno(pedido.estado)}", fontWeight = FontWeight.Bold)
    Text("Fecha: ${formatoFecha(pedido.fecha)}", style = MaterialTheme.typography.bodySmall)
    Text("Motivo: ${pedido.motivo}", style = MaterialTheme.typography.bodySmall)
    lineas.forEach { linea ->
        val producto = productosSolicitud.firstOrNull { it.id == linea.productoId }
            ?: productos.firstOrNull { it.id == linea.productoId }
        Text("${producto?.codigo ?: "#${linea.productoId}"} · ${producto?.nombre ?: "Producto"} · ${linea.cantidad} unidades")
        if (producto?.pendienteCatalogo == true)
            Text(
                "Producto nuevo · Fuera del catálogo hasta confirmar recepción física y vincular QR",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodySmall
            )
    }
    if (pedido.observacion.isNotBlank()) Text("Observación: ${pedido.observacion}", style = MaterialTheme.typography.bodySmall)
    val cajaId = pedido.entregaCajaId
    if (cajaId != null) {
        val caja by remember(cajaId) { vm.entrega(cajaId) }.collectAsState(initial = null)
        val estadoEntrega = when (caja?.estado) {
            "EN_TRANSITO" -> "En tránsito hacia bodega"
            "EN_REVISION" -> "Llegó a bodega · por comprobar"
            "RECIBIDA" -> "Recibida y comprobada"
            "CON_DIFERENCIA" -> "Recibida con diferencia"
            "ESPERADA" -> "Pendiente de despacho"
            else -> caja?.estado ?: "Pendiente"
        }
        Text("Entrega: ${caja?.codigo ?: "#$cajaId"} · $estadoEntrega", fontWeight = FontWeight.SemiBold)
        val detalleEntrega by remember(cajaId) { vm.detallesCaja(cajaId) }.collectAsState(initial = emptyList())
        if (caja != null && detalleEntrega.isNotEmpty()) {
            EtiquetaCajaDescargable(
                caja!!,
                detalleEntrega,
                (productos + productosSolicitud).distinctBy { it.id },
                destino = destino
            )
        }
    }
}

// Solo se utiliza desde las pantallas de Administración y Gerencia, nunca en Bodega.
// Componente visual de cotizacion visible.
@Composable
private fun CotizacionVisible(pedido: SolicitudExterna, vm: AbastecimientoExternoViewModel) {
    // Datos observados por esta pantalla.
    val lineas by remember(pedido.id) { vm.lineas(pedido.id) }.collectAsState(initial = emptyList())
    if (pedido.proveedorCotizado.isBlank()) {
        if (pedido.estado != "PENDIENTE_ADMIN") Text(
            "Solicitud histórica sin cotización registrada",
            style = MaterialTheme.typography.bodySmall
        )
        return
    }
    val etiquetaProveedor = if (pedido.estado in setOf("APROBADA", "ENTREGA_PROGRAMADA", "RECIBIDA", "CON_DIFERENCIA")) {
        "Proveedor aprobado"
    } else {
        "Proveedor cotizado"
    }
    Text("$etiquetaProveedor: ${pedido.proveedorCotizado}", fontWeight = FontWeight.SemiBold)
    val cambio = pedido.tipoCambioClp
    if (cambio != null) Text("Tipo de cambio utilizado: ${cambio.stripTrailingZeros().toPlainString()} CLP por ${pedido.moneda}")
    lineas.forEach { linea ->
        linea.precioUnitarioMoneda?.let { Text("${linea.cantidad} uds. × ${it.toPlainString()} ${pedido.moneda}") }
        Text(
            "${linea.cantidad} uds. × ${linea.precioUnitarioCotizado?.let { "$${it} CLP" } ?: "Sin valor"}",
            style = MaterialTheme.typography.bodySmall
        )
    }
    if (lineas.isNotEmpty() && lineas.all { (it.precioUnitarioCotizado ?: 0L) > 0 }) {
        Text(
            "Total solicitado: $${lineas.sumOf { it.cantidad.toLong() * (it.precioUnitarioCotizado ?: 0) }} CLP",
            fontWeight = FontWeight.Bold
        )
    }
}

private data class LineaFormularioExterno(
    val clave: Int,
    val producto: Long? = null,
    val cantidad: String = ""
)

// Muestra la pantalla de solicitudes externas jefe.
@Composable
fun PantallaSolicitudesExternasJefe(base: OperadorViewModel, vm: AbastecimientoExternoViewModel) {
    val bodega = base.bodegaActiva ?: return
    val user = base.sesion ?: return
    // Datos observados por esta pantalla.
    val productos by remember(bodega.sucursalId) { vm.productosSucursal(bodega.sucursalId) }
        .collectAsState(initial = emptyList())
    val pedidos by remember(bodega.id) { vm.solicitudesBodega(bodega.id) }.collectAsState(initial = emptyList())
    val pendientes by remember(bodega.id) { vm.pendientesDeBodega(bodega.id) }
        .collectAsState(initial = emptyList())
    var motivo by remember(bodega.id) { mutableStateOf("") }
    var filas by remember(bodega.id) { mutableStateOf(listOf(LineaFormularioExterno(0))) }
    var secuencia by remember(bodega.id) { mutableIntStateOf(1) }
    var procesando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    var nuevoSeleccionado by remember(bodega.id) { mutableStateOf<Long?>(null) }
    var qrNuevo by remember(nuevoSeleccionado) { mutableStateOf("") }
    var camaraNuevo by remember { mutableStateOf(false) }
    if (camaraNuevo) ModalEscaner("Escanear etiqueta de producto nuevo", cerrar = { camaraNuevo = false }) { valor ->
        camaraNuevo = false
        qrNuevo = valor.trim()
    }
    ColumnaOperador {
        TituloSeccion("BODEGA", "Abastecimiento externo", "Solicitudes de mercadería para ${bodega.nombre}")
        TarjetaPanel {
            Text("Nueva solicitud", fontWeight = FontWeight.Bold)
            CampoFormulario("Motivo de reposición", motivo, { motivo = it.take(300) })
            filas.forEachIndexed { indice, fila ->
                key(fila.clave) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Producto ${indice + 1}", fontWeight = FontWeight.SemiBold)
                            if (filas.size > 1) TextButton(onClick = { filas = filas.filterNot { it.clave == fila.clave } }) { Text("Quitar") }
                        }
                        SelectorSimple(
                            "Producto",
                            productos.filter { p -> filas.none { it.clave != fila.clave && it.producto == p.id } }
                            .map { it.id to "${it.codigo} · ${it.nombre}" },
                            fila.producto
                        ) { nuevo ->
                            filas = filas.map { if (it.clave == fila.clave) it.copy(producto = nuevo) else it }
                        }
                        CampoFormulario(
                            "Cantidad",
                            fila.cantidad,
                            { valor ->
                            filas = filas.map { if (it.clave == fila.clave) it.copy(cantidad = valor.filter(Char::isDigit).take(6)) else it }
                        },
                            keyboardType = KeyboardType.Number
                        )
                    }
                    HorizontalDivider()
                }
            }
            BotonAccion(
                "Añadir producto",
                outlined = true,
                enabled = filas.size < productos.size && filas.size < 50,
                onClick = { filas = filas + LineaFormularioExterno(secuencia++ ) }
            )
            val lista = filas.mapNotNull { f -> if (f.producto != null && (f.cantidad.toIntOrNull() ?: 0) > 0)
                AbastecimientoExternoViewModel.LineaPedido(f.producto, f.cantidad.toInt()) else null }
            BotonAccion(
                "Enviar a administración",
                enabled = !procesando && motivo.trim().length >= 5 &&
                filas.isNotEmpty() && lista.size == filas.size && lista.distinctBy { it.productoId }.size == lista.size,
                onClick = {
                    procesando = true
                    vm.solicitar(user, bodega, motivo, lista) { ok, msg ->
                        procesando = false;
                        mensaje = msg
                        if (ok) {
                            motivo = "";
                            filas = listOf(LineaFormularioExterno(0));
                            secuencia = 1
                        }
                    }
                }
            )
        }
        if (mensaje.isNotBlank()) Text(mensaje)
        if (pendientes.isNotEmpty()) TarjetaPanel {
            Text("PRODUCTOS NUEVOS · entregas esperadas", fontWeight = FontWeight.Bold)
            pendientes.forEach { p ->
                Text("${p.codigo} · ${p.nombre} · ${p.categoria}", fontWeight = FontWeight.SemiBold)
                Text(
                    if (p.qrVinculado.isNullOrBlank())
                    "QR pendiente · registra primero la llegada en Ingresos pendientes"
                    else "QR vinculado · al confirmar la recepción se activará el producto",
                    style = MaterialTheme.typography.bodySmall
                )
                if (p.qrVinculado.isNullOrBlank()) {
                    TextButton(onClick = {
                        nuevoSeleccionado = p.id;
                        qrNuevo = ""
                    }) {
                        Text(if (nuevoSeleccionado == p.id) "Seleccionado" else "Vincular QR de este producto")
                    }
                }
                HorizontalDivider()
            }
            val elegido = pendientes.firstOrNull { it.id == nuevoSeleccionado }
            if (elegido != null && elegido.qrVinculado.isNullOrBlank()) {
                Text("Etiqueta de ${elegido.codigo}", fontWeight = FontWeight.Bold)
                CampoFormulario("QR leído", qrNuevo, { qrNuevo = it.take(160) }, enabled = !procesando)
                BotonAccion("Escanear QR físico", outlined = true, enabled = !procesando,
                    onClick = { camaraNuevo = true })
                BotonAccion(
                    "Vincular QR leído",
                    enabled = !procesando && qrNuevo.trim().length in 3..160,
                    onClick = {
                        procesando = true
                        vm.vincularQrNuevoEnEntrega(user, bodega, elegido.id, qrNuevo) { ok, msg ->
                            procesando = false;
                            mensaje = msg
                            if (ok) {
                                nuevoSeleccionado = null;
                                qrNuevo = ""
                            }
                        }
                    }
                )
                Text(
                    "Si este QR ya identifica otro producto, la vinculación será rechazada.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Text("Solicitudes registradas", fontWeight = FontWeight.Bold)
        if (pedidos.isEmpty()) Text("No existen solicitudes de abastecimiento")
        pedidos.forEach { pedido -> TarjetaPanel { DetallesExternos(pedido, vm, productos, bodega.nombre) } }
    }
}

// Muestra la pantalla de abastecimiento admin.
@Composable
fun PantallaAbastecimientoAdmin(
    base: OperadorViewModel,
    admin: AdministradorViewModel,
    vm: AbastecimientoExternoViewModel
) {
    val user = base.sesion ?: return
    val sid = admin.sucursalActiva?.id ?: return
    // Datos observados por esta pantalla.
    val pedidos by remember(sid) { vm.solicitudesSucursal(sid) }.collectAsState(initial = emptyList())
    val productos by remember(sid) { vm.productosSucursal(sid) }.collectAsState(initial = emptyList())
    val bodegas by remember(sid) { admin.bodegas(sid) }.collectAsState(initial = emptyList())
    var mensaje by remember { mutableStateOf("") }
    var procesando by remember { mutableStateOf(false) }
    var observacion by remember { mutableStateOf(mapOf<Long, String>()) }
    var proveedorCotizado by remember { mutableStateOf(mapOf<Long, String>()) }
    var preciosCotizados by remember { mutableStateOf(mapOf<Pair<Long, Long>, String>()) }
    var operadoresElegidos by remember { mutableStateOf(mapOf<Long, Long?>()) }
    var fichaPendienteEditar by remember(sid) { mutableStateOf<Pair<Long, Producto>?>(null) }
    var nombreEdicion by remember(sid) { mutableStateOf("") }
    var categoriaEdicion by remember(sid) { mutableStateOf("") }
    var minimoEdicion by remember(sid) { mutableStateOf("5") }
    var bodegaNuevaSolicitud by remember(sid) { mutableStateOf<Long?>(null) }
    var esProductoNuevo by remember(sid) { mutableStateOf(false) }
    var productoExistente by remember(sid) { mutableStateOf<Long?>(null) }
    var nombreNuevo by remember(sid) { mutableStateOf("") }
    var categoriaNueva by remember(sid) { mutableStateOf("") }
    var minimoNuevo by remember(sid) { mutableStateOf("5") }
    var cantidadNueva by remember(sid) { mutableStateOf("") }
    var motivoNueva by remember(sid) { mutableStateOf("") }
    var proveedorNueva by remember(sid) { mutableStateOf("") }
    var precioUnitarioNuevo by remember(sid) { mutableStateOf("") }
    var monedaNueva by remember(sid) { mutableStateOf("CLP") }
    var cambioNuevo by remember(sid) { mutableStateOf<BigDecimal?>(null) }
    fichaPendienteEditar?.let { (solicitudId, producto) ->
        AlertDialog(
            onDismissRequest = { if (!procesando) fichaPendienteEditar = null },
            title = { Text("Editar ${producto.codigo} antes de cotizar") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "El código ROP se conserva; todavía no hay QR ni stock asociado.",
                    style = MaterialTheme.typography.bodySmall
                )
                CampoFormulario("Nombre", nombreEdicion, { nombreEdicion = it.take(80) })
                CampoFormulario("Categoría", categoriaEdicion, { categoriaEdicion = it.take(40) })
                CampoFormulario(
                    "Mínimo",
                    minimoEdicion,
                    { minimoEdicion = it.filter(Char::isDigit).take(6) },
                    keyboardType = KeyboardType.Number
                )
            } },
            confirmButton = { TextButton(
                enabled = !procesando && nombreEdicion.trim().length >= 3 &&
                categoriaEdicion.trim().length >= 2 && minimoEdicion.toIntOrNull()?.let { it in 0..100000 } == true,
                onClick = {
                    procesando = true
                    vm.editarProductoPendienteAdmin(
                        user,
                        sid,
                        solicitudId,
                        producto.id,
                        nombreEdicion,
                        categoriaEdicion,
                        minimoEdicion.toInt()
                    ) { ok, msg ->
                            procesando = false;
                            mensaje = msg
                            if (ok) fichaPendienteEditar = null
                        }
                }
            ) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { fichaPendienteEditar = null },
                enabled = !procesando) { Text("Cancelar") } }
        )
    }
    ColumnaOperador {
        TituloSeccion("ADMINISTRACIÓN", "Abastecimiento", "Solicitudes de la sucursal")
        TarjetaPanel {
            Text("Solicitar y cotizar para Gerencia", fontWeight = FontWeight.Bold)
            Text(
                "Esta solicitud iniciada por Administración se cotiza aquí y se envía directamente a Gerencia. " +
                "Las solicitudes iniciadas por Bodega siguen llegando abajo para su cotización. " +
                "Un producto nuevo NO entra al catálogo hasta que bodega vincule su QR y confirme la recepción.",
                style = MaterialTheme.typography.bodySmall
            )
            SelectorSimple("Bodega receptora", bodegas.map { it.id to it.nombre }, bodegaNuevaSolicitud) {
                bodegaNuevaSolicitud = it
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !esProductoNuevo, onClick = { esProductoNuevo = false },
                    label = { Text("Existente") })
                FilterChip(
                    selected = esProductoNuevo,
                    onClick = { esProductoNuevo = true },
                    label = { Text("Nuevo producto") }
                )
            }
            if (esProductoNuevo) {
                CampoFormulario(
                    "Nombre del nuevo producto",
                    nombreNuevo,
                    { nombreNuevo = it.take(80) },
                    enabled = !procesando
                )
                CampoFormulario("Categoría", categoriaNueva, { categoriaNueva = it.take(40) },
                    enabled = !procesando)
                CampoFormulario(
                    "Stock mínimo de referencia",
                    minimoNuevo,
                    { minimoNuevo = it.filter(Char::isDigit).take(6) },
                    keyboardType = KeyboardType.Number,
                    enabled = !procesando
                )
                Text(
                    "BoxView reservará el siguiente código ROP al enviar la solicitud. " +
                    "No se crea stock ni se publica todavía el producto.",
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                SelectorSimple(
                    "Producto existente",
                    productos.map { it.id to "${it.codigo} · ${it.nombre}" },
                    productoExistente
                ) { productoExistente = it }
            }
            CampoFormulario(
                "Unidades a solicitar",
                cantidadNueva,
                { cantidadNueva = it.filter(Char::isDigit).take(6) },
                keyboardType = KeyboardType.Number,
                enabled = !procesando
            )
            CampoFormulario("Motivo de la compra", motivoNueva, { motivoNueva = it.take(300) },
                enabled = !procesando)
            CampoFormulario("Proveedor cotizado", proveedorNueva,
                { proveedorNueva = it.take(100) }, enabled = !procesando)
            MonedaCotizacion(
                monedaNueva,
                cambioNuevo,
                !procesando,
                {
                    monedaNueva = it;
                    cambioNuevo = null;
                    precioUnitarioNuevo = ""
                },
                { cambioNuevo = it }
            )
            CampoFormulario(
                "Precio unitario cotizado ($monedaNueva)",
                precioUnitarioNuevo,
                { precioUnitarioNuevo = textoImporte(it, monedaNueva) },
                keyboardType = if (monedaNueva == "CLP") KeyboardType.Number else KeyboardType.Decimal,
                enabled = !procesando
            )
            val unidades = cantidadNueva.toIntOrNull()
            val valorMoneda = leerImporte(precioUnitarioNuevo, monedaNueva)
            val precio = enPesos(valorMoneda, monedaNueva, cambioNuevo)
            val cantidadesValidas = unidades != null && unidades in 1..100000
            val precioValido = precio != null && precio in 1..1_000_000_000L &&
                unidades != null && unidades.toLong() * precio <= 1_000_000_000_000L
            val minimoValido = minimoNuevo.toIntOrNull()?.let { it in 0..100000 } == true
            if (cantidadesValidas && precioValido) {
                Text("Total cotizado: $${unidades!!.toLong() * precio!!} CLP",
                    fontWeight = FontWeight.SemiBold)
            }
            BotonAccion(
                "Enviar solicitud cotizada a Gerencia",
                enabled = !procesando &&
                bodegaNuevaSolicitud != null && cantidadesValidas && precioValido &&
                proveedorNueva.trim().length in 3..100 && motivoNueva.trim().length in 5..300 &&
                (if (esProductoNuevo) nombreNuevo.trim().length >= 3 &&
                    categoriaNueva.trim().length >= 2 && minimoValido else productoExistente != null),
                onClick = {
                    procesando = true
                    vm.solicitarDesdeAdmin(
                        user,
                        sid,
                        bodegaNuevaSolicitud!!,
                        if (esProductoNuevo) null else productoExistente,
                        if (esProductoNuevo) AbastecimientoExternoViewModel.NuevoProductoSolicitado(
                            nombreNuevo,
                            categoriaNueva,
                            minimoNuevo.toInt()
                        ) else null,
                        cantidadNueva.toInt(),
                        motivoNueva,
                        proveedorNueva,
                        precio.takeIf { monedaNueva == "CLP" },
                        monedaNueva,
                        cambioNuevo,
                        valorMoneda.takeIf { monedaNueva != "CLP" }
                    ) { ok, msg ->
                        procesando = false;
                            mensaje = msg
                            if (ok) {
                                nombreNuevo = "";
                                categoriaNueva = "";
                                minimoNuevo = "5"
                                cantidadNueva = "";
                                motivoNueva = "";
                                productoExistente = null
                                proveedorNueva = "";
                                precioUnitarioNuevo = ""
                            }
                        }
                }
            )
        }
        if (mensaje.isNotBlank()) Text(mensaje)
        if (pedidos.isEmpty()) Text("No hay solicitudes registradas")
        pedidos.forEach { pedido ->
            key(pedido.id) {
                val bodega = bodegas.firstOrNull { it.id == pedido.bodegaId }
                val operadores by remember(pedido.bodegaId) { vm.operadores(pedido.bodegaId) }.collectAsState(initial = emptyList())
                TarjetaPanel {
                    Text("Bodega: ${bodega?.nombre ?: "#${pedido.bodegaId}"}", fontWeight = FontWeight.SemiBold)
                    DetallesExternos(pedido, vm, productos, bodega?.nombre ?: "Bodega #${pedido.bodegaId}")
                    if (pedido.estado != "PENDIENTE_ADMIN") CotizacionVisible(pedido, vm)
                    if (pedido.estado == "PENDIENTE_ADMIN") {
                        val lineasCotizar by remember(pedido.id) { vm.lineas(pedido.id) }.collectAsState(initial = emptyList())
                        val productosCotizar by remember(pedido.id) { vm.productosDeSolicitud(pedido.id) }
                            .collectAsState(initial = emptyList())
                        productosCotizar.filter { it.pendienteCatalogo }.forEach { p ->
                            TextButton(onClick = {
                                fichaPendienteEditar = pedido.id to p
                                nombreEdicion = p.nombre; categoriaEdicion = p.categoria
                                minimoEdicion = p.minimo.toString()
                            }) { Text("Corregir nombre/categoría de ${p.codigo}") }
                        }
                        Text("Cotización de Administración (sin acceso desde Bodega)", fontWeight = FontWeight.Bold)
                        CampoFormulario(
                            "Proveedor cotizado",
                            proveedorCotizado[pedido.id] ?: "",
                            { proveedorCotizado = proveedorCotizado + (pedido.id to it.take(100)) }
                        )
                        var moneda by remember(pedido.id) { mutableStateOf("CLP") }
                        var cambio by remember(pedido.id) { mutableStateOf<BigDecimal?>(null) }
                        MonedaCotizacion(
                            moneda,
                            cambio,
                            !procesando,
                            {
                                moneda = it
                            cambio = null
                            preciosCotizados = preciosCotizados.filterKeys { clave -> clave.first != pedido.id }
                        },
                            { cambio = it }
                        )
                        lineasCotizar.forEach { linea ->
                            val nombre = productosCotizar.firstOrNull { it.id == linea.productoId }?.nombre ?: "Producto"
                            CampoFormulario(
                                "$nombre · $moneda por unidad",
                                preciosCotizados[pedido.id to linea.productoId] ?: "",
                                { valor ->
                                    preciosCotizados = preciosCotizados +
                                        ((pedido.id to linea.productoId) to textoImporte(valor, moneda))
                                },
                                keyboardType = if (moneda == "CLP") KeyboardType.Number else KeyboardType.Decimal
                            )
                        }
                        val importes = lineasCotizar.mapNotNull { linea ->
                            val entrada = preciosCotizados[pedido.id to linea.productoId].orEmpty()
                            leerImporte(entrada, moneda)?.let { linea.productoId to it }
                        }.toMap()
                        val costos = importes.mapNotNull { (pid, importe) ->
                            enPesos(importe, moneda, cambio)?.let { pid to it }
                        }.toMap()
                        val totalClp = if (costos.size == lineasCotizar.size) {
                            lineasCotizar.sumOf { it.cantidad.toLong() * costos.getValue(it.productoId) }
                        } else 0L
                        if (totalClp > 0) Text("Total cotizado: $$totalClp CLP")
                        CampoFormulario(
                            "Observación (opcional)",
                            observacion[pedido.id] ?: "",
                            { observacion = observacion + (pedido.id to it.take(300)) }
                        )
                        BotonAccion(
                            "Enviar cotización a gerencia",
                            enabled = !procesando && lineasCotizar.isNotEmpty() &&
                            (proveedorCotizado[pedido.id]?.trim()?.length ?: 0) >= 3 &&
                            totalClp in 1..1_000_000_000_000L && costos.values.all { it in 1..1_000_000_000L },
                            onClick = {
                                procesando = true
                            vm.enviar(
                                user,
                                sid,
                                pedido.id,
                                observacion[pedido.id] ?: "",
                                proveedorCotizado[pedido.id] ?: "",
                                if (moneda == "CLP") costos else emptyMap(),
                                moneda,
                                cambio,
                                importes.takeIf { moneda != "CLP" }
                            ) { _, msg ->
                                procesando = false;
                                    mensaje = msg
                            }
                        }
                        )
                    }
                    if (pedido.estado == "APROBADA") {
                        Text("Aprobada por gerencia · registrar entrega esperada", fontWeight = FontWeight.SemiBold)
                        SelectorSimple(
                            "Operador que recibirá",
                            operadores.map { it.id to it.nombre },
                            operadoresElegidos[pedido.id]
                        ) { uid -> operadoresElegidos = operadoresElegidos + (pedido.id to uid) }
                        BotonAccion(
                            "Programar recepción",
                            enabled = !procesando &&
                                pedido.proveedorCotizado.isNotBlank() &&
                                operadoresElegidos[pedido.id] != null,
                            onClick = {
                                procesando = true
                                vm.programar(
                                    user,
                                    sid,
                                    pedido.id,
                                    operadoresElegidos.getValue(pedido.id)!!
                                ) { _, msg ->
                                    procesando = false
                                    mensaje = msg
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// Muestra la pantalla de solicitudes gerencia.
@Composable
fun PantallaSolicitudesGerencia(base: OperadorViewModel, vm: AbastecimientoExternoViewModel) {
    val user = base.sesion ?: return
    // Datos observados por esta pantalla.
    val pedidos by remember { vm.solicitudesGerencia() }.collectAsState(initial = emptyList())
    val productos by remember { vm.productos() }.collectAsState(initial = emptyList())
    val bodegas by remember { vm.bodegas() }.collectAsState(initial = emptyList())
    val sucursales by remember { vm.sucursales() }.collectAsState(initial = emptyList())
    var mensajes by remember { mutableStateOf("") }
    var procesando by remember { mutableStateOf(false) }
    var motivos by remember { mutableStateOf(mapOf<Long, String>()) }
    ColumnaOperador {
        TituloSeccion("GERENCIA", "Solicitudes de abastecimiento", "Aprobación de productos y cantidades por sucursal")
        if (mensajes.isNotBlank()) Text(mensajes)
        if (pedidos.isEmpty()) Text("No existen solicitudes")
        pedidos.sortedWith(compareBy<SolicitudExterna> { it.estado != "EN_GERENCIA" }.thenByDescending { it.fecha }).forEach { pedido ->
            TarjetaPanel {
                Text(
                    "${sucursales.firstOrNull { it.id == pedido.sucursalId }?.nombre ?: "Sucursal #${pedido.sucursalId}"} · " +
                     (bodegas.firstOrNull { it.id == pedido.bodegaId }?.nombre ?: "Bodega #${pedido.bodegaId}"),
                    fontWeight = FontWeight.SemiBold
                )
                DetallesExternos(
                    pedido,
                    vm,
                    productos,
                    bodegas.firstOrNull { it.id == pedido.bodegaId }?.nombre ?: "Bodega #${pedido.bodegaId}"
                )
                CotizacionVisible(pedido, vm)
                if (pedido.estado == "EN_GERENCIA") {
                    CampoFormulario(
                        "Observación o motivo de rechazo",
                        motivos[pedido.id] ?: "",
                        { valor ->
                        motivos = motivos + (pedido.id to valor.take(300))
                    }
                    )
                    BotonAccion(
                        "Aprobar solicitud",
                        enabled = !procesando,
                        onClick = {
                            procesando = true
                        vm.decidir(user, pedido.id, true, motivos[pedido.id] ?: "") { _, msg ->
                            procesando = false;
                            mensajes = msg
                        }
                    }
                    )
                    BotonAccion(
                        "Rechazar solicitud",
                        outlined = true,
                        enabled = !procesando && (motivos[pedido.id]?.trim()?.length ?: 0) >= 5,
                        onClick = {
                            procesando = true
                            vm.decidir(user, pedido.id, false, motivos[pedido.id] ?: "") { _, msg ->
                                procesando = false;
                                mensajes = msg
                            }
                        }
                    )
                }
            }
        }
    }
}

private fun textoImporte(texto: String, moneda: String): String =
    if (moneda == "CLP") texto.filter(Char::isDigit).take(10)
    else texto.filter { it.isDigit() || it == '.' || it == ',' }.take(12)

private fun leerImporte(texto: String, moneda: String): BigDecimal? =
    texto.replace(',', '.').toBigDecimalOrNull()?.takeIf {
        it.signum() > 0 && it.scale() <= (if (moneda == "CLP") 0 else 2)
    }

private fun enPesos(importe: BigDecimal?, moneda: String, cambio: BigDecimal?): Long? {
    val tasa = if (moneda == "CLP") BigDecimal.ONE else cambio ?: return null
    return runCatching { importe?.multiply(tasa)?.setScale(0, RoundingMode.HALF_UP)?.longValueExact() }.getOrNull()
}

@Composable
private fun MonedaCotizacion(
    moneda: String,
    cambio: BigDecimal?,
    habilitado: Boolean,
    elegir: (String) -> Unit,
    alConsultar: (BigDecimal?) -> Unit
) {
    var consultando by remember { mutableStateOf(false) }
    var mensaje by remember(moneda) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("CLP", "USD", "EUR").forEach { opcion ->
            FilterChip(
                selected = moneda == opcion,
                enabled = habilitado && !consultando,
                onClick = { elegir(opcion) },
                label = { Text(opcion) }
            )
        }
    }
    if (moneda != "CLP") {
        BotonAccion(
            if (consultando) "Consultando…" else "Consultar tipo de cambio",
            outlined = true,
            enabled = habilitado && !consultando,
            onClick = {
                consultando = true
                mensaje = ""
                alConsultar(null)
                scope.launch {
                    try {
                        val dato = RetrofitIndicadores.consultarTipoCambio(moneda)
                        alConsultar(dato.valor)
                        mensaje = "Frankfurter · Fecha: ${dato.fecha}"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: java.io.IOException) {
                        mensaje = "No se pudo conectar. Comprueba tu conexión a internet y vuelve a intentar."
                    } catch (e: retrofit2.HttpException) {
                        mensaje = "El servicio de monedas no está disponible. Inténtalo nuevamente."
                    } catch (e: Exception) {
                        mensaje = "No se recibió un tipo de cambio válido. Inténtalo nuevamente."
                    } finally {
                        consultando = false
                    }
                }
            }
        )
        cambio?.let { Text("1 $moneda = ${it.toPlainString()} CLP") }
        if (mensaje.isNotBlank()) Text(mensaje, style = MaterialTheme.typography.bodySmall)
    }
}
