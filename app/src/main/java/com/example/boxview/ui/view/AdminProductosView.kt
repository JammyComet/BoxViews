package com.example.boxview.ui.view

// Administración consulta y edita productos activados. Nuevos productos se solicitan en Abastecimiento.
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.boxview.remoto.ProductoServidorResponse
import com.example.boxview.viewmodel.validarCamposCatalogo
import com.example.boxview.viewmodel.limpiarTextoCatalogo
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.AdministradorViewModel
import com.example.boxview.viewmodel.OperadorViewModel

@Composable
fun PantallaCatalogoProductosAdmin(base: OperadorViewModel, admin: AdministradorViewModel) {
    val avisarOperacion = recordarAvisoOperacion()
    val usuario = base.sesion ?: return
    val sid = admin.sucursalActiva?.id ?: return
    if (usuario.rol != "ADMIN_SUCURSAL") return
    if (sid != base.sucursalSesion) return
    val estado = base.catalogoAdmin
    val productos = estado.productos
    LaunchedEffect(usuario.id, sid) { base.cargarCatalogoAdmin() }

    var guardando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    var fallo by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf("") }
    var editando by remember { mutableStateOf<ProductoServidorResponse?>(null) }

    var cambiando by remember { mutableStateOf<ProductoServidorResponse?>(null) }
    cambiando?.let { producto ->
        AlertDialog(onDismissRequest = { if (!estado.cargando) cambiando = null },
            title = { Text(if (producto.activo) "Desactivar ${producto.codigo}" else "Reactivar ${producto.codigo}") },
            text = { Text("No se eliminarán las existencias ni el historial del producto.") },
            confirmButton = { TextButton(enabled = !estado.cargando, onClick = {
                cambiando = null
                base.cambiarEstadoCatalogoAdmin(producto) { ok, texto -> avisarOperacion(ok, texto); mensaje = texto; fallo = !ok }
            }) { Text("Confirmar") } },
            dismissButton = { TextButton(onClick = { cambiando = null }) { Text("Cancelar") } })
    }
    editando?.let { producto ->
        DialogoEditarProducto(producto, guardando || estado.cargando, alCerrar = { editando = null }, alGuardar = { n, c, m ->
            guardando = true
            mensaje = ""
            base.editarCatalogoAdmin(producto, n, c, m) { ok, texto -> avisarOperacion(ok, texto);
                guardando = false
                mensaje = texto
                fallo = !ok
                editando = null
            }
        })
    }

    ColumnaOperador {
        TituloSeccion("ADMINISTRACIÓN", "Catálogo de productos", "Consultar y editar · ${admin.sucursalActiva?.nombre}")
        TarjetaPanel {
            Text("Para solicitar un producto nuevo, entra a Administración → Abastecimiento externo → Nuevo producto.",
                style = MaterialTheme.typography.bodyMedium)
            Text("Su ficha no aparecerá aquí hasta que Bodega vincule el QR y confirme la recepción.",
                style = MaterialTheme.typography.bodySmall)
        }
        TarjetaPanel {
            Text("Productos registrados (${productos.size})", fontWeight = FontWeight.Bold)
            BotonAccion("Actualizar", cargando = estado.cargando, enabled = !estado.cargando, outlined = true,
                onClick = { base.cargarCatalogoAdmin(avisarOperacion) })
            if (estado.error.isNotBlank()) Text(estado.error, color = MaterialTheme.colorScheme.error)
            if (mensaje.isNotBlank()) Text(mensaje, color = if (fallo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            CampoFormulario("Buscar en el catálogo", filtro, { filtro = it })
            productos.filter { filtro.isBlank() || it.nombre.contains(filtro, true) ||
                it.codigo.contains(filtro, true) }.forEach { producto ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${producto.codigo} · ${producto.nombre}", fontWeight = FontWeight.SemiBold)
                    Text("${producto.categoria} · Mínimo: ${producto.minimo}",
                        style = MaterialTheme.typography.bodySmall)
                    EtiquetaEstado(if (producto.activo) "Activo" else "Inactivo", warning = !producto.activo, success = producto.activo)
                    EtiquetaEstado(if (producto.qrVinculado.isNullOrBlank()) "QR pendiente" else "QR vinculado", warning = producto.qrVinculado.isNullOrBlank(), success = !producto.qrVinculado.isNullOrBlank())
                    if (producto.sucursalRegistroId != sid) Text("Registrado en otra sucursal · solo consulta", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(enabled = producto.sucursalRegistroId == sid && producto.activo && !estado.cargando, onClick = { editando = producto }) { Text("Editar producto") }
                        TextButton(enabled = producto.sucursalRegistroId == sid && !estado.cargando, onClick = { cambiando = producto }) { Text(if (producto.activo) "Desactivar" else "Reactivar") }
                    }
                }
                HorizontalDivider()
            }
            if (productos.isEmpty() && !estado.cargando && estado.error.isBlank()) Text("El catálogo está vacío")
        }
    }
}


/** Administración no modifica códigos; bodega administra el QR sin cambiar la identidad. */
@Composable
private fun DialogoEditarProducto(
    producto: ProductoServidorResponse,
    guardando: Boolean,
    alCerrar: () -> Unit,
    alGuardar: (String, String, Int) -> Unit
) {
    var nombre by remember(producto.id) { mutableStateOf(producto.nombre) }
    var categoria by remember(producto.id) { mutableStateOf(producto.categoria) }
    var minimo by remember(producto.id) { mutableStateOf(producto.minimo.toString()) }
    val valorMinimo = minimo.toIntOrNull()
    val validos = valorMinimo != null && runCatching {
        validarCamposCatalogo(limpiarTextoCatalogo(nombre), limpiarTextoCatalogo(categoria), valorMinimo)
    }.isSuccess
    AlertDialog(
        onDismissRequest = { if (!guardando) alCerrar() },
        title = { Text("Editar ${producto.codigo}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("El código ROP no se modifica. La etiqueta QR la administra el jefe de bodega.",
                    style = MaterialTheme.typography.bodySmall)
                CampoFormulario("Nombre del producto", nombre, { nombre = it }, enabled = !guardando)
                CampoFormulario("Categoría", categoria, { categoria = it }, enabled = !guardando)
                CampoFormulario("Mínimo (unidades)", minimo, { minimo = it.filter(Char::isDigit) },
                    keyboardType = KeyboardType.Number, enabled = !guardando)
                if (!validos) Text("Revisa el nombre (3–80), categoría (2–40) y mínimo (0–100000).", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (guardando) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(onClick = { alGuardar(nombre, categoria, valorMinimo!!) }, enabled =
                !guardando && validos) { Text("Guardar cambios") }
        },
        dismissButton = { TextButton(onClick = alCerrar, enabled = !guardando) { Text("Cancelar") } }
    )
}
