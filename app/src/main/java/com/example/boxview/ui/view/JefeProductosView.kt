package com.example.boxview.ui.view

// Catálogo global de productos: alta de producto + QR sin modificar existencias.
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.Producto
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.JefeBodegaViewModel
import com.example.boxview.viewmodel.OperadorViewModel

@Composable
fun PantallaCatalogoProductosJefe(base: OperadorViewModel, jefe: JefeBodegaViewModel) {
    val usuario = base.sesion ?: return
    val bodega = base.bodegaActiva ?: return
    val productos by base.productos.collectAsState(initial = emptyList())

    var nombre by remember { mutableStateOf("") }
    var categoria by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var minimo by remember { mutableStateOf("5") }
    var automatico by remember { mutableStateOf(true) }
    var escanear by remember { mutableStateOf(false) }
    var guardando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    var fallo by remember { mutableStateOf(false) }
    var seleccionado by remember { mutableStateOf<Producto?>(null) }
    var filtro by remember { mutableStateOf("") }

    seleccionado?.let { producto ->
        AlertDialog(
            onDismissRequest = { seleccionado = null },
            title = { Text("QR de ${producto.nombre}") },
            text = { CodigoQrProducto(producto.codigo) },
            confirmButton = {
                TextButton(onClick = { seleccionado = null }) { Text("Cerrar") }
            }
        )
    }

    if (escanear) {
        ModalEscaner("Leer QR para usarlo como código", cerrar = { escanear = false }) { lectura ->
            escanear = false
            automatico = false
            codigo = lectura.trim()
            mensaje = "Código leído. Comprueba los datos y guarda el producto."
            fallo = false
        }
    }

    ColumnaOperador {
        TituloSeccion("JEFATURA", "Catálogo de productos", "Registro y códigos QR · ${bodega.nombre}")
        TarjetaPanel {
            Text("Agregar producto nuevo", fontWeight = FontWeight.Bold)
            Text("El catálogo es compartido por las bodegas y tiendas. Crear un producto no suma stock.",
                style = MaterialTheme.typography.bodySmall)
            CampoFormulario("Nombre del producto", nombre, { nombre = it }, enabled = !guardando)
            CampoFormulario("Categoría", categoria, { categoria = it }, enabled = !guardando)
            val categorias = productos.map { it.categoria }.distinct().sorted()
            var categoriasAbiertas by remember { mutableStateOf(false) }
            if (categoria.isNotBlank() && categorias.none { it.equals(categoria.trim(), ignoreCase = true) }) {
                Text("Categoría nueva: antes de ingresar stock podría ser necesario preparar una ubicación compatible.",
                    style = MaterialTheme.typography.bodySmall)
            }
            Box {
                OutlinedButton(onClick = { categoriasAbiertas = true },
                    modifier = Modifier.fillMaxWidth(), enabled = !guardando) {
                    Text("Elegir categoría existente")
                }
                DropdownMenu(expanded = categoriasAbiertas, onDismissRequest = { categoriasAbiertas = false }) {
                    categorias.forEach { existente ->
                        DropdownMenuItem(text = { Text(existente) }, onClick = {
                            categoria = existente
                            categoriasAbiertas = false
                        })
                    }
                }
            }
            CampoFormulario("Nuevo mínimo (unidades)", minimo, { minimo = it.filter(Char::isDigit) },
                keyboardType = KeyboardType.Number, enabled = !guardando)
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Generar código automáticamente", modifier = Modifier.weight(1f))
                Switch(checked = automatico, enabled = !guardando, onCheckedChange = {
                    automatico = it
                    mensaje = ""
                })
            }
            if (automatico) {
                Text("BoxView asignará un código único PRD-xxxxx y creará su QR.",
                    style = MaterialTheme.typography.bodySmall)
            } else {
                CampoFormulario("Código del producto", codigo, { codigo = it }, enabled = !guardando)
                BotonAccion("Escanear QR existente", outlined = true, enabled = !guardando,
                    icon = Icons.Default.QrCodeScanner, onClick = { escanear = true })
                Text("El QR leído solo proporciona su contenido. Nombre y categoría se registran manualmente.",
                    style = MaterialTheme.typography.bodySmall)
            }
            val minimoNumero = minimo.toIntOrNull()
            BotonAccion("Guardar nuevo producto", enabled = !guardando &&
                nombre.trim().length >= 3 && categoria.trim().length >= 2 &&
                minimoNumero != null && minimoNumero in 0..100000 &&
                (automatico || codigo.trim().length in 3..40), onClick = {
                    guardando = true
                    mensaje = ""
                    jefe.crearProductoCatalogo(usuario, bodega.id, codigo, nombre, categoria,
                        minimoNumero!!, automatico) { ok, texto, producto ->
                        guardando = false
                        mensaje = texto
                        fallo = !ok
                        if (ok && producto != null) {
                            seleccionado = producto
                            nombre = ""
                            categoria = ""
                            codigo = ""
                            minimo = "5"
                            automatico = true
                        }
                    }
                })
            if (guardando) CircularProgressIndicator()
            if (mensaje.isNotBlank()) Text(mensaje, color = if (fallo)
                MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        }
        TarjetaPanel {
            Text("Productos registrados (${productos.size})", fontWeight = FontWeight.Bold)
            CampoFormulario("Buscar en el catálogo", filtro, { filtro = it })
            productos.filter { filtro.isBlank() || it.nombre.contains(filtro, true) ||
                it.codigo.contains(filtro, true) }.forEach { producto ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${producto.codigo} · ${producto.nombre}", fontWeight = FontWeight.SemiBold)
                    Text("${producto.categoria} · Mínimo: ${producto.minimo}",
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { seleccionado = producto }) { Text("Mostrar su QR") }
                }
                HorizontalDivider()
            }
            if (productos.isEmpty()) Text("El catálogo está vacío")
        }
    }
}
