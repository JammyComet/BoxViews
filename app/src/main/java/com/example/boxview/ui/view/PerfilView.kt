package com.example.boxview.ui.view

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.boxview.modelo.Usuario
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.boxview.modelo.remote.PerfilRequest
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel

@Composable
internal fun EditarPerfil(vm: OperadorViewModel, cerrar: () -> Unit) {
    val usuario = vm.sesion ?: return
    var editar by remember { mutableStateOf(false) }
    var codigoRecuperacion by remember { mutableStateOf<String?>(null) }
    var cerrarAlDescartar by remember { mutableStateOf(false) }
    codigoRecuperacion?.let { codigo ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Código de recuperación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Guárdalo en un lugar privado. Es de un solo uso y vence en 90 días.")
                    SelectionContainer { Text(codigo) }
                }
            },
            confirmButton = { TextButton(onClick = {
                codigoRecuperacion = null
                if (cerrarAlDescartar) cerrar()
            }) { Text("Ya guardé el código") } }
        )
    }
    BotonAccion("Editar perfil", outlined = true, icon = Icons.Default.Edit, onClick = { editar = true })
    if (!editar) return

    var nombre by remember { mutableStateOf(usuario.nombre) }
    var correo by remember { mutableStateOf(usuario.correo) }
    var actual by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    var confirmacion by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var generarCodigo by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!ocupado) editar = false },
        title = { Text("Editar perfil") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampoFormulario("Nombre", nombre, { nombre = it.take(80) }, enabled = !ocupado)
                CampoFormulario("Correo", correo, { correo = it }, keyboardType = KeyboardType.Email, enabled = !ocupado)
                CampoFormulario("Contraseña actual", actual, { actual = it }, esContrasena = true, enabled = !ocupado)
                CampoFormulario("Nueva contraseña (opcional)", nueva, { nueva = it }, esContrasena = true, enabled = !ocupado)
                if (nueva.isNotEmpty()) CampoFormulario(
                    "Repite la contraseña",
                    confirmacion,
                    { confirmacion = it },
                    esContrasena = true,
                    enabled = !ocupado
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = generarCodigo, onCheckedChange = { generarCodigo = it }, enabled = !ocupado)
                    Text("Generar código de recuperación")
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                if (ocupado) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Guardando cambios…")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !ocupado && nombre.trim().length >= 3 && correoBienFormado(correo) &&
                actual.isNotEmpty() && (nueva.isEmpty() || nueva.length >= 8 && nueva == confirmacion),
                onClick = {
                    ocupado = true
                    vm.actualizarPerfil(
                        PerfilRequest(nombre.trim(), correo.trim(), actual, nueva.ifEmpty { null }, generarCodigo)
                    ) { ok, mensaje, codigo ->
                        ocupado = false
                        if (ok) {
                            editar = false
                            codigoRecuperacion = codigo
                            cerrarAlDescartar = nueva.isNotEmpty()
                            if (codigo == null && cerrarAlDescartar) cerrar()
                        } else error = mensaje
                    }
                }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(enabled = !ocupado, onClick = { editar = false }) { Text("Cancelar") } }
    )
}

// Presentación común de los seis perfiles, con las mismas acciones de cuenta.
@Composable
internal fun TarjetaPerfil(usuario: Usuario, ubicacion: String? = null) {
    val rol = when (usuario.rol) {
        "ADMIN_SUCURSAL" -> "Administrador de sucursal"
        "GERENTE" -> "Gerencia"
        "JEFE_BODEGA" -> "Jefe de bodega"
        "OPERADOR_BODEGA" -> "Operario de bodega"
        "JEFE_TIENDA" -> "Jefe de tienda"
        "TRABAJADOR_TIENDA" -> "Trabajador de tienda"
        else -> "Personal"
    }
    TarjetaPanel {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.size(58.dp).background(ARENA, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = CAFE, modifier = Modifier.size(32.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(usuario.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                EtiquetaEstado(rol)
            }
        }
        HorizontalDivider()
        Text("Correo electrónico", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(usuario.correo, style = MaterialTheme.typography.bodyLarge)
        if (!ubicacion.isNullOrBlank()) {
            Text("Lugar de trabajo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(ubicacion, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
internal fun AccionesPerfil(vm: OperadorViewModel, cerrar: () -> Unit, cambio: (() -> Unit)? = null, textoCambio: String = "Cambiar sucursal") {
    TarjetaPanel {
        Text("Configuración de cuenta", fontWeight = FontWeight.SemiBold)
        EditarPerfil(vm, cerrar)
        if (cambio != null) BotonAccion(textoCambio, outlined = true, onClick = cambio)
    }
    BotonAccion("Cerrar sesión", outlined = true, icon = Icons.Default.Logout, onClick = cerrar)
}

@Composable
fun PantallaCuenta(vm: OperadorViewModel, volver: () -> Unit, cerrar: () -> Unit, ubicacion: String? = null) {
    val usuario = vm.sesion ?: return AccesoNoDisponible(cerrar)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        TextButton(onClick = volver, modifier = Modifier.padding(horizontal = 8.dp)) {
            Icon(Icons.Default.ArrowBack, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Volver")
        }
        ColumnaOperador {
            TituloSeccion("MI CUENTA", "Perfil")
            TarjetaPerfil(usuario, ubicacion)
            AccionesPerfil(vm, cerrar)
        }
    }
}
