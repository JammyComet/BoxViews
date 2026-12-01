package com.example.boxview.ui.view

import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel
import com.example.boxview.viewmodel.validarNuevaClave

@Composable
fun PantallaCuentaServidor(vm: OperadorViewModel, volver: () -> Unit) {
    val usuario = vm.sesion ?: return
    var actual by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    var repetir by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    val validacion = runCatching { validarNuevaClave(actual, nueva); require(nueva == repetir) { "Las contraseñas no coinciden" } }
    ColumnaOperador {
        TituloSeccion("MI CUENTA", "Cambiar contraseña", usuario.correo)
        TarjetaPanel {
            Text(usuario.nombre)
            CampoFormulario("Contraseña actual", actual, { actual = it; mensaje = "" }, esContrasena = true, enabled = !ocupado)
            CampoFormulario("Nueva contraseña", nueva, { nueva = it; mensaje = "" }, esContrasena = true, enabled = !ocupado)
            CampoFormulario("Repetir contraseña", repetir, { repetir = it; mensaje = "" }, esContrasena = true, enabled = !ocupado)
            Text("Mínimo 8 caracteres. Al cambiarla se cerrarán las sesiones existentes.")
            if (mensaje.isNotBlank()) Text(mensaje, color = MaterialTheme.colorScheme.error)
            if (nueva.isNotBlank() && validacion.isFailure) Text(validacion.exceptionOrNull()?.message.orEmpty(), color = MaterialTheme.colorScheme.error)
            if (ocupado) CircularProgressIndicator()
            BotonAccion("Guardar contraseña", enabled = !ocupado && validacion.isSuccess, onClick = {
                ocupado = true
                vm.cambiarClaveCuenta(actual, nueva) { ok, texto ->
                    ocupado = false; mensaje = texto
                    if (ok) { actual = ""; nueva = ""; repetir = "" }
                }
            })
            BotonAccion("Volver", outlined = true, enabled = !ocupado, onClick = volver)
        }
    }
}
