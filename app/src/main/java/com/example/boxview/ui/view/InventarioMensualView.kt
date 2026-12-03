package com.example.boxview.ui.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.Producto
import com.example.boxview.modelo.Usuario
import com.example.boxview.modelo.mesInventarioActual
import com.example.boxview.modelo.remote.*
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.InventarioMensualViewModel
import com.example.boxview.viewmodel.coincideQrVinculado
import com.example.boxview.viewmodel.OperadorViewModel

@Composable
fun PantallaInventarioMensual(base: OperadorViewModel, conteos: InventarioMensualViewModel) {
    val bodega = base.bodegaActiva ?: return
    InventarioMensual("BODEGA", bodega.id, bodega.sucursalId, bodega.nombre, conteos)
}

@Composable
internal fun InventarioMensual(
    tipo: String,
    id: Long,
    sid: Long,
    nombre: String,
    vm: InventarioMensualViewModel,
    jefatura: Boolean = false,
    personal: List<Usuario> = emptyList()
) {
    val campanias by remember(tipo, id) { vm.campanias(tipo, id) }.collectAsState(initial = emptyList())
    val productos by remember(sid) { vm.productos(sid) }.collectAsState(initial = emptyList())
    var mes by remember(id) { mutableStateOf(mesInventarioActual()) }
    var mensaje by remember(id) { mutableStateOf("") }
    var ocupado by remember(id) { mutableStateOf(false) }
    var cancelar by remember(id) { mutableStateOf<Long?>(null) }
    var confirmarCierre by remember(id) { mutableStateOf<Pair<Long, List<Long>>?>(null) }
    var agrupados by remember(id) { mutableStateOf<Set<Long>>(emptySet()) }
    var asignadoGrupo by remember(id) { mutableStateOf<Long?>(null) }
    val activa = campanias.firstOrNull { it.estado == "ABIERTA" }
    val respuesta: (Boolean, String) -> Unit = { _, texto ->
        mensaje = texto
        ocupado = false
    }

    ColumnaOperador {
        TituloSeccion(if (jefatura) "JEFATURA" else "INVENTARIO", "Inventario mensual", nombre)
        if (mensaje.isNotBlank()) Text(mensaje)
        if (jefatura && activa == null) TarjetaPanel {
            CampoFormulario("Mes del inventario (AAAA-MM)", mes, { mes = it.take(60) }, enabled = !ocupado)
            val mesNormalizado = vm.normalizarMes(mes)
            BotonAccion(
                "Abrir inventario",
                enabled = !ocupado && mesNormalizado.isNotBlank(),
                onClick = {
                    ocupado = true
                vm.abrir(tipo, id, mesNormalizado, respuesta)
            }
            )
        }
        if (activa != null) {
            Text(activa.mes, fontWeight = FontWeight.Bold)
            if (jefatura && activa.zonas.none { it.estado == "CONTADA" }) {
                BotonAccion("Cancelar inventario", outlined = true, enabled = !ocupado,
                    onClick = { cancelar = activa.id })
            }
            if (activa.zonas.isEmpty()) Text("No tienes ubicaciones asignadas a este inventario.")
            val seleccion = activa.zonas.filter { it.posicionId in agrupados }
            if (jefatura && seleccion.isNotEmpty()) TarjetaPanel {
                Text("${seleccion.size} estantes seleccionados")
                if (seleccion.all { it.estado == "PENDIENTE" }) {
                    SelectorSimple("Asignar grupo a", personal.map { it.id to it.nombre }, asignadoGrupo) {
                        asignadoGrupo = it
                    }
                    BotonAccion(
                        "Asignar grupo",
                        enabled = asignadoGrupo != null && !ocupado,
                        onClick = {
                            ocupado = true
                        vm.actualizar(
                            activa.id,
                            ActualizacionCampaniaRequest(
                                "EN_CURSO",
                                operadorId = asignadoGrupo,
                                posiciones = seleccion.map { it.posicionId }
                            )
                        ) { ok, texto ->
                            if (ok) agrupados = emptySet()
                            respuesta(ok, texto)
                        }
                    }
                    )
                } else if (seleccion.all { it.estado == "ENTREGADA" }) {
                    BotonAccion(
                        "Cerrar grupo",
                        enabled = !ocupado,
                        onClick = {
                        confirmarCierre = activa.id to seleccion.map { it.posicionId }
                    }
                    )
                } else {
                    Text("Selecciona solo estantes pendientes para asignar, o entregados para cerrar.")
                }
            }
            activa.zonas.sortedBy { it.ruta }.forEach { zona ->
                key(activa.id, zona.posicionId) {
                    TarjetaPanel {
                        Text(zona.ruta, fontWeight = FontWeight.SemiBold)
                        Text(nombreZonaMensual(zona.estado))
                        if (jefatura && zona.estado in setOf("PENDIENTE", "ENTREGADA")) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Checkbox(
                                    checked = zona.posicionId in agrupados,
                                    enabled = !ocupado,
                                    onCheckedChange = { marcar ->
                                        agrupados = if (marcar) agrupados + zona.posicionId else agrupados - zona.posicionId
                                    }
                                )
                                Text("Incluir en grupo")
                            }
                        }
                        val lineas = activa.detalles.filter { it.posicionId == zona.posicionId }
                        if (jefatura) {
                            var elegido by remember { mutableStateOf<Long?>(null) }
                            if (zona.estado == "PENDIENTE") {
                                SelectorSimple("Asignar a", personal.map { it.id to it.nombre }, elegido) { elegido = it }
                                BotonAccion(
                                    "Asignar estante",
                                    enabled = elegido != null && !ocupado,
                                    onClick = {
                                        ocupado = true
                                    vm.actualizar(activa.id, ActualizacionCampaniaRequest("EN_CURSO", zona.posicionId, elegido), respuesta)
                                }
                                )
                            } else zona.asignadoA?.let { uid -> personal.firstOrNull { it.id == uid }?.let { Text(it.nombre) } }
                            if (zona.estado == "ENTREGADA") {
                                lineas.forEach { Text("${it.codigo} · ${it.producto}: ${it.cantidadSistema} en sistema, ${it.cantidadContada ?: 0} contadas") }
                                if (lineas.isEmpty()) Text("Estante verificado sin productos.")
                                BotonAccion(
                                    "Cerrar conteo",
                                    enabled = !ocupado,
                                    onClick = { confirmarCierre = activa.id to listOf(zona.posicionId) }
                                )
                            }
                            if (zona.estado in setOf("EN_CURSO", "ENTREGADA")) {
                                BotonAccion(
                                    if (zona.estado == "ENTREGADA") "Solicitar reconteo" else "Retirar asignación",
                                    outlined = true,
                                    enabled = !ocupado,
                                    onClick = {
                                        ocupado = true
                                        vm.actualizar(activa.id, ActualizacionCampaniaRequest("PENDIENTE", zona.posicionId), respuesta)
                                    }
                                )
                            }
                        } else if (zona.estado == "EN_CURSO") {
                            ConteoEstante(activa, zona, lineas, productos, ocupado, vm) { datos ->
                                ocupado = true
                                vm.actualizar(activa.id, datos, respuesta)
                            }
                        }
                    }
                }
            }
        } else if (!jefatura) Text("No hay un inventario abierto.")
        val finalizados = campanias.filter { it.estado == "FINALIZADA" && (jefatura || it.zonas.isNotEmpty()) }
        if (finalizados.isNotEmpty()) Text("Inventarios finalizados", fontWeight = FontWeight.Bold)
        finalizados.forEach { c ->
            TarjetaPanel {
                Text(c.mes, fontWeight = FontWeight.SemiBold)
                Text("${c.zonas.count { it.estado == "CONTADA" }} ubicaciones contadas")
                if (jefatura) {
                    var detalle by remember(c.id) { mutableStateOf(false) }
                    TextButton(onClick = { detalle = !detalle }) { Text(if (detalle) "Ocultar conteos" else "Ver conteos") }
                    if (detalle) c.detalles.forEach {
                        Text("${it.codigo} · ${it.producto} · ${it.cantidadSistema} → ${it.cantidadContada ?: 0}" +
                            if (it.ajusteAplicado) " · Ajustado" else "")
                    }
                }
            }
        }
    }

    cancelar?.let { campania ->
        AlertDialog(
            onDismissRequest = { cancelar = null },
            title = { Text("Cancelar inventario") },
            text = { Text("Se eliminarán las asignaciones y avances. Los saldos permanecerán iguales.") },
            confirmButton = {
                TextButton(onClick = {
                    cancelar = null
                    ocupado = true
                    vm.actualizar(campania, ActualizacionCampaniaRequest("CANCELADA"), respuesta)
                }) { Text("Cancelar inventario") }
            },
            dismissButton = { TextButton(onClick = { cancelar = null }) { Text("Volver") } }
        )
    }
    confirmarCierre?.let { (campaniaId, posiciones) ->
        AlertDialog(
            onDismissRequest = { confirmarCierre = null },
            title = { Text("Cerrar conteo") },
            text = { Text("Elige si las cantidades físicas deben reemplazar los saldos registrados.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarCierre = null
                    ocupado = true
                    vm.actualizar(
                        campaniaId,
                        ActualizacionCampaniaRequest(
                            "CONTADA",
                            ajustar = true,
                            posiciones = posiciones
                        )
                    ) { ok, texto ->
                            if (ok) agrupados = agrupados - posiciones.toSet()
                        respuesta(ok, texto)
                    }
                }) { Text("Aplicar ajustes") }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmarCierre = null
                    ocupado = true
                    vm.actualizar(
                        campaniaId,
                        ActualizacionCampaniaRequest(
                            "CONTADA",
                            ajustar = false,
                            posiciones = posiciones
                        )
                    ) { ok, texto ->
                            if (ok) agrupados = agrupados - posiciones.toSet()
                        respuesta(ok, texto)
                    }
                }) { Text("Cerrar sin ajustes") }
            }
        )
    }
}

@Composable
private fun ConteoEstante(
    c: CampaniaResponse,
    zona: ZonaMensual,
    previo: List<DetalleMensual>,
    productos: List<Producto>,
    ocupado: Boolean,
    vm: InventarioMensualViewModel,
    guardar: (ActualizacionCampaniaRequest) -> Unit
) {
    var conteos by remember(c.id, zona.posicionId, zona.asignadoA, previo) {
        mutableStateOf(previo.associate { it.productoId to it.cantidadContada?.toString().orEmpty() })
    }
    var productoId by remember { mutableStateOf<Long?>(null) }
    var escanear by remember { mutableStateOf(false) }
    var estadoLectura by remember { mutableStateOf("") }
    var confirmar by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun ingresarProducto(id: Long) {
        if (id !in conteos) conteos = conteos + (id to "")
        productoId = null
    }
    fun datos(estado: String) = ActualizacionCampaniaRequest(
        estado,
        zona.posicionId,
        conteos = conteos.map { (id, cantidad) -> ConteoMensualRequest(id, cantidad.toInt()) }
    )

    SelectorSimple("Producto encontrado", productos.map { it.id to "${it.codigo} · ${it.nombre}" }, productoId) { productoId = it }
    BotonAccion(
        "Agregar producto",
        outlined = true,
        enabled = productoId != null && !ocupado,
        onClick = { productoId?.let(::ingresarProducto) }
    )
    BotonAccion("Escanear QR del producto", outlined = true, enabled = !ocupado, onClick = { escanear = true })
    if (escanear) ModalEscaner(
        "Escanear productos",
        {
            escanear = false;
        estadoLectura = ""
    },
        lecturaContinua = true,
        estadoLectura = estadoLectura
    ) { lectura ->
        val p = productos.firstOrNull { coincideQrVinculado(lectura, it.qrVinculado) }
        if (p != null) {
            val cantidad = vm.incrementarConteo(conteos[p.id])
            conteos = conteos + (p.id to cantidad)
            estadoLectura = "${p.nombre}: $cantidad unidades contadas"
            error = ""
        } else {
            error = "No se reconoció el QR del producto."
            estadoLectura = error
        }
    }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    conteos.forEach { (id, cantidad) ->
        key(id) {
            val p = productos.firstOrNull { it.id == id }
            CampoFormulario(
                p?.let { "${it.codigo} · ${it.nombre}" } ?: "Cantidad contada",
                cantidad,
                { entrada -> conteos = conteos + (id to entrada.filter(Char::isDigit).take(7)) },
                enabled = !ocupado,
                keyboardType = KeyboardType.Number
            )
            TextButton(enabled = !ocupado, onClick = { conteos = conteos - id }) { Text("Quitar producto") }
        }
    }
    val correcto = vm.cantidadesValidas(conteos)
    BotonAccion("Guardar avance", outlined = true, enabled = !ocupado && correcto, onClick = { guardar(datos("AVANCE")) })
    BotonAccion(
        if (conteos.isEmpty()) "Confirmar estante vacío" else "Entregar conteo",
        enabled = !ocupado && correcto,
        onClick = { confirmar = true }
    )
    if (confirmar) AlertDialog(
        onDismissRequest = { confirmar = false },
        title = { Text("Confirmar conteo físico") },
        text = { Text("Comprueba que registraste todos los productos del estante antes de entregar el conteo.") },
        confirmButton = { TextButton(onClick = {
            confirmar = false;
            guardar(datos("ENTREGADA"))
        }) { Text("Entregar") } },
        dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Volver") } }
    )
}

private fun nombreZonaMensual(estado: String): String = when (estado) {
    "PENDIENTE" -> "Pendiente de asignar"
    "EN_CURSO" -> "Conteo en curso"
    "ENTREGADA" -> "Entregado a jefatura"
    "CONTADA" -> "Conteo cerrado"
    else -> estado
}
