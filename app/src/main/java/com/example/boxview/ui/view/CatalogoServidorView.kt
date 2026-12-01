package com.example.boxview.ui.view

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.boxview.viewmodel.AdministradorViewModel
import com.example.boxview.viewmodel.CatalogoServidorViewModel

/** Demostración de Retrofit con lectura real, sin escribir datos en Room. */
@Composable
fun PantallaCatalogoServidor(admin: AdministradorViewModel) {
    val sucursalId = admin.sucursalActiva?.id ?: return
    val vm: CatalogoServidorViewModel = viewModel()
    val estado by vm.estado.collectAsState()
    var direccion by remember { mutableStateOf("http://10.0.2.2:8080/") }
    var correo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Catálogo remoto", style = MaterialTheme.typography.headlineSmall)
                Text("Etapa 9 · Retrofit + Spring Boot", style = MaterialTheme.typography.labelLarge)
                Text("Vista de solo lectura. El inventario y el catálogo local de Room no se modifican.")
                Text("Sucursal local: ${admin.sucursalActiva?.nombre ?: sucursalId} (ID $sucursalId)")
            }
        }
        item {
            OutlinedTextField(
                value = direccion, onValueChange = { direccion = it },
                label = { Text("URL del backend") },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                enabled = !estado.conectado && !estado.cargando,
                supportingText = { Text("Emulador: http://10.0.2.2:8080/ · Celular: IP local de tu PC") }
            )
        }
        item {
            OutlinedButton(onClick = { vm.verificarServidor(direccion) },
                enabled = !estado.cargando, modifier = Modifier.fillMaxWidth()) {
                Text("Comprobar /api/estado")
            }
        }
        if (!estado.conectado) {
            item {
                OutlinedTextField(
                    value = correo, onValueChange = { correo = it },
                    label = { Text("Correo del backend") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    enabled = !estado.cargando
                )
            }
            item {
                OutlinedTextField(
                    value = clave, onValueChange = { clave = it },
                    label = { Text("Contraseña del backend") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(), enabled = !estado.cargando,
                    singleLine = true
                )
            }
            item {
                Button(onClick = {
                    vm.iniciarSesion(direccion, correo, clave, sucursalId)
                    clave = ""
                }, enabled = !estado.cargando && correo.isNotBlank() && clave.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()) {
                    Text("Conectar y consultar productos")
                }
            }
        }
        if (estado.cargando) item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator()
                Text("Consultando el backend...")
            }
        }
        if (estado.mensaje.isNotBlank()) item {
            Text(estado.mensaje, color = MaterialTheme.colorScheme.primary)
        }
        if (estado.error.isNotBlank()) item {
            Text(estado.error, color = MaterialTheme.colorScheme.error)
        }
        if (estado.conectado) {
            item {
                Text("Sesión: ${estado.usuario} · ${estado.rol} · sucursal ${estado.sucursal}")
                Text("Productos obtenidos del servidor: ${estado.productos.size}")
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::actualizarCatalogo, enabled = !estado.cargando) {
                        Text("Actualizar")
                    }
                    OutlinedButton(onClick = vm::cerrarSesion, enabled = !estado.cargando) {
                        Text("Cerrar sesión remota")
                    }
                }
            }
            if (estado.productos.isEmpty()) item {
                Text("El backend no tiene productos activos todavía. Esto también confirma una consulta válida.")
            }
            items(estado.productos, key = { it.id }) { producto ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${producto.codigo} · ${producto.nombre}", style = MaterialTheme.typography.titleMedium)
                        Text("Categoría: ${producto.categoria} · mínimo: ${producto.minimo}")
                        Text("QR: ${producto.qrVinculado ?: "sin vincular"}")
                        Text("Sucursal de registro: ${producto.sucursalRegistroId}")
                    }
                }
            }
        }
        item { Text("Prueba de integración: no sincroniza solicitudes ni existencias; aún se usa Room en las pantallas habituales.", style = MaterialTheme.typography.bodySmall) }
    }
}
