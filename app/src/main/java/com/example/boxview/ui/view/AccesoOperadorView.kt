package com.example.boxview.ui.view

// Pantallas: Inicio de sesión y selección de bodega.
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import com.example.boxview.R
import com.example.boxview.ui.components.*
import com.example.boxview.viewmodel.OperadorViewModel
import com.example.boxview.viewmodel.LoginViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

// Formulario de acceso con estado y validaciones.
@Composable
fun PantallaLoginOperador(vm: OperadorViewModel, continuar: () -> Unit) {
    val login: LoginViewModel = viewModel(factory = LoginViewModel.Factory(vm.autenticacion))
    val estado by login.estado.collectAsState()
    var accesoCorrecto by remember { mutableStateOf(false) }
    var recuperar by remember { mutableStateOf(false) }
    var confirmacion by remember { mutableStateOf("") }
    LaunchedEffect(estado.usuario) {
        estado.usuario?.let {
            vm.iniciarSesion(it)
            login.reiniciar()
            accesoCorrecto = true
        }
    }
    val teclado = LocalSoftwareKeyboardController.current

    if (accesoCorrecto) {
        AnimacionLoginMascota(alTerminar = continuar)
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        CajaLoginNormal(Modifier.size(115.dp))
        TituloSeccion("BOXVIEW", "Iniciar sesión", "Acceso a BoxView")
        TarjetaPanel {
            CampoFormulario("Correo", estado.correo, login::cambiarCorreo, keyboardType = KeyboardType.Email)
            CampoFormulario("Contraseña", estado.clave, login::cambiarClave, esContrasena = true)
            estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (confirmacion.isNotBlank()) Text(confirmacion)
            if (estado.correo.isNotBlank() && !correoBienFormado(estado.correo))
                Text("Revisa el formato del correo", color = MaterialTheme.colorScheme.error)
            BotonAccion(
                if (estado.cargando) "Ingresando…" else "Ingresar",
                cargando = estado.cargando,
                enabled = !estado.cargando && correoBienFormado(estado.correo) && estado.clave.isNotBlank(),
                onClick = {
                    teclado?.hide();
                    login.ingresar()
                }
            )
            TextButton(enabled = !estado.cargando, onClick = { recuperar = true }) { Text("Recuperar contraseña") }
            if (recuperar) DialogoRecuperacion(vm) { mensaje ->
                recuperar = false
                confirmacion = mensaje
            }
        }
    }
}

@Composable
private fun DialogoRecuperacion(vm: OperadorViewModel, terminar: (String) -> Unit) {
    var codigo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var confirmacion by remember { mutableStateOf("") }
    var mensaje by remember { mutableStateOf("") }
    var ocupado by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!ocupado) terminar("") },
        title = { Text("Recuperar contraseña") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Usa el código que guardaste desde tu perfil o el que te entregó Administración.")
                CampoFormulario("Código de recuperación", codigo, { codigo = it.trim().take(64) }, enabled = !ocupado)
                CampoFormulario("Nueva contraseña", clave, { clave = it }, esContrasena = true, enabled = !ocupado)
                CampoFormulario("Repite la contraseña", confirmacion, { confirmacion = it }, esContrasena = true, enabled = !ocupado)
                if (mensaje.isNotBlank()) Text(mensaje, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !ocupado && codigo.length == 64 && clave.length >= 8 && clave == confirmacion,
                onClick = {
                    ocupado = true
                    vm.recuperarClave(codigo, clave) { ok, respuesta ->
                        ocupado = false
                        if (ok) terminar(respuesta) else mensaje = respuesta
                    }
                }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(enabled = !ocupado, onClick = { terminar("") }) { Text("Cancelar") } }
    )
}

// Lista de bodegas autorizadas para ingresar.
@Composable
fun PantallaElegirBodega(vm: OperadorViewModel, continuar: () -> Unit) {
    // Datos observados por esta pantalla.
    val autorizadas by remember(vm.sesion?.id) { vm.bodegasAutorizadas() }.collectAsState(initial = emptyList())
    val sucursales by vm.sucursales.collectAsState(initial = emptyList())
    var seleccion by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TituloSeccion(
            "BODEGAS",
            if (vm.sesion?.rol == "JEFE_BODEGA") "Bodega asignada" else "Seleccionar bodega",
            if (vm.sesion?.rol == "JEFE_BODEGA") "Jefatura administra una única bodega" else "Bodegas habilitadas para esta cuenta"
        )
        Image(painterResource(R.drawable.mascota_jefe), null, Modifier.size(80.dp).align(Alignment.CenterHorizontally))
        autorizadas.forEach { b ->
            val nombreSucursal = sucursales.find { it.id == b.sucursalId }?.nombre.orEmpty()
            FilaOpcion(
                b.nombre,
                nombreSucursal,
                icon = Icons.Default.Warehouse,
                badge = if (seleccion == b.id) "Seleccionada" else null,
                onClick = {
                    seleccion = b.id;
                    error = ""
                }
            )
        }
        if (autorizadas.isEmpty()) Text("No hay bodegas asignadas", color = MaterialTheme.colorScheme.error)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        BotonAccion(
            "Continuar",
            enabled = seleccion != null,
            onClick = {
                val bodega = autorizadas.find { it.id == seleccion }
            if (bodega == null) error = "Selecciona una bodega"
            else vm.elegirBodega(bodega) { ok, msg -> if (ok) continuar() else error = msg }
        }
        )
    }
}

// Aviso cuando falta una sesión válida.
@Composable
fun AccesoNoDisponible(cerrar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Debes iniciar sesión y elegir una bodega")
        Spacer(Modifier.height(16.dp))
        Button(onClick = cerrar) { Text("Volver al inicio de sesión") }
    }
}
