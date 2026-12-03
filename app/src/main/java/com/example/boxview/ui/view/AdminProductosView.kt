package com.example.boxview.ui.view

// Administración consulta y edita productos activados. Nuevos productos se solicitan en Abastecimiento.
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.Producto
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.AdministradorViewModel
import com.example.boxview.viewmodel.OperadorViewModel

@Composable
fun PantallaCatalogoProductosAdmin(base: OperadorViewModel, admin: AdministradorViewModel) {
    val usuario = base.sesion ?: return
    val sid = admin.sucursalActiva?.id ?: return
    if (usuario.rol != "ADMIN_SUCURSAL") return
    val productos by remember(sid) { admin.productos(sid) }.collectAsState(initial = emptyList())

    var guardando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    var fallo by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf("") }
    var editando by remember { mutableStateOf<Producto?>(null) }

    editando?.let { producto ->
        DialogoEditarProducto(
            producto,
            guardando,
            alCerrar = { editando = null },
            alGuardar = { n, c, m ->
                guardando = true
            mensaje = ""
            admin.editarProductoCatalogo(usuario, sid, producto.id, n, c, m) { ok, texto ->
                guardando = false
                mensaje = texto
                fallo = !ok
                if (ok) editando = null
            }
        }
        )
    }

    ColumnaOperador {
        TituloSeccion("ADMINISTRACIÓN", "Catálogo de productos", "Consultar y editar · ${admin.sucursalActiva?.nombre}")
        TarjetaPanel {
            Text(
                "Para solicitar un producto nuevo, entra a Administración → Abastecimiento externo → Nuevo producto.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Su ficha no aparecerá aquí hasta que Bodega vincule el QR y confirme la recepción.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        TarjetaPanel {
            Text("Productos registrados (${productos.size})", fontWeight = FontWeight.Bold)
            CampoFormulario("Buscar en el catálogo", filtro, { filtro = it })
            productos.filter { filtro.isBlank() || it.nombre.contains(filtro, true) ||
                it.codigo.contains(filtro, true) }.forEach { producto ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${producto.codigo} · ${producto.nombre}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "${producto.categoria} · Mínimo: ${producto.minimo}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    EstadoCatalogoProducto(producto)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { editando = producto }) { Text("Editar producto") }
                    }
                }
                HorizontalDivider()
            }
            if (productos.isEmpty()) Text("El catálogo está vacío")
        }
    }
}


/** Administración no modifica códigos; bodega administra el QR sin cambiar la identidad. */
@Composable
private fun DialogoEditarProducto(
    producto: Producto,
    guardando: Boolean,
    alCerrar: () -> Unit,
    alGuardar: (String, String, Int) -> Unit
) {
    var nombre by remember(producto.id) { mutableStateOf(producto.nombre) }
    var categoria by remember(producto.id) { mutableStateOf(producto.categoria) }
    var minimo by remember(producto.id) { mutableStateOf(producto.minimo.toString()) }
    val valorMinimo = minimo.toIntOrNull()
    AlertDialog(
        onDismissRequest = { if (!guardando) alCerrar() },
        title = { Text("Editar ${producto.codigo}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "El código ROP no se modifica. La etiqueta QR la administra el jefe de bodega.",
                    style = MaterialTheme.typography.bodySmall
                )
                CampoFormulario("Nombre del producto", nombre, { nombre = it }, enabled = !guardando)
                CampoFormulario("Categoría", categoria, { categoria = it }, enabled = !guardando)
                CampoFormulario(
                    "Mínimo (unidades)",
                    minimo,
                    { minimo = it.filter(Char::isDigit) },
                    keyboardType = KeyboardType.Number,
                    enabled = !guardando
                )
                if (guardando) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(
                onClick = { alGuardar(nombre, categoria, valorMinimo!!) },
                enabled =
                !guardando && nombre.trim().length >= 3 && categoria.trim().length >= 2 &&
                valorMinimo != null && valorMinimo in 0..100000
            ) { Text("Guardar cambios") }
        },
        dismissButton = { TextButton(onClick = alCerrar, enabled = !guardando) { Text("Cancelar") } }
    )
}
