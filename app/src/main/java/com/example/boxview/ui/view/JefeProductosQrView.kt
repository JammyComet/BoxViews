package com.example.boxview.ui.view

// El jefe de bodega vincula etiquetas físicas a productos que ya creó administración.
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.Producto
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.JefeBodegaViewModel
import com.example.boxview.viewmodel.OperadorViewModel

@Composable
fun PantallaQrProductosJefe(base: OperadorViewModel, jefeVm: JefeBodegaViewModel) {
    val jefe = base.sesion ?: return
    val bodega = base.bodegaActiva ?: return
    if (jefe.rol != "JEFE_BODEGA") return
    val registrados by remember(bodega.sucursalId) { jefeVm.catalogoProductos(bodega.sucursalId) }
        .collectAsState(initial = emptyList())
    val pendientes by remember(bodega.id) { jefeVm.productosPendientesEntrega(bodega.id) }
        .collectAsState(initial = emptyList())
    val productos = (pendientes + registrados).distinctBy { it.id }
    val existencias by remember(bodega.id) { base.existencias() }.collectAsState(initial = emptyList())
    var filtro by remember { mutableStateOf("") }
    var seleccionadoId by remember { mutableStateOf<Long?>(null) }
    var valorQr by remember(seleccionadoId) { mutableStateOf("") }
    var camara by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var confirmarCambio by remember { mutableStateOf(false) }
    var mostrarEtiqueta by remember { mutableStateOf(false) }
    val seleccionado = productos.firstOrNull { it.id == seleccionadoId }

    fun guardarVinculo() {
        val p = seleccionado ?: return
        ocupado = true
        mensaje = ""
        jefeVm.vincularQr(jefe, bodega.id, p.id, valorQr) { ok, resultado ->
            ocupado = false
            error = !ok
            mensaje = resultado
            if (ok) {
                confirmarCambio = false;
                mostrarEtiqueta = true
            }
        }
    }

    if (camara) ModalEscaner("Escanear la etiqueta física del producto", cerrar = { camara = false }) { lectura ->
        camara = false
        valorQr = lectura.trim()
        mensaje = "QR leído. Comprueba el producto y presiona Vincular QR."
        error = false
    }
    if (confirmarCambio) AlertDialog(
        onDismissRequest = { confirmarCambio = false },
        title = { Text("Reemplazar etiqueta QR") },
        text = { Text("El QR anterior dejará de funcionar para escanear este producto. El código ${seleccionado?.codigo} y sus existencias seguirán intactos.") },
        confirmButton = { TextButton(enabled = !ocupado, onClick = { guardarVinculo() }) { Text("Confirmar reemplazo") } },
        dismissButton = { TextButton(onClick = { confirmarCambio = false }) { Text("Cancelar") } }
    )
    if (mostrarEtiqueta && seleccionado?.qrVinculado != null) AlertDialog(
        onDismissRequest = { mostrarEtiqueta = false },
        title = { Text("Etiqueta de ${seleccionado.codigo}") },
        text = { CodigoQrProducto(seleccionado.qrVinculado!!) },
        confirmButton = { TextButton(onClick = { mostrarEtiqueta = false }) { Text("Cerrar") } }
    )

    ColumnaOperador {
        TituloSeccion("BODEGA", "Vincular QR de productos", bodega.nombre)
        TarjetaPanel {
            Text("Productos con etiquetas pendientes o disponibles", fontWeight = FontWeight.Bold)
            Text(
                "Los nuevos productos aparecen aquí SOLAMENTE cuando existe una entrega esperada para esta bodega. " +
                "Vincular el QR no activa el catálogo ni suma stock: eso ocurre al confirmar la recepción física.",
                style = MaterialTheme.typography.bodySmall
            )
            CampoFormulario("Buscar código o nombre", filtro, { filtro = it })
            val visibles = productos.filter { filtro.isBlank() || it.nombre.contains(filtro, true) ||
                it.codigo.contains(filtro, true) }.sortedWith(compareBy<Producto> { !it.qrVinculado.isNullOrBlank() }.thenBy { it.codigo })
            visibles.forEach { p ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${p.codigo} · ${p.nombre}", fontWeight = FontWeight.SemiBold)
                    if (p.pendienteCatalogo)
                        Text(
                            "NUEVO · entrega esperada · catálogo pendiente de recepción",
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    val stockLocal = existencias.filter { it.productoId == p.id }.sumOf { it.cantidad }
                    EstadoCatalogoProducto(p, stockEnUbicacion = stockLocal)
                    TextButton(onClick = {
                        seleccionadoId = p.id;
                        valorQr = "";
                        mensaje = "";
                        mostrarEtiqueta = false
                    }) { Text(if (p.id == seleccionadoId) "Producto seleccionado" else "Seleccionar para vincular QR") }
                    if (p.qrVinculado != null) TextButton(onClick = {
                        seleccionadoId = p.id;
                        mostrarEtiqueta = true
                    }) { Text("Ver etiqueta actual") }
                }
                HorizontalDivider()
            }
        }
        if (seleccionado != null) TarjetaPanel {
            Text("Producto seleccionado: ${seleccionado.codigo}", fontWeight = FontWeight.Bold)
            Text(seleccionado.nombre)
            Text("QR actual: ${seleccionado.qrVinculado ?: "Sin vincular"}", style = MaterialTheme.typography.bodySmall)
            EstadoCatalogoProducto(
                seleccionado,
                stockEnUbicacion = existencias.filter { it.productoId == seleccionado.id }.sumOf { it.cantidad }
            )
            CampoFormulario(
                "Contenido del QR físico",
                valorQr,
                {
                    valorQr = it;
                mensaje = ""
            },
                enabled = !ocupado
            )
            BotonAccion("Escanear QR existente", outlined = true, enabled = !ocupado, onClick = { camara = true })
            BotonAccion(
                "Usar ${seleccionado.codigo} como QR",
                outlined = true,
                enabled = !ocupado,
                onClick = {
                    valorQr = seleccionado.codigo;
                    mensaje = "Confirma para vincular y mostrar esta etiqueta."
                }
            )
            BotonAccion(
                if (seleccionado.qrVinculado == null) "Vincular QR" else "Reemplazar QR",
                enabled = !ocupado && valorQr.trim().length in 3..160 &&
                    !valorQr.trim().equals(seleccionado.qrVinculado, ignoreCase = true),
                onClick = {
                    if (seleccionado.qrVinculado == null) guardarVinculo()
                    else confirmarCambio = true
                }
            )
            if (ocupado) CircularProgressIndicator()
            if (mensaje.isNotBlank()) Text(
                mensaje,
                color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
}
